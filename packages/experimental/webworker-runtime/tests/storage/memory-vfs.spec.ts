/**
 * The identity, timestamp, link, mutation, and durability-sink guarantees
 * MemoryVfs owes its consumers, asserted directly rather than through the
 * `node:fs` bridge.
 *
 * `deepersonal-fs-local` builds a version token from `dev:ino:size:mtimeNs:ctimeNs` and
 * refuses a write whose token moved since it read. Two properties carry that:
 * `ino` identifies the entry at a path, and `mtimeMs` moves on every write. The
 * timestamp cases freeze the clock, because these writes are in memory and two
 * revisions routinely land in the same millisecond — a real-clock test passes
 * whether or not the strict increment exists.
 */
import { afterEach, describe, expect, it, vi } from 'vitest'
import { MemoryVfs } from '../../src/storage/memory.ts'
import type { VfsBigIntStats, VfsMutation, VfsMutationSink, VfsStats } from '../../src/storage/types.ts'

const identity = (vfs: MemoryVfs, path: string): bigint =>
  (vfs.statSync(path, { bigint: true }) as VfsBigIntStats).ino

const linkCount = (vfs: MemoryVfs, path: string): bigint =>
  (vfs.statSync(path, { bigint: true }) as VfsBigIntStats).nlink

const modified = (vfs: MemoryVfs, path: string): number => (vfs.statSync(path) as VfsStats).mtimeMs

afterEach(() => { vi.restoreAllMocks() })

describe('entry identity', () => {
  it('distinguishes paths and holds each identity across repeated stats', () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/one.txt', 'one')
    vfs.seed('/deepersonal/two.txt', 'two')
    const first = identity(vfs, '/deepersonal/one.txt')
    expect(identity(vfs, '/deepersonal/two.txt')).not.toBe(first)
    expect(identity(vfs, '/deepersonal/one.txt')).toBe(first)
  })

  it('forgets the identities under a directory removed as a subtree', () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/skills/git/SKILL.md', '# git\n')
    const before = identity(vfs, '/deepersonal/skills/git/SKILL.md')
    vfs.rmSync('/deepersonal/skills', { recursive: true })
    vfs.seed('/deepersonal/skills/git/SKILL.md', '# git rebuilt\n')
    expect(identity(vfs, '/deepersonal/skills/git/SKILL.md')).not.toBe(before)
  })

  it('moves the source identity when a file replaces another path', () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/from.txt', 'moved')
    vfs.seed('/deepersonal/to.txt', 'replaced')
    const [source, destination] = [identity(vfs, '/deepersonal/from.txt'), identity(vfs, '/deepersonal/to.txt')]
    vfs.renameSync('/deepersonal/from.txt', '/deepersonal/to.txt')
    const renamed = identity(vfs, '/deepersonal/to.txt')
    expect(vfs.readFileSync('/deepersonal/to.txt', 'utf8')).toBe('moved')
    expect([renamed === source, renamed === destination]).toEqual([true, false])
  })
})

