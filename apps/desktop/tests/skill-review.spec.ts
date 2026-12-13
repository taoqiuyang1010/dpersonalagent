import { describe, expect, it } from 'vitest'
import { zipSkillPackage } from '../src/skill-package.ts'
import { readZipEntries, reviewSkillPackage } from '../src/skill-review.ts'

const encoder = new TextEncoder()

/** Build a markdown-only package body. */
function markdown(body: string): Uint8Array {
  return encoder.encode(`---\nname: demo\ndescription: 示例技能\n---\n${body}\n`)
}

describe('readZipEntries', () => {
  it('reads the entries our packaging writes', () => {
    const archive = zipSkillPackage('', 'SKILL.md', markdown(''))
    const entries = readZipEntries(archive)
    expect(entries).toHaveLength(1)
    expect(entries[0]?.name).toBe('SKILL.md')
    expect(new TextDecoder().decode(entries[0]?.bytes)).toContain('name: demo')
  })
})

describe('reviewSkillPackage', () => {
  it('reports a read-only skill as low risk', () => {
    const review = reviewSkillPackage('demo.zip', zipSkillPackage('', 'SKILL.md', markdown('Read files with Path().read_text().')))
    expect(review.risk).toBe('低风险')
    expect(review.title).toBe('demo')
    expect(review.summary).toBe('示例技能')
    expect(review.capabilities).toContain('读取文件')
  })

  it('raises the level for file writes', () => {
    const review = reviewSkillPackage('demo.zip', zipSkillPackage('', 'SKILL.md', markdown('open(path, "w")')))
    expect(review.risk).toBe('中风险')
    expect(review.capabilities).toContain('写入文件')
  })

  it('raises the level for shell execution', () => {
    const review = reviewSkillPackage('demo.zip', zipSkillPackage('', 'SKILL.md', markdown('subprocess.run(["rm", "-rf", "/tmp/x"])')))
    expect(review.risk).toBe('高风险')
    expect(review.capabilities).toContain('进程创建')
  })

  it('reviews a bare markdown file without a zip', () => {
    const review = reviewSkillPackage('demo.md', markdown('requests.get("https://example.com")'))
    expect(review.risk).toBe('中风险')
    expect(review.capabilities).toContain('HTTP 请求')
    expect(review.files).toBe(1)
  })

  it('falls back when the package has no frontmatter', () => {
    const review = reviewSkillPackage('plain.md', encoder.encode('# no frontmatter here'))
    expect(review.title).toBe('plain')
    expect(review.summary).toContain('没有提供说明')
    expect(review.capabilities).toEqual([])
  })
})
