/** Largest SKILL package a URL import may pull, in bytes. */
export const MAX_SKILL_SOURCE_BYTES = 5 * 1024 * 1024

/** How long one remote SKILL fetch may take, in milliseconds. */
export const SKILL_FETCH_TIMEOUT_MS = 15_000

/** One fetched SKILL source, named for the existing import endpoint. */
export interface SkillSource {
  /** File name handed to the import endpoint; `SKILL.md` when the URL is prose. */
  fileName: string
  /** Raw bytes, still compressed when the URL served a package. */
  bytes: Uint8Array
}

/** Repository parts of a GitHub URL. */
export interface GitHubTarget {
  /** Repository owner. */
  owner: string
  /** Repository name. */
  repo: string
  /** Branch, tag, or commit named by the URL. */
  ref?: string | undefined
  /** File or directory path inside the repository, when the URL names one. */
  path?: string | undefined
}

/** One file or directory row of a GitHub contents response. */
interface GitHubEntry {
  name?: string
  path?: string
  type?: string
  content?: string
  encoding?: string
}

/**
 * Split a GitHub URL into repository parts.
 * @param input the URL the operator pasted
 * @returns the parts, or undefined when the host is not GitHub
 */
export function githubTarget(input: string): GitHubTarget | undefined {
  const url = new URL(input)
  if (url.hostname !== 'github.com' && url.hostname !== 'www.github.com') return undefined
  const parts = url.pathname.split('/').filter(part => part !== '')
  const [owner, repo, kind, ...rest] = parts
  if (owner === undefined || repo === undefined) return undefined
  if (kind === 'blob' && rest.length >= 2) {
    return { owner, repo, ref: rest[0], path: rest.slice(1).join('/') }
  }
  if (kind === 'tree' && rest.length >= 1) {
    return { owner, repo, ref: rest[0], path: rest.slice(1).join('/') }
  }
  return { owner, repo }
}

/**
 * Address one file in a GitHub repository through its raw host.
 * @param target the repository parts
 * @param path file path inside the repository
 * @returns the raw URL to fetch
 */
export function rawFileUrl(target: GitHubTarget, path: string): string {
  return `https://raw.githubusercontent.com/${target.owner}/${target.repo}/${target.ref ?? 'HEAD'}/${path}`
}

/**
 * Rewrite a GitHub page URL into the raw file it shows.
 * A repository URL addresses the root `SKILL.md`, which is where a SKILL
 * package keeps its instructions.
 * @param input the URL the operator pasted
 * @returns the URL to fetch; unchanged when it is not a GitHub page URL
 */
export function rawSourceUrl(input: string): string {
  const target = githubTarget(input)
  if (target === undefined) return new URL(input).toString()
  const path = target.path === undefined ? 'SKILL.md' : (/\.(md|zip)$/i.test(target.path) ? target.path : `${target.path}/SKILL.md`)
  return rawFileUrl(target, path)
}

/** Whether the leading bytes are a ZIP local-file header. */
function isZip(bytes: Uint8Array): boolean {
  return bytes.length >= 4 && bytes[0] === 0x50 && bytes[1] === 0x4b && bytes[2] === 0x03 && bytes[3] === 0x04
}

/**
 * Name the fetched source the way the import endpoint expects it.
 * A bare `SKILL.md` would otherwise derive the skill name "SKILL", so the
 * frontmatter name or the containing directory supplies it instead.
 * @param url the URL that was fetched
 * @param bytes the fetched body
 * @returns the file name to send
 */
function fileNameFor(url: URL, bytes: Uint8Array): string {
  if (isZip(bytes)) {
    const base = url.pathname.split('/').filter(part => part !== '').pop()
    return base !== undefined && /\.zip$/i.test(base) ? base : 'skill.zip'
  }
  const segments = url.pathname.split('/').filter(part => part !== '')
  const base = segments.pop() ?? ''
  if (/\.md$/i.test(base) && !/^skill\.md$/i.test(base)) return base
  if (!/^skill\.md$/i.test(base) && base !== '') return markdownFileName(bytes, base)
  return markdownFileName(bytes, segments.pop())
}

/**
 * Name a flat markdown SKILL after its frontmatter or its directory.
 * @param bytes the markdown body
 * @param directory the directory that held the file, when the URL names one
 * @returns a kebab-case `<name>.md`
 */