describe('modification time', () => {
  it('hydrates explicit metadata without confusing timestamps with permission bits', () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/restored', 'value', { mode: 0o600, mtimeMs: 1_600_000_000_000 })
    vfs.seedDirectory('/deepersonal/restored-directory', { mode: 0o700, mtimeMs: 1_600_000_000_001 })
    const stats = vfs.statSync('/deepersonal/restored') as VfsStats
    const directory = vfs.statSync('/deepersonal/restored-directory') as VfsStats
    expect([stats.mode & 0o777, stats.mtimeMs]).toEqual([0o600, 1_600_000_000_000])
    expect([directory.mode & 0o777, directory.mtimeMs]).toEqual([0o700, 1_600_000_000_001])
  })

  it('advances on every write even while the clock stands still', () => {
    vi.spyOn(Date, 'now').mockReturnValue(1_700_000_000_000)
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/log.jsonl', 'first\n')
    const seeded = modified(vfs, '/deepersonal/log.jsonl')
    vfs.writeFileSync('/deepersonal/log.jsonl', 'second\n')
    const written = modified(vfs, '/deepersonal/log.jsonl')
    vfs.appendFileSync('/deepersonal/log.jsonl', 'third\n')
    const appended = modified(vfs, '/deepersonal/log.jsonl')
    vfs.truncateSync('/deepersonal/log.jsonl', 6)
    const truncated = modified(vfs, '/deepersonal/log.jsonl')
    expect([written > seeded, appended > written, truncated > appended]).toEqual([true, true, true])
    // One millisecond per revision: the increment is the minimum that separates
    // two tokens, not a coarser bump that would skew a real timestamp.
    expect(truncated - seeded).toBe(3)
  })

  it('takes the clock once the clock has passed the entry', () => {
    const clock = vi.spyOn(Date, 'now').mockReturnValue(1_700_000_000_000)
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/log.jsonl', 'first\n')
    clock.mockReturnValue(1_700_000_005_000)
    vfs.writeFileSync('/deepersonal/log.jsonl', 'second\n')
    expect(modified(vfs, '/deepersonal/log.jsonl')).toBe(1_700_000_005_000)
  })

  it('extends truncation with zero bytes', async () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/file', new Uint8Array([1, 2]))
    vfs.truncateSync('/deepersonal/file', 5)
    expect([...vfs.readFileSync('/deepersonal/file') as Uint8Array]).toEqual([1, 2, 0, 0, 0])
    const handle = vfs.open('/deepersonal/file', 'r+')
    await handle.truncate(7)
    expect([...vfs.readFileSync('/deepersonal/file') as Uint8Array]).toEqual([1, 2, 0, 0, 0, 0, 0])
  })

  it('advances a directory only when its immediate entry set changes', () => {
    vi.spyOn(Date, 'now').mockReturnValue(1_700_000_000_000)
    const vfs = new MemoryVfs()
    vfs.seedDirectory('/deepersonal/workspace')
    const empty = modified(vfs, '/deepersonal/workspace')
    vfs.writeFileSync('/deepersonal/workspace/file.txt', 'one')
    const created = modified(vfs, '/deepersonal/workspace')
    vfs.writeFileSync('/deepersonal/workspace/file.txt', 'two')
    const rewritten = modified(vfs, '/deepersonal/workspace')
    vfs.rmSync('/deepersonal/workspace/file.txt')
    const removed = modified(vfs, '/deepersonal/workspace')
    expect([created > empty, rewritten === created, removed > rewritten]).toEqual([true, true, true])
  })
})

