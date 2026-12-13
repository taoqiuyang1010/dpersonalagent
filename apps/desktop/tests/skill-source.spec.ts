import { describe, expect, it } from 'vitest'
import { MAX_SKILL_SOURCE_BYTES, fetchSkillSource, parseSkillMarkdown, rawSourceUrl } from '../src/skill-source.ts'

/** Build a fetch stand-in that answers with one canned body. */
function stubFetch(body: Uint8Array, init: { status?: number; contentLength?: string } = {}): typeof fetch {
  return (async () => new Response(body.buffer.slice(body.byteOffset, body.byteOffset + body.byteLength) as ArrayBuffer, {
    status: init.status ?? 200,
    headers: init.contentLength === undefined ? {} : { 'content-length': init.contentLength },
  })) as unknown as typeof fetch
}

/** Encode text the way the GitHub contents API returns file bodies. */
function base64(text: string): string {
  return Buffer.from(text, 'utf8').toString('base64')
}

/** Route requests by a URL predicate to canned responses. */
function routedFetch(routes: Array<[(url: string) => boolean, () => Response]>, seen: string[] = []): typeof fetch {
  return (async (input: URL | RequestInfo) => {
    const url = String(input)
    seen.push(url)
    const match = routes.find(([test]) => test(url))
    if (match === undefined) return new Response('not found', { status: 404 })
    return match[1]()
  }) as unknown as typeof fetch
}

const markdown = new TextEncoder().encode('# 质量评审\n\n## 目标\n')
const skillFile = (): Response => Response.json({ name: 'SKILL.md', path: 'SKILL.md', type: 'file', encoding: 'base64', content: base64('# 质量评审\n\n## 目标\n') })
const zip = new Uint8Array([0x50, 0x4b, 0x03, 0x04, 0x14, 0x00, 0x00])

describe('rawSourceUrl', () => {
  it('keeps a raw URL unchanged', () => {
    expect(rawSourceUrl('https://raw.githubusercontent.com/acme/skills/main/SKILL.md'))
      .toBe('https://raw.githubusercontent.com/acme/skills/main/SKILL.md')
  })

  it('maps a GitHub file page to its raw file', () => {
    expect(rawSourceUrl('https://github.com/acme/skills/blob/main/SKILL.md'))
      .toBe('https://raw.githubusercontent.com/acme/skills/main/SKILL.md')
  })

  it('maps a GitHub repository page to the root SKILL.md', () => {
    expect(rawSourceUrl('https://github.com/acme/skills')).toBe('https://raw.githubusercontent.com/acme/skills/HEAD/SKILL.md')
  })

  it('maps a GitHub tree page to that directory SKILL.md', () => {
    expect(rawSourceUrl('https://github.com/anthropics/skills/tree/main/skills/docx'))
      .toBe('https://raw.githubusercontent.com/anthropics/skills/main/skills/docx/SKILL.md')
  })

  it('keeps a non-GitHub host unchanged', () => {
    expect(rawSourceUrl('https://example.com/skills/pack.zip')).toBe('https://example.com/skills/pack.zip')
  })

  it('keeps a GitHub URL without a repository unchanged', () => {
    expect(rawSourceUrl('https://github.com/acme')).toBe('https://github.com/acme')
  })
})

