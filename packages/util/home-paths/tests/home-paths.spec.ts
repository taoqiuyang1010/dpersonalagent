import { mkdir, mkdtemp, realpath, rm, symlink, writeFile } from 'node:fs/promises'
import { homedir, tmpdir } from 'node:os'
import { join, resolve } from 'node:path'
import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  AGENTS_HOME_DIR_NAME,
  DEFAULT_AGENTS_HOME_DISPLAY,
  DEFAULT_DEEPERSONAL_HOME_DISPLAY,
  DEEPERSONAL_HOME_DIR_NAME,
  agentsHomeDisplay,
  canonicalizeWatchPath,
  defaultAgentsHome,
  defaultDshHome,
  dshCachePath,
  dshHomeDisplay,
  dshHomePath,
  dshPath,
  expandHomePath,
  resolveAgentsHome,
  resolveDshHome,
} from '@deepersonal/home-paths'

afterEach(() => {
  vi.unstubAllEnvs()
})

describe('dsh path helpers', () => {
  it('owns the shared default DSH home directory name', () => {
    expect(DEEPERSONAL_HOME_DIR_NAME).toBe('.deepersonal')
    expect(DEFAULT_DEEPERSONAL_HOME_DISPLAY).toBe('~/.deepersonal')
    expect(defaultDshHome()).toBe(join(homedir(), '.deepersonal'))
  })

  it('expands tilde paths without changing non-tilde paths', () => {
    expect(expandHomePath('~')).toBe(homedir())
    expect(expandHomePath('~/.deepersonal')).toBe(join(homedir(), '.deepersonal'))
    expect(expandHomePath('~\\.deepersonal')).toBe(join(homedir(), '.deepersonal'))
    expect(expandHomePath('/tmp/.deepersonal')).toBe('/tmp/.deepersonal')
    expect(expandHomePath('~other/.deepersonal')).toBe('~other/.deepersonal')
  })

  it('resolves explicit path before DEEPERSONAL_HOME and the default', () => {
    const envHome = join(homedir(), 'env-dsh')

    expect(resolveDshHome('/tmp/explicit-dsh', { DEEPERSONAL_HOME: '~/env-dsh' })).toBe(resolve('/tmp/explicit-dsh'))
    expect(resolveDshHome(undefined, { DEEPERSONAL_HOME: '~/env-dsh' })).toBe(envHome)
    expect(resolveDshHome(undefined, {})).toBe(defaultDshHome())
  })

  it('treats an empty or whitespace-only DEEPERSONAL_HOME as unset', () => {
    expect(resolveDshHome(undefined, { DEEPERSONAL_HOME: '' })).toBe(defaultDshHome())
    expect(resolveDshHome(undefined, { DEEPERSONAL_HOME: '   ' })).toBe(defaultDshHome())
  })

  it('ignores the legacy DSH home and agents variables', () => {
    const legacy = { DSH_HOME: '/tmp/legacy-dsh', DSH_AGENTS_HOME: '/tmp/legacy-agents' }
    expect(resolveDshHome(undefined, legacy)).toBe(defaultDshHome())
    expect(resolveAgentsHome(undefined, legacy)).toBe(defaultAgentsHome())
  })

  it('joins child segments onto the resolved DEEPERSONAL_HOME', () => {
    vi.stubEnv('DEEPERSONAL_HOME', '~/env-dsh')
    expect(dshHomePath()).toBe(join(homedir(), 'env-dsh'))
    expect(dshHomePath('storages', 'cache')).toBe(join(homedir(), 'env-dsh', 'storages', 'cache'))
  })

  it('labels a resolved home by whether it is the default root', () => {
    expect(dshHomeDisplay(resolve(defaultDshHome()))).toBe('~/.deepersonal')
    expect(dshHomeDisplay('/some/other/root')).toBe('$DEEPERSONAL_HOME')
  })

  it('owns the shared default agents home directory name', () => {
    expect(AGENTS_HOME_DIR_NAME).toBe('.deepersonal-agents')
    expect(DEFAULT_AGENTS_HOME_DISPLAY).toBe('~/.deepersonal-agents')
    expect(defaultAgentsHome()).toBe(join(homedir(), '.deepersonal-agents'))
  })

  it('resolves an explicit agents home before DEEPERSONAL_AGENTS_HOME and the default', () => {
    const envHome = join(homedir(), 'env-agents')

    expect(resolveAgentsHome('/tmp/explicit-agents', { DEEPERSONAL_AGENTS_HOME: '~/env-agents' })).toBe(resolve('/tmp/explicit-agents'))
    expect(resolveAgentsHome(undefined, { DEEPERSONAL_AGENTS_HOME: '~/env-agents' })).toBe(envHome)
    expect(resolveAgentsHome(undefined, {})).toBe(defaultAgentsHome())
  })

  it('treats an empty or whitespace-only DEEPERSONAL_AGENTS_HOME as unset', () => {
    expect(resolveAgentsHome(undefined, { DEEPERSONAL_AGENTS_HOME: '' })).toBe(defaultAgentsHome())
    expect(resolveAgentsHome(undefined, { DEEPERSONAL_AGENTS_HOME: '   ' })).toBe(defaultAgentsHome())
  })

  it('labels a resolved agents home by whether it is the default root', () => {
    expect(agentsHomeDisplay(resolve(defaultAgentsHome()))).toBe('~/.deepersonal-agents')
    expect(agentsHomeDisplay('/some/other/root')).toBe('$DEEPERSONAL_AGENTS_HOME')
  })

  it.each([
    [undefined, join(homedir(), '.deepersonal')],
    ['', join(homedir(), '.deepersonal')],
    ['   ', join(homedir(), '.deepersonal')],
    ['~/env-dsh', join(homedir(), 'env-dsh')],
    ['./relative-dsh', resolve('./relative-dsh')],
  ] as const)('resolves cache paths with DEEPERSONAL_HOME=%j', (home, expectedHome) => {
    vi.stubEnv('DEEPERSONAL_HOME', home)
    try {
      expect(dshCachePath()).toBe(join(expectedHome, 'cache'))
      expect(dshCachePath('models', 'index.json')).toBe(join(expectedHome, 'cache', 'models', 'index.json'))
    } finally {
      vi.unstubAllEnvs()
    }
  })

  it('resolves configured cache homes before the environment', () => {
    vi.stubEnv('DEEPERSONAL_HOME', '~/env-dsh')
    try {
      expect(dshCachePath({ dshHome: '~/explicit-dsh' })).toBe(join(homedir(), 'explicit-dsh', 'cache'))
      expect(dshCachePath({ dshHome: './explicit-dsh' }, 'attachments', 'request-images'))
        .toBe(resolve('./explicit-dsh/cache/attachments/request-images'))
      expect(dshCachePath({}, 'attachments')).toBe(join(homedir(), 'env-dsh', 'cache', 'attachments'))
    } finally {
      vi.unstubAllEnvs()
    }
  })

  it.each([
    [undefined, join(homedir(), '.deepersonal')],
    ['', join(homedir(), '.deepersonal')],
    ['~/env-dsh', join(homedir(), 'env-dsh')],
    ['./relative-dsh', resolve('./relative-dsh')],
  ] as const)('resolves category paths with DEEPERSONAL_HOME=%j', (home, expectedHome) => {
    vi.stubEnv('DEEPERSONAL_HOME', home)
    for (const category of ['config', 'data', 'state', 'cache', 'backup'] as const) {
      expect(dshPath(category)).toBe(join(expectedHome, category))
      expect(dshPath(category, 'owner', 'file.json')).toBe(join(expectedHome, category, 'owner', 'file.json'))
    }
  })

  it('resolves a configured category home before the environment', () => {
    vi.stubEnv('DEEPERSONAL_HOME', '~/env-dsh')
    expect(dshPath({ category: 'state', dshHome: '~/explicit-dsh' }, 'logs')).toBe(join(homedir(), 'explicit-dsh', 'state', 'logs'))
    expect(dshPath({ category: 'data', dshHome: undefined })).toBe(join(homedir(), 'env-dsh', 'data'))
  })

  it('canonicalizes a watcher ancestor while preserving a missing suffix', async () => {
    const root = await mkdtemp(join(tmpdir(), 'dsh-watch-path-'))
    const target = join(root, 'target')
    const alias = join(root, 'alias')
    try {
      await mkdir(target)
      await symlink(target, alias, process.platform === 'win32' ? 'junction' : 'dir')
      await expect(canonicalizeWatchPath(alias)).resolves.toBe(await realpath(target))
      await expect(canonicalizeWatchPath(join(alias, 'later', 'config.yml'))).resolves.toBe(
        join(await realpath(target), 'later', 'config.yml'),
      )
      const file = join(root, 'file')
      await writeFile(file, 'not a directory')
      await expect(canonicalizeWatchPath(join(file, 'child'))).rejects.toMatchObject({ code: 'ENOTDIR' })
    } finally {
      await rm(root, { recursive: true, force: true })
    }
  })
})