describe('mutation publication', () => {
  it('publishes only committed runtime changes and keeps image seeding silent', () => {
    const vfs = new MemoryVfs()
    const mutations: VfsMutation[] = []
    vfs.subscribe((mutation) => { mutations.push(mutation) })
    vfs.seed('/deepersonal/seeded.txt', 'seeded')
    expect(mutations).toEqual([])
    vfs.writeFileSync('/deepersonal/seeded.txt', 'changed')
    vfs.mkdirSync('/deepersonal/created')
    vfs.chmodSync('/deepersonal/created', 0o700)
    vfs.renameSync('/deepersonal/seeded.txt', '/deepersonal/renamed.txt')
    vfs.rmSync('/deepersonal/created', { recursive: true })
    expect(mutations.map(mutation => ({
      kind: mutation.kind,
      path: mutation.path,
      ...mutation.kind === 'write' ? { entryChanged: mutation.entryChanged } : {},
      ...mutation.kind === 'chmod' ? { mode: mutation.mode } : {},
    }))).toEqual([
      { kind: 'write', path: '/deepersonal/seeded.txt', entryChanged: false },
      { kind: 'mkdir', path: '/deepersonal/created' },
      { kind: 'chmod', path: '/deepersonal/created', mode: 0o700 },
      { kind: 'remove', path: '/deepersonal/seeded.txt' },
      { kind: 'write', path: '/deepersonal/renamed.txt', entryChanged: true },
      { kind: 'remove', path: '/deepersonal/created' },
    ])
    const renamed = mutations[4]
    expect(renamed?.kind === 'write' && new TextDecoder().decode(renamed.bytes)).toBe('changed')
    expect(() => { vfs.writeFileSync('/missing/file', 'no') }).toThrow(/ENOENT/)
    expect(mutations).toHaveLength(6)
  })

  it('contains a faulty observer and lets disposal stop later notifications', () => {
    const vfs = new MemoryVfs()
    vfs.seedDirectory('/deepersonal')
    const reported = vi.spyOn(console, 'error').mockImplementation(() => {})
    const first = vfs.subscribe(() => { throw new Error('observer failed') })
    const seen: string[] = []
    const second = vfs.subscribe((mutation) => { seen.push(mutation.path) })
    vfs.writeFileSync('/deepersonal/one', '1')
    first()
    second()
    vfs.writeFileSync('/deepersonal/two', '2')
    expect(seen).toEqual(['/deepersonal/one'])
    expect(reported).toHaveBeenCalledOnce()
  })

  it('feeds the same complete mutations to a durable sink and live subscribers', async () => {
    const recorded: VfsMutation[] = []
    let flushes = 0
    const sink: VfsMutationSink = {
      record: (mutation) => { recorded.push(mutation) },
      flush: async () => { flushes += 1 },
    }
    const vfs = new MemoryVfs({ sink })
    vfs.seedDirectory('/deepersonal')
    const observed: VfsMutation[] = []
    vfs.subscribe((mutation) => { observed.push(mutation) })
    vfs.writeFileSync('/deepersonal/log', 'a')
    vfs.appendFileSync('/deepersonal/log', 'bc')
    await vfs.flush()
    expect(observed).toEqual(recorded)
    expect(observed[0]).toBe(recorded[0])
    expect(recorded[0]).toMatchObject({ kind: 'write', path: '/deepersonal/log', mode: 0o644, entryChanged: true })
    expect(recorded[1]).toMatchObject({ kind: 'write', path: '/deepersonal/log', mode: 0o644, entryChanged: false, appendedFrom: 1 })
    expect(recorded[1]?.kind === 'write' && new TextDecoder().decode(recorded[1].bytes)).toBe('abc')
    expect(flushes).toBe(1)
  })

  it('publishes descriptor writes at the file identity current path', () => {
    const mutations: VfsMutation[] = []
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/source', 'old')
    const descriptor = vfs.openFileSync('/deepersonal/source', 'r+')
    vfs.subscribe((mutation) => { mutations.push(mutation) })
    vfs.renameSync('/deepersonal/source', '/deepersonal/destination')
    mutations.length = 0
    descriptor.write(0, new TextEncoder().encode('new'))
    expect(mutations.map(mutation => mutation.path)).toEqual(['/deepersonal/destination'])
    expect(vfs.readFileSync('/deepersonal/destination', 'utf8')).toBe('new')
    vfs.unlinkSync('/deepersonal/destination')
    mutations.length = 0
    descriptor.write(0, new TextEncoder().encode('detached'))
    expect(mutations).toEqual([])
    expect(new TextDecoder().decode(descriptor.read(0, descriptor.stat().size))).toBe('detached')
  })

  it('reports the path identity through a BigInt file handle stat', async () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/session.lock', '')
    const handle = vfs.open('/deepersonal/session.lock', 'w')
    const held = await handle.stat({ bigint: true }) as VfsBigIntStats
    const current = vfs.statSync('/deepersonal/session.lock', { bigint: true }) as VfsBigIntStats

    expect([held.dev, held.ino]).toEqual([current.dev, current.ino])
    await handle.chmod(0o600)
    expect((vfs.statSync('/deepersonal/session.lock') as VfsStats).mode & 0o777).toBe(0o600)
    await handle.close()
  })

  it('decomposes a directory rename into replayable destination state', () => {
    const recorded: VfsMutation[] = []
    const vfs = new MemoryVfs({
      sink: { record: (mutation) => { recorded.push(mutation) }, flush: () => Promise.resolve() },
    })
    vfs.seedDirectory('/deepersonal/staging/nested', { mode: 0o700 })
    vfs.seed('/deepersonal/staging/nested/file', 'value', { mode: 0o600 })
    vfs.renameSync('/deepersonal/staging', '/deepersonal/published')

    expect(recorded.map(mutation => [mutation.kind, mutation.path])).toEqual([
      ['remove', '/deepersonal/staging'],
      ['mkdir', '/deepersonal/published'],
      ['mkdir', '/deepersonal/published/nested'],
      ['write', '/deepersonal/published/nested/file'],
    ])
    expect(recorded[3]).toMatchObject({ kind: 'write', mode: 0o600, entryChanged: true })
    expect(recorded[3]?.kind === 'write' && new TextDecoder().decode(recorded[3].bytes)).toBe('value')
  })
})

