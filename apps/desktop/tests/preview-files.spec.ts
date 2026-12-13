/** Preview temp files stay bounded across launches: only expired previews are removed. */
import { mkdtemp, readdir, rm, utimes, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { basename, join } from 'node:path'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { previewFilePath, prunePreviewFiles, safePreviewName } from '../src/preview-files.ts'

const DAY_MS = 24 * 60 * 60 * 1000
let root = ''

beforeEach(async () => {
  root = await mkdtemp(join(tmpdir(), 'deepersonal-preview-spec-'))
})

afterEach(async () => {
  await rm(root, { recursive: true, force: true })
})

describe('prunePreviewFiles', () => {
  it('removes an expired preview, keeps a fresh one, and ignores unrelated files', async () => {
    const now = Date.now()
    const stale = previewFilePath(root, 'stale-token', '运维管理流程.pdf')
    const fresh = previewFilePath(root, 'fresh-token', 'fresh.pdf')
    const unrelated = join(root, 'notes.txt')
    await writeFile(stale, 'stale')
    await writeFile(fresh, 'fresh')
    await writeFile(unrelated, 'notes')
    const longAgo = new Date(now - 2 * DAY_MS)
    await utimes(stale, longAgo, longAgo)
    await utimes(unrelated, longAgo, longAgo)

    expect(await prunePreviewFiles(root, now)).toBe(1)
    expect((await readdir(root)).sort()).toEqual([basename(fresh), 'notes.txt'].sort())
  })

  it('keeps a preview that is still inside its window', async () => {
    const now = Date.now()
    const fresh = previewFilePath(root, 'recent-token', 'recent.docx')
    await writeFile(fresh, 'recent')

    expect(await prunePreviewFiles(root, now)).toBe(0)
    expect(await readdir(root)).toEqual([basename(fresh)])
  })

  it('treats a missing temp directory as nothing to prune', async () => {
    expect(await prunePreviewFiles(join(root, 'absent'), Date.now())).toBe(0)
  })
})

describe('safePreviewName', () => {
  it('keeps an ordinary name unchanged', () => {
    expect(safePreviewName('运维管理流程.pdf')).toBe('运维管理流程.pdf')
    expect(safePreviewName('SLA-v2 final.docx')).toBe('SLA-v2 final.docx')
  })

  it('replaces every separator and reserved character', () => {
    expect(safePreviewName('../../etc/passwd')).toBe('_.._etc_passwd')
    expect(safePreviewName('a\\b:c*d?e"f<g>h|i.txt')).toBe('a_b_c_d_e_f_g_h_i.txt')
  })

  it('drops leading dots so the name cannot escape or hide', () => {
    expect(safePreviewName('...secret.pdf')).toBe('secret.pdf')
  })

  it('falls back to a plain name when nothing survives', () => {
    expect(safePreviewName('')).toBe('document')
    expect(safePreviewName('   ')).toBe('document')
    expect(safePreviewName('...')).toBe('document')
  })
})
