import { describe, expect, it } from 'vitest'
import { zipSkillPackage } from '../src/skill-package.ts'

/** Read the entry names and stored payloads back out of a store-only archive. */
function readArchive(archive: Uint8Array): Array<{ name: string; bytes: Uint8Array; crc: number }> {
  const view = new DataView(archive.buffer, archive.byteOffset, archive.byteLength)
  const entries: Array<{ name: string; bytes: Uint8Array; crc: number }> = []
  let offset = 0
  while (offset + 30 <= archive.byteLength && view.getUint32(offset, true) === 0x04034b50) {
    const crc = view.getUint32(offset + 14, true)
    const size = view.getUint32(offset + 18, true)
    const nameLength = view.getUint16(offset + 26, true)
    const extraLength = view.getUint16(offset + 28, true)
    const name = new TextDecoder().decode(archive.subarray(offset + 30, offset + 30 + nameLength))
    const start = offset + 30 + nameLength + extraLength
    entries.push({ name, bytes: archive.subarray(start, start + size), crc })
    offset = start + size
  }
  return entries
}

const markdown = new TextEncoder().encode('---\nname: docx\n---\n# docx\n')

describe('zipSkillPackage', () => {
  it('stores the markdown as SKILL.md at the archive root', () => {
    const archive = zipSkillPackage('', 'SKILL.md', markdown)
    const entries = readArchive(archive)
    expect(entries).toHaveLength(1)
    expect(entries[0]?.name).toBe('SKILL.md')
    expect(new TextDecoder().decode(entries[0]?.bytes)).toBe('---\nname: docx\n---\n# docx\n')
  })

  it('writes the central directory and end record', () => {
    const archive = zipSkillPackage('', 'SKILL.md', markdown)
    const view = new DataView(archive.buffer, archive.byteOffset, archive.byteLength)
    const endOffset = archive.byteLength - 22
    expect(view.getUint32(endOffset, true)).toBe(0x06054b50)
    expect(view.getUint16(endOffset + 8, true)).toBe(1)
    expect(view.getUint16(endOffset + 10, true)).toBe(1)
    const centralOffset = view.getUint32(endOffset + 16, true)
    expect(view.getUint32(centralOffset, true)).toBe(0x02014b50)
  })

  it('matches the CRC-32 of the stored content', () => {
    const archive = zipSkillPackage('', 'SKILL.md', markdown)
    const entries = readArchive(archive)
    // Known CRC-32 of the fixture payload, computed independently.
    expect(entries[0]?.crc).toBe(0x0A9E8F3D)
  })
})