describe('directory rename', () => {
  it('rejects file, non-empty directory, and missing-parent destinations before mutation', () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/source/nested/file', 'source')
    vfs.seed('/deepersonal/file', 'destination')
    vfs.seed('/deepersonal/non-empty/child', 'destination')
    const mutations: VfsMutation[] = []
    vfs.subscribe((mutation) => { mutations.push(mutation) })

    expect(() => { vfs.renameSync('/deepersonal/source', '/deepersonal/file') })
      .toThrow(expect.objectContaining({ code: 'ENOTDIR' }))
    expect(() => { vfs.renameSync('/deepersonal/source', '/deepersonal/non-empty') })
      .toThrow(expect.objectContaining({ code: 'ENOTEMPTY' }))
    expect(() => { vfs.renameSync('/deepersonal/source', '/missing/destination') })
      .toThrow(expect.objectContaining({ code: 'ENOENT' }))

    expect(vfs.readFileSync('/deepersonal/source/nested/file', 'utf8')).toBe('source')
    expect(vfs.readFileSync('/deepersonal/file', 'utf8')).toBe('destination')
    expect(vfs.readFileSync('/deepersonal/non-empty/child', 'utf8')).toBe('destination')
    expect(mutations).toEqual([])
  })

  it('replaces an empty directory with the source subtree', () => {
    const vfs = new MemoryVfs()
    vfs.seedDirectory('/deepersonal/source/nested', { mode: 0o700 })
    vfs.seed('/deepersonal/source/nested/file', 'source')
    vfs.seedDirectory('/deepersonal/destination', { mode: 0o711 })

    vfs.renameSync('/deepersonal/source', '/deepersonal/destination')

    expect(vfs.existsSync('/deepersonal/source')).toBe(false)
    expect(vfs.readFileSync('/deepersonal/destination/nested/file', 'utf8')).toBe('source')
    expect((vfs.statSync('/deepersonal/destination') as VfsStats).mode & 0o777).toBe(0o755)
    expect((vfs.statSync('/deepersonal/destination/nested') as VfsStats).mode & 0o777).toBe(0o700)
  })
})