function markdownFileName(bytes: Uint8Array, directory: string | undefined): string {
  const head = new TextDecoder().decode(bytes.subarray(0, 600))
  const match = /^---[\s\S]*?^name:\s*["']?([a-z0-9][a-z0-9-]*)/m.exec(head)
  const named = directory !== undefined && directory !== '' && directory !== 'HEAD' ? directory : undefined
  const stem = match?.[1] ?? named ?? 'skill'
  return `${stem}.md`
}

/** Fields a SKILL.md frontmatter contributes to a created SKILL. */
export interface ParsedSkill {
  /** Frontmatter name, when present. */
  name?: string | undefined
  /** Frontmatter display name, defaulting to the name. */
  displayName?: string | undefined
  /** Frontmatter description. */
  description?: string | undefined
  /** Frontmatter `whenToUse`, including the `when-to-use` spelling. */
  whenToUse?: string | undefined
  /** Frontmatter category. */
  category?: string | undefined
  /** Markdown body after the frontmatter block. */
  body: string
}

/**
 * Split a SKILL.md into its frontmatter fields and body.
 * @param text the markdown file text
 * @returns the parsed fields; `body` is the whole text when no frontmatter exists
 */
export function parseSkillMarkdown(text: string): ParsedSkill {
  const match = /^---\r?\n([\s\S]*?)\r?\n---\r?\n?/.exec(text)
  if (match === null) return { body: text.trim() }
  const fields: Record<string, string> = {}
  for (const line of (match[1] ?? '').split(/\r?\n/)) {
    const entry = /^([A-Za-z][\w-]*)\s*:\s*(.*)$/.exec(line)
    const key = entry?.[1]
    const value = entry?.[2]
    if (key === undefined || value === undefined) continue
    fields[key] = value.replace(/^["']|["']$/g, '').trim()
  }
  return {
    name: fields.name,
    displayName: fields.displayName ?? fields.name,
    description: fields.description,
    whenToUse: fields.whenToUse ?? fields['when-to-use'],
    category: fields.category,
    body: text.slice(match[0].length).trim(),
  }
}

/**
 * Decode the base64 body a GitHub contents response returns.
 * @param text base64 text with GitHub's line breaks
 * @returns the decoded bytes
 */
function decodeBase64(text: string): Uint8Array {
  const binary = atob(text.replace(/\s+/g, ''))
  const bytes = new Uint8Array(binary.length)
  for (let index = 0; index < binary.length; index += 1) bytes[index] = binary.charCodeAt(index)
  return bytes
}

/**
 * Fetch through Chromium's network stack so the operating system's proxy and
 * certificate settings apply; Node's fetch ignores both.
 * @param url the address to fetch
 * @param init request options
 * @returns the response
 */
async function chromiumFetch(url: URL, init: RequestInit): Promise<Response> {
  const { net } = await import('electron')
  return net.fetch(url.toString(), init)
}

/**
 * Turn a transport failure into the reason the operator can act on.
 * @param error the thrown value
 * @param url the address that failed
 * @returns a message naming the cause
 */
function fetchFailure(error: unknown, url: URL): Error {
  if (error instanceof Error && (error.name === 'TimeoutError' || error.name === 'AbortError')) {
    return new Error(`拉取超时（${SKILL_FETCH_TIMEOUT_MS / 1000} 秒）：${url.host}`)
  }
  const code = (error as { cause?: { code?: string } }).cause?.code
    ?? (error as { code?: string }).code
    ?? ''
  if (code === 'ENOTFOUND' || code === 'EAI_AGAIN') {
    return new Error(`域名解析失败（${url.host}）：检查网络或代理设置`)
  }
  if (code === 'ECONNREFUSED' || code === 'ECONNRESET' || code === 'EHOSTUNREACH') {
    return new Error(`连接失败（${url.host}）：${code}`)
  }
  const detail = error instanceof Error ? error.message : String(error)
  return new Error(`拉取失败（${url.host}）：${code === '' ? detail : `${code} ${detail}`}`)
}

/**
 * Download one address, naming the transport failure when it throws.
 * @param url the address to fetch
 * @param fetchImpl the fetch implementation to use
 * @returns the response, including error statuses
 * @throws when the transport fails
 */
async function download(url: URL, fetchImpl: typeof fetch): Promise<Response> {
  try {
    return await fetchImpl(url, { redirect: 'follow', signal: AbortSignal.timeout(SKILL_FETCH_TIMEOUT_MS) })
  } catch (error) {
    throw fetchFailure(error, url)
  }
}

/**
 * Read one directory or file through the GitHub contents API.
 * The API host stays reachable on networks that blackhole the raw host.
 * @param target the repository parts
 * @param path repository-relative path; empty for the root
 * @param fetchImpl the fetch implementation to use
 * @returns a listing for a directory, or the file entry
 * @throws when the request fails or GitHub rate-limits the caller
 */
async function contents(target: GitHubTarget, path: string, fetchImpl: typeof fetch): Promise<GitHubEntry | GitHubEntry[]> {
  const url = new URL(`https://api.github.com/repos/${target.owner}/${target.repo}/contents/${path}`)
  if (target.ref !== undefined) url.searchParams.set('ref', target.ref)
  const response = await download(url, fetchImpl)
  if (response.status === 403) throw new Error('GitHub 接口请求过于频繁（限流）：请改用 raw 文件地址')
  if (!response.ok) throw new Error(`GitHub 接口返回 HTTP ${response.status}`)
  return await response.json() as GitHubEntry | GitHubEntry[]
}

/**
 * List the SKILL.md files a repository holds, shallowest first.
 * @param target the repository parts
 * @param fetchImpl the fetch implementation to use
 * @returns repository-relative paths
 * @throws when the tree query fails
 */
async function findSkillPaths(target: GitHubTarget, fetchImpl: typeof fetch): Promise<string[]> {
  const url = new URL(`https://api.github.com/repos/${target.owner}/${target.repo}/git/trees/${target.ref ?? 'HEAD'}?recursive=1`)
  const response = await download(url, fetchImpl)
  if (!response.ok) throw new Error(`仓库结构查询失败：HTTP ${response.status}`)
  const body = await response.json() as { tree?: Array<{ path?: string; type?: string }> }
  return (body.tree ?? [])
    .filter(entry => entry.type === 'blob' && typeof entry.path === 'string' && /(^|\/)skill\.md$/i.test(entry.path))
    .map(entry => entry.path as string)
    .sort((a, b) => a.split('/').length - b.split('/').length || a.localeCompare(b))
}

/**
 * Read one repository file through the contents API.
 * @param target the repository parts
 * @param path repository-relative file path
 * @param fetchImpl the fetch implementation to use
 * @returns the file name and decoded bytes
 * @throws when the path is a directory or the body is not inline
 */
async function readGitHubFile(target: GitHubTarget, path: string, fetchImpl: typeof fetch): Promise<SkillSource> {
  const entry = await contents(target, path, fetchImpl)
  if (Array.isArray(entry)) throw new Error('这是一个目录：请填 SKILL.md 的文件地址')
  if (typeof entry.content !== 'string' || entry.encoding !== 'base64') {
    throw new Error('文件过大，无法通过 GitHub 接口读取：请改用 ZIP 包地址或 raw 地址')
  }
  const bytes = decodeBase64(entry.content)
  const segments = path.split('/').filter(segment => segment !== '')
  const base = segments.pop() ?? ''
  const fileName = /\.md$/i.test(base) && !/^skill\.md$/i.test(base)
    ? base
    : markdownFileName(bytes, /^skill\.md$/i.test(base) ? segments.pop() : base)
  return { fileName, bytes }
}

/**
 * Resolve a GitHub URL to the SKILL.md it names or contains.
 * @param target the repository parts
 * @param fetchImpl the fetch implementation to use
 * @returns the file name and bytes
 * @throws when the repository holds no usable SKILL.md
 */
async function fetchFromGitHub(target: GitHubTarget, fetchImpl: typeof fetch): Promise<SkillSource> {
  if (target.path !== undefined && /\.(md|zip)$/i.test(target.path)) {
    return readGitHubFile(target, target.path, fetchImpl)
  }
  const directory = target.path ?? ''
  const listing = await contents(target, directory, fetchImpl)
  if (!Array.isArray(listing)) throw new Error('该地址不是仓库目录：请填 SKILL.md 的文件地址')
  const direct = listing.find(entry => entry.type === 'file' && /^skill\.md$/i.test(entry.name ?? ''))
  if (direct?.path !== undefined) return readGitHubFile(target, direct.path, fetchImpl)
  const paths = (await findSkillPaths(target, fetchImpl))
    .filter(path => directory === '' || path === directory || path.startsWith(`${directory}/`))
  const [first] = paths
  if (first === undefined) {
    throw new Error('该仓库没有 SKILL.md：请确认仓库里有 SKILL.md，或直接填文件 raw 地址 / ZIP 包地址')
  }
  if (paths.length > 1) {
    throw new Error(`该目录有多个 SKILL.md，请填其中一个的地址：${paths.slice(0, 3).join('、')}`)
  }
  return readGitHubFile(target, first, fetchImpl)
}

/**
 * Read one address directly and name it for the import endpoint.
 * @param url the address to fetch
 * @param fetchImpl the fetch implementation to use
 * @returns the file name and bytes
 * @throws when the response fails or the body is too large
 */
async function fetchDirect(url: URL, fetchImpl: typeof fetch): Promise<SkillSource> {
  const response = await download(url, fetchImpl)
  if (!response.ok) throw new Error(`拉取失败：HTTP ${response.status}`)
  const declared = Number(response.headers.get('content-length') ?? '0')
  if (Number.isFinite(declared) && declared > MAX_SKILL_SOURCE_BYTES) {
    throw new Error(`文件超过 ${Math.round(MAX_SKILL_SOURCE_BYTES / 1024 / 1024)} MB 上限`)
  }
  const bytes = new Uint8Array(await response.arrayBuffer())
  return { fileName: fileNameFor(url, bytes), bytes }
}

/**
 * Enforce the size ceiling on a resolved source.
 * @param source the fetched source
 * @returns the same source when it fits
 * @throws when it exceeds the ceiling
 */
function withinLimit(source: SkillSource): SkillSource {
  if (source.bytes.byteLength > MAX_SKILL_SOURCE_BYTES) {
    throw new Error(`文件超过 ${Math.round(MAX_SKILL_SOURCE_BYTES / 1024 / 1024)} MB 上限`)
  }
  return source
}

/** One SKILL a repository offers, for the picker that chooses among them. */
export interface SkillCandidate {
  /** Repository-relative path of the SKILL.md file. */
  path: string
  /** Directory name that identifies the SKILL in the menu. */
  name: string
}

/**
 * List the SKILLs a repository URL offers.
 * A repository usually keeps several; the operator picks one before importing.
 * @param input the repository or directory URL
 * @param fetchImpl the fetch implementation to use
 * @returns the candidates in repository order; empty for a non-GitHub URL
 * @throws when the repository tree query fails
 */
export async function listSkillCandidates(input: string, fetchImpl?: typeof fetch): Promise<SkillCandidate[]> {
  const impl = fetchImpl ?? chromiumFetch as typeof fetch
  const target = githubTarget(input.trim())
  if (target === undefined) return []
  const paths = await findSkillPaths(target, impl)
  return paths.map((path) => {
    const segments = path.split('/').filter(segment => segment !== '')
    const file = segments.pop() ?? 'SKILL.md'
    return { path, name: segments.pop() ?? file.replace(/\.md$/i, '') }
  })
}

/**
 * Pull a public SKILL URL — a raw `SKILL.md`, a package archive, or a GitHub
 * file, directory, or repository page. GitHub pages resolve through the
 * contents API first, because the raw host is unreachable on some networks.
 * The body is only fetched and named here; parsing a package stays with the
 * server import endpoint that already handles ZIP and SKILL.md.
 * @param input the public URL the operator pasted
 * @param fetchImpl the fetch implementation to use (Chromium by default, injectable for tests)
 * @param path repository-relative SKILL.md to read, when the operator chose one
 * @returns the file name and raw bytes to import
 * @throws when the URL is not http(s), the response fails, or the body is too large
 */
export async function fetchSkillSource(input: string, fetchImpl?: typeof fetch, path?: string): Promise<SkillSource> {
  const impl = fetchImpl ?? chromiumFetch as typeof fetch
  const pasted = input.trim()
  let target: GitHubTarget | undefined
  let url: URL
  try {
    target = githubTarget(pasted)
    url = new URL(rawSourceUrl(pasted))
  } catch {
    throw new Error('地址格式不正确')
  }
  if (url.protocol !== 'http:' && url.protocol !== 'https:') {
    throw new Error('只支持 http 或 https 链接')
  }
  if (target !== undefined && path !== undefined) {
    return withinLimit(await readGitHubFile(target, path, impl))
  }
  if (target === undefined) return withinLimit(await fetchDirect(url, impl))
  try {
    return withinLimit(await fetchFromGitHub(target, impl))
  } catch (apiError) {
    try {
      return withinLimit(await fetchDirect(url, impl))
    } catch {
      throw apiError
    }
  }
}
