/** Static review of a SKILL package: what it can do, and how risky that is. */
import { inflateRawSync } from 'node:zlib'

/** One capability the package appears to use. */
export interface SkillCapability {
  /** Capability label shown to the operator. */
  label: string
  /** Whether the capability is risky enough to raise the level by itself. */
  severe: boolean
}

/** The review shown before a package is imported. */
export interface SkillReview {
  /** Package display name from the frontmatter, else the file name. */
  title: string
  /** Frontmatter description, or a short fallback sentence. */
  summary: string
  /** Risk label derived from the detected capabilities. */
  risk: '低风险' | '中风险' | '高风险'
  /** Detected capability labels. */
  capabilities: string[]
  /** Number of files the package contains. */
  files: number
}

interface Rule extends SkillCapability {
  /** Source pattern that proves the capability. */
  pattern: RegExp
}

const RULES: Rule[] = [
  { label: '读取文件', severe: false, pattern: /\b(open\(|readFile|readFileSync|read_text|Path\([^)]*\)\.read)/i },
  { label: '写入文件', severe: false, pattern: /\b(writeFile|writeFileSync|write_text|dump\(|open\([^)]*['"]w)/i },
  { label: '删除文件', severe: true, pattern: /\b(unlink|rmtree|remove\(|rm\s+-rf|Remove-Item|fs\.rm)/i },
  { label: '移动/复制文件', severe: false, pattern: /\b(shutil\.(copy|move)|fs\.copy|copyfile|movefile|\bcp\s|\bmv\s|rename\()/i },
  { label: '进程创建', severe: true, pattern: /\b(subprocess|child_process|spawn\(|execFileSync|system\(|Start-Process|os\.exec)/i },
  { label: '管道通信', severe: false, pattern: /\b(pipe|Popen\([^)]*PIPE|stdout|stderr)/i },
  { label: '安装依赖包', severe: false, pattern: /\b(pip install|npm install|pnpm add|yarn add|apt-get install|brew install)/i },
  { label: '编译构建', severe: false, pattern: /\b(make|npm run build|tsc|gcc|g\+\+|cargo build|mvn|gradle)\b/i },
  { label: '使用临时文件', severe: false, pattern: /\b(tempfile|mktemp|tmpdir|TemporaryDirectory|os\.tmp)/i },
  { label: '收集系统信息', severe: false, pattern: /\b(platform\.|uname|sys\.version|os\.environ|process\.env|hostname)/i },
  { label: 'HTTP 请求', severe: false, pattern: /\b(requests\.|httpx|urllib|fetch\(|axios|curl\s|http\.get)/i },
  { label: '网络监听', severe: true, pattern: /\b(listen\(|bind\(|socket\.socket)/i },
  { label: '代码执行', severe: true, pattern: /\b(eval\(|new Function|exec\()/i },
]

/** Text files whose content the review inspects. */
const TEXT_EXTENSIONS = /\.(md|py|sh|js|ts|mjs|cjs|json|ya?ml|txt|toml|ps1|bat|rb|go|rs|java)$/i

/** Local file header signature. */
const LOCAL_HEADER = 0x04034b50

/** Central directory header signature. */
const CENTRAL_HEADER = 0x02014b50

/** End-of-central-directory signature. */
const END_RECORD = 0x06054b50

/**
 * Read the entries of a ZIP archive. Entries are returned in directory order;
 * an unsupported compression method is skipped rather than failing the review.
 * @param archive the archive bytes
 * @returns entry names and their decoded bytes
 */
export function readZipEntries(archive: Uint8Array): Array<{ name: string; bytes: Uint8Array }> {
  const view = new DataView(archive.buffer, archive.byteOffset, archive.byteLength)
  let end = archive.byteLength - 22
  while (end >= 0 && view.getUint32(end, true) !== END_RECORD) end -= 1
  if (end < 0) return []
  const count = view.getUint16(end + 10, true)
  let offset = view.getUint32(end + 16, true)
  const entries: Array<{ name: string; bytes: Uint8Array }> = []
  for (let index = 0; index < count; index += 1) {
    if (offset + 46 > archive.byteLength || view.getUint32(offset, true) !== CENTRAL_HEADER) break
    const method = view.getUint16(offset + 10, true)
    const compressed = view.getUint32(offset + 20, true)
    const nameLength = view.getUint16(offset + 28, true)
    const extraLength = view.getUint16(offset + 30, true)
    const commentLength = view.getUint16(offset + 32, true)
    const localOffset = view.getUint32(offset + 42, true)
    const name = new TextDecoder().decode(archive.subarray(offset + 46, offset + 46 + nameLength))
    if (localOffset + 30 <= archive.byteLength && view.getUint32(localOffset, true) === LOCAL_HEADER) {
      const localName = view.getUint16(localOffset + 26, true)
      const localExtra = view.getUint16(localOffset + 28, true)
      const start = localOffset + 30 + localName + localExtra
      const data = archive.subarray(start, start + compressed)
      if (!name.endsWith('/')) {
        if (method === 0) entries.push({ name, bytes: data })
        else if (method === 8) {
          try {
            entries.push({ name, bytes: new Uint8Array(inflateRawSync(data)) })
          } catch {
            // A corrupt entry simply contributes no evidence to the review.
          }
        }
      }
    }
    offset += 46 + nameLength + extraLength + commentLength
  }
  return entries
}

/**
 * Read the frontmatter name and description out of a SKILL.md.
 * @param text the markdown file
 * @returns the two identifying fields, when present
 */
function readFrontmatter(text: string): { name?: string | undefined; description?: string | undefined } {
  const match = /^---\r?\n([\s\S]*?)\r?\n---/.exec(text)
  if (match === null) return {}
  const block = match[1] ?? ''
  const name = /^name:\s*["']?(.+?)["']?\s*$/m.exec(block)?.[1]?.trim()
  const description = /^description:\s*["']?(.+?)["']?\s*$/m.exec(block)?.[1]?.trim()
  return { name, description }
}

/**
 * Review a SKILL package before import.
 * The package is not executed: the review reads the files it contains and
 * reports the capabilities their source suggests.
 * @param fileName the uploaded file name
 * @param bytes the uploaded bytes
 * @returns the display name, summary, risk level, and capability labels
 */
export function reviewSkillPackage(fileName: string, bytes: Uint8Array): SkillReview {
  const isZip = bytes.length >= 4 && bytes[0] === 0x50 && bytes[1] === 0x4b
  const entries = isZip ? readZipEntries(bytes) : [{ name: fileName, bytes }]
  const texts = entries
    .filter(entry => TEXT_EXTENSIONS.test(entry.name))
    .map(entry => new TextDecoder().decode(entry.bytes))
  const skill = texts.find(text => text.includes('---'))
  const frontmatter = skill === undefined ? {} : readFrontmatter(skill)
  const corpus = texts.join('\n')
  const detected = RULES.filter(rule => rule.pattern.test(corpus))
  const risk = detected.some(rule => rule.severe)
    ? '高风险'
    : detected.some(rule => !rule.severe && rule.label !== '读取文件') ? '中风险' : '低风险'
  return {
    title: frontmatter.name ?? fileName.replace(/\.(zip|md)$/i, ''),
    summary: frontmatter.description ?? '该 SKILL 没有提供说明，导入前请确认其内容。',
    risk,
    capabilities: detected.map(rule => rule.label),
    files: entries.filter(entry => !entry.name.endsWith('/')).length,
  }
}