describe('hard links', () => {
  it('shares identity, bytes, and mode until one name is removed', () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/session.jsonl', 'committed\n')
    vfs.linkSync('/deepersonal/session.jsonl', '/deepersonal/session-latest.jsonl')
    vfs.linkSync('/deepersonal/session-latest.jsonl', '/deepersonal/session-archive.jsonl')
    expect(identity(vfs, '/deepersonal/session-latest.jsonl')).toBe(identity(vfs, '/deepersonal/session.jsonl'))
    expect(linkCount(vfs, '/deepersonal/session.jsonl')).toBe(3n)
    expect(vfs.readFileSync('/deepersonal/session-latest.jsonl', 'utf8')).toBe('committed\n')
    const changedPaths: string[] = []
    vfs.subscribe((mutation) => { changedPaths.push(mutation.path) })
    vfs.appendFileSync('/deepersonal/session.jsonl', 'appended\n')
    expect(changedPaths).toEqual([
      '/deepersonal/session.jsonl',
      '/deepersonal/session-latest.jsonl',
      '/deepersonal/session-archive.jsonl',
    ])
    expect(vfs.readFileSync('/deepersonal/session.jsonl', 'utf8')).toBe('committed\nappended\n')
    expect(vfs.readFileSync('/deepersonal/session-latest.jsonl', 'utf8')).toBe('committed\nappended\n')
    vfs.chmodSync('/deepersonal/session-latest.jsonl', 0o600)
    expect((vfs.statSync('/deepersonal/session.jsonl') as VfsStats).mode & 0o777).toBe(0o600)
    vfs.unlinkSync('/deepersonal/session-latest.jsonl')
    expect(linkCount(vfs, '/deepersonal/session.jsonl')).toBe(2n)
    vfs.unlinkSync('/deepersonal/session-archive.jsonl')
    expect(linkCount(vfs, '/deepersonal/session.jsonl')).toBe(1n)
    expect(vfs.readFileSync('/deepersonal/session.jsonl', 'utf8')).toBe('committed\nappended\n')
  })

  it('treats rename between names of the same node as a no-op', () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/source', 'value')
    vfs.linkSync('/deepersonal/source', '/deepersonal/alias')
    const mutations: VfsMutation[] = []
    vfs.subscribe((mutation) => { mutations.push(mutation) })

    vfs.renameSync('/deepersonal/source', '/deepersonal/alias')

    expect(vfs.readFileSync('/deepersonal/source', 'utf8')).toBe('value')
    expect(vfs.readFileSync('/deepersonal/alias', 'utf8')).toBe('value')
    expect(linkCount(vfs, '/deepersonal/source')).toBe(2n)
    expect(mutations).toEqual([])
  })

  it('retargets linked names through file replacement and directory moves', () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/replacement', 'replacement')
    vfs.seed('/deepersonal/target', 'old')
    vfs.linkSync('/deepersonal/target', '/deepersonal/target-alias')
    const replaced = vfs.openFileSync('/deepersonal/target', 'r+')
    vfs.renameSync('/deepersonal/replacement', '/deepersonal/target')
    const mutations: VfsMutation[] = []
    vfs.subscribe((mutation) => { mutations.push(mutation) })

    replaced.write(0, new TextEncoder().encode('changed'))
    expect(mutations.map(mutation => mutation.path)).toEqual(['/deepersonal/target-alias'])
    expect(vfs.readFileSync('/deepersonal/target', 'utf8')).toBe('replacement')
    expect(vfs.readFileSync('/deepersonal/target-alias', 'utf8')).toBe('changed')
    expect(linkCount(vfs, '/deepersonal/target-alias')).toBe(1n)

    vfs.seed('/deepersonal/tree/file', 'tree')
    vfs.linkSync('/deepersonal/tree/file', '/deepersonal/outside')
    const moved = vfs.openFileSync('/deepersonal/tree/file', 'r+')
    vfs.renameSync('/deepersonal/tree', '/deepersonal/moved')
    mutations.length = 0
    moved.write(0, new TextEncoder().encode('moved'))
    expect(mutations.map(mutation => mutation.path)).toEqual(['/deepersonal/outside', '/deepersonal/moved/file'])
    expect(linkCount(vfs, '/deepersonal/moved/file')).toBe(2n)

    vfs.rmSync('/deepersonal/moved', { recursive: true })
    mutations.length = 0
    moved.write(0, new TextEncoder().encode('kept!'))
    expect(mutations.map(mutation => mutation.path)).toEqual(['/deepersonal/outside'])
    expect(vfs.readFileSync('/deepersonal/outside', 'utf8')).toBe('kept!')
    expect(linkCount(vfs, '/deepersonal/outside')).toBe(1n)
  })

  it('rejects renaming a file over an existing directory', () => {
    const vfs = new MemoryVfs()
    vfs.seed('/deepersonal/file', 'value')
    vfs.seedDirectory('/deepersonal/directory')
    expect(() => { vfs.renameSync('/deepersonal/file', '/deepersonal/directory') }).toThrow(expect.objectContaining({ code: 'EISDIR' }))
    expect(vfs.readFileSync('/deepersonal/file', 'utf8')).toBe('value')
    expect(vfs.statSync('/deepersonal/directory').isDirectory()).toBe(true)
  })
})