describe('fetchSkillSource', () => {
  it('names a markdown body SKILL.md', async () => {
    const source = await fetchSkillSource('https://example.com/docs/readme.md', stubFetch(markdown))
    expect(source.fileName).toBe('readme.md')
    expect(source.bytes.byteLength).toBe(markdown.byteLength)
  })

  it('names a prose URL without a markdown file SKILL.md', async () => {
    const source = await fetchSkillSource('https://example.com/skills/quality', stubFetch(markdown))
    expect(source.fileName).toBe('quality.md')
  })

  it('keeps a package name for a zip body', async () => {
    const source = await fetchSkillSource('https://example.com/pack/skills.zip', stubFetch(zip))
    expect(source.fileName).toBe('skills.zip')
  })

  it('names an unnamed zip skill.zip', async () => {
    const source = await fetchSkillSource('https://example.com/download', stubFetch(zip))
    expect(source.fileName).toBe('skill.zip')
  })

  it('reads a GitHub repository through the contents API', async () => {
    const seen: string[] = []
    const impl = routedFetch([
      [url => url === 'https://api.github.com/repos/acme/skills/contents/', () => Response.json([{ name: 'SKILL.md', path: 'SKILL.md', type: 'file' }])],
      [url => url.startsWith('https://api.github.com/repos/acme/skills/contents/SKILL.md'), () => skillFile()],
    ], seen)
    const source = await fetchSkillSource('https://github.com/acme/skills', impl)
    expect(source.fileName).toBe('skill.md')
    expect(new TextDecoder().decode(source.bytes)).toContain('质量评审')
    expect(seen[0]).toContain('api.github.com')
  })

  it('reads the directory a GitHub tree URL names', async () => {
    const impl = routedFetch([
      [url => url === 'https://api.github.com/repos/anthropics/skills/contents/skills/docx?ref=main', () => Response.json([{ name: 'SKILL.md', path: 'skills/docx/SKILL.md', type: 'file' }])],
      [url => url.startsWith('https://api.github.com/repos/anthropics/skills/contents/skills/docx/SKILL.md'), () => skillFile()],
    ])
    const source = await fetchSkillSource('https://github.com/anthropics/skills/tree/main/skills/docx', impl)
    expect(source.fileName).toBe('docx.md')
  })

  it('finds a nested SKILL.md when the listing has none', async () => {
    const seen: string[] = []
    const impl = routedFetch([
      [url => url === 'https://api.github.com/repos/acme/skills/contents/', () => Response.json([{ name: 'README.md', path: 'README.md', type: 'file' }])],
      [url => url.startsWith('https://api.github.com/repos/acme/skills/git/trees/'), () => Response.json({ tree: [{ path: 'skills/office/SKILL.md', type: 'blob' }] })],
      [url => url.startsWith('https://api.github.com/repos/acme/skills/contents/skills/office/SKILL.md'), () => skillFile()],
    ], seen)
    const source = await fetchSkillSource('https://github.com/acme/skills', impl)
    expect(source.fileName).toBe('office.md')
    expect(seen.some(url => url.includes('git/trees/'))).toBe(true)
  })

  it('reports a repository without any SKILL.md', async () => {
    const impl = routedFetch([
      [url => url === 'https://api.github.com/repos/acme/skills/contents/', () => Response.json([{ name: 'README.md', path: 'README.md', type: 'file' }])],
      [url => url.startsWith('https://api.github.com/repos/acme/skills/git/trees/'), () => Response.json({ tree: [{ path: 'README.md', type: 'blob' }] })],
    ])
    await expect(fetchSkillSource('https://github.com/acme/skills', impl)).rejects.toThrow('该仓库没有 SKILL.md')
  })

  it('lists the candidates when a directory holds several SKILL.md files', async () => {
    const impl = routedFetch([
      [url => url === 'https://api.github.com/repos/acme/skills/contents/', () => Response.json([{ name: 'README.md', path: 'README.md', type: 'file' }])],
      [url => url.startsWith('https://api.github.com/repos/acme/skills/git/trees/'), () => Response.json({ tree: [{ path: 'a/SKILL.md', type: 'blob' }, { path: 'b/SKILL.md', type: 'blob' }] })],
    ])
    await expect(fetchSkillSource('https://github.com/acme/skills', impl)).rejects.toThrow('该目录有多个 SKILL.md')
  })

  it('reports a rate-limited contents API', async () => {
    const impl = routedFetch([
      [url => url.startsWith('https://api.github.com/'), () => new Response('{}', { status: 403 })],
      [url => url.startsWith('https://raw.githubusercontent.com/'), () => new Response('blocked', { status: 403 })],
    ])
    await expect(fetchSkillSource('https://github.com/acme/skills', impl)).rejects.toThrow('限流')
  })

  it('falls back to the raw host when the API fails', async () => {
    let rawTried = false
    const impl = (async (input: URL | RequestInfo) => {
      const url = String(input)
      if (url.startsWith('https://api.github.com/')) return new Response('{}', { status: 500 })
      rawTried = true
      return new Response(markdown)
    }) as unknown as typeof fetch
    const source = await fetchSkillSource('https://github.com/acme/skills', impl)
    expect(rawTried).toBe(true)
    expect(source.fileName).toBe('skill.md')
  })

  it('rejects a non-http URL', async () => {
    await expect(fetchSkillSource('file:///tmp/SKILL.md', stubFetch(markdown))).rejects.toThrow('只支持 http 或 https 链接')
  })

  it('rejects a failed response', async () => {
    await expect(fetchSkillSource('https://example.com/SKILL.md', stubFetch(markdown, { status: 404 }))).rejects.toThrow('拉取失败：HTTP 404')
  })

  it('names the host when the transport fails', async () => {
    const failing = (async () => { throw new TypeError('fetch failed') }) as unknown as typeof fetch
    await expect(fetchSkillSource('https://example.com/SKILL.md', failing)).rejects.toThrow('拉取失败（example.com）')
  })

  it('names a DNS failure', async () => {
    const failing = (async () => { throw Object.assign(new TypeError('fetch failed'), { cause: { code: 'ENOTFOUND' } }) }) as unknown as typeof fetch
    await expect(fetchSkillSource('https://example.com/SKILL.md', failing)).rejects.toThrow('域名解析失败（example.com）')
  })

  it('names a refused connection', async () => {
    const failing = (async () => { throw Object.assign(new Error('socket hang up'), { code: 'ECONNREFUSED' }) }) as unknown as typeof fetch
    await expect(fetchSkillSource('https://example.com/SKILL.md', failing)).rejects.toThrow('连接失败（example.com）：ECONNREFUSED')
  })

  it('names a timeout', async () => {
    const failing = (async () => { throw Object.assign(new Error('aborted'), { name: 'TimeoutError' }) }) as unknown as typeof fetch
    await expect(fetchSkillSource('https://example.com/SKILL.md', failing)).rejects.toThrow('拉取超时')
  })

  it('rejects a declared oversize body before reading it', async () => {
    await expect(fetchSkillSource('https://example.com/SKILL.md', stubFetch(markdown, { contentLength: String(MAX_SKILL_SOURCE_BYTES + 1) })))
      .rejects.toThrow('5 MB 上限')
  })

  it('rejects an undeclared oversize body after reading it', async () => {
    const huge = new Uint8Array(MAX_SKILL_SOURCE_BYTES + 1)
    await expect(fetchSkillSource('https://example.com/SKILL.md', stubFetch(huge))).rejects.toThrow('5 MB 上限')
  })

  it('rejects an unusable address', async () => {
    await expect(fetchSkillSource('not a url', stubFetch(markdown))).rejects.toThrow('地址格式不正确')
  })
})

describe('parseSkillMarkdown', () => {
  it('splits frontmatter fields from the body', () => {
    const parsed = parseSkillMarkdown('---\nname: docx\ndescription: "Word documents"\nwhen-to-use: when a .docx is involved\n---\n# Title\n\nBody\n')
    expect(parsed.name).toBe('docx')
    expect(parsed.displayName).toBe('docx')
    expect(parsed.description).toBe('Word documents')
    expect(parsed.whenToUse).toBe('when a .docx is involved')
    expect(parsed.body).toBe('# Title\n\nBody')
  })

  it('keeps the whole text when there is no frontmatter', () => {
    const parsed = parseSkillMarkdown('# 只有正文\n')
    expect(parsed.name).toBeUndefined()
    expect(parsed.body).toBe('# 只有正文')
  })

  it('reads a display name when the frontmatter carries one', () => {
    const parsed = parseSkillMarkdown("---\nname: quality\ndisplayName: '质量评审'\ncategory: quality\n---\nbody\n")
    expect(parsed.displayName).toBe('质量评审')
    expect(parsed.category).toBe('quality')
  })
})