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
  defaultDeepersonalHome,
  deepersonalCachePath,
  deepersonalHomeDisplay,
  deepersonalHomePath,
  deepersonalPath,
  expandHomePath,
  resolveAgentsHome,
  resolveDeepersonalHome,
} from '@deepersonal/home-paths'

afterEach(() => {
  vi.unstubAllEnvs()
})

describe('deepersonal path helpers', () => {
  it('owns the shared default DEEPERSONAL home directory name', () => {
    expect(DEEPERSONAL_HOME_DIR_NAME).toBe('.deepersonal')
    expect(DEFAULT_DEEPERSONAL_HOME_DISPLAY).toBe('~/.deepersonal')
    expect(defaultDeepersonalHome()).toBe(join(homedir(), '.deepersonal'))
  })

  it('expands tilde paths without changing non-tilde paths', () => {
    expect(expandHomePath('~')).toBe(homedir())
    expect(expandHomePath('~/.deepersonal')).toBe(join(homedir(), '.deepersonal'))
    expect(expandHomePath('~\\.deepersonal')).toBe(join(homedir(), '.deepersonal'))
    expect(expandHomePath('/tmp/.deepersonal')).toBe('/tmp/.deepersonal')
    expect(expandHomePath('~other/.deepersonal')).toBe('~other/.deepersonal')
  })

  it('resolves explicit path before DEEPERSONAL_HOME and the default', () => {
    const envHome = join(homedir(), 'env-deepersonal')

    expect(resolveDeepersonalHome('/tmp/explicit-deepersonal', { DEEPERSONAL_HOME: '~/env-deepersonal' })).toBe(resolve('/tmp/explicit-deepersonal'))
    expect(resolveDeepersonalHome(undefined, { DEEPERSONAL_HOME: '~/env-deepersonal' })).toBe(envHome)
    expect(resolveDeepersonalHome(undefined, {})).toBe(defaultDeepersonalHome())
  })

  it('treats an empty or whitespace-only DEEPERSONAL_HOME as unset', () => {
    expect(resolveDeepersonalHome(undefined, { DEEPERSONAL_HOME: '' })).toBe(defaultDeepersonalHome())
    expect(resolveDeepersonalHome(undefined, { DEEPERSONAL_HOME: '   ' })).toBe(defaultDeepersonalHome())
  })

  it('ignores the legacy DEEPERSONAL home and agents variables', () => {
    const legacy = { DEEPERSONAL_HOME: '/tmp/legacy-deepersonal', DEEPERSONAL_AGENTS_HOME: '/tmp/legacy-agents' }
    expect(resolveDeepersonalHome(undefined, legacy)).toBe(defaultDeepersonalHome())
    expect(resolveAgentsHome(undefined, legacy)).toBe(defaultAgentsHome())
  })

  it('joins child segments onto the resolved DEEPERSONAL_HOME', () => {
    vi.stubEnv('DEEPERSONAL_HOME', '~/env-deepersonal')
    expect(deepersonalHomePath()).toBe(join(homedir(), 'env-deepersonal'))
    expect(deepersonalHomePath('storages', 'cache')).toBe(join(homedir(), 'env-deepersonal', 'storages', 'cache'))
  })

  it('labels a resolved home by whether it is the default root', () => {
    expect(deepersonalHomeDisplay(resolve(defaultDeepersonalHome()))).toBe('~/.deepersonal')
    expect(deepersonalHomeDisplay('/some/other/root')).toBe('$DEEPERSONAL_HOME')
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
    ['~/env-deepersonal', join(homedir(), 'env-deepersonal')],
    ['./relative-deepersonal', resolve('./relative-deepersonal')],
  ] as const)('resolves cache paths with DEEPERSONAL_HOME=%j', (home, expectedHome) => {
    vi.stubEnv('DEEPERSONAL_HOME', home)
    try {
      expect(deepersonalCachePath()).toBe(join(expectedHome, 'cache'))
      expect(deepersonalCachePath('models', 'index.json')).toBe(join(expectedHome, 'cache', 'models', 'index.json'))
    } finally {
      vi.unstubAllEnvs()
    }
  })

  it('resolves configured cache homes before the environment', () => {
    vi.stubEnv('DEEPERSONAL_HOME', '~/env-deepersonal')
    try {
      expect(deepersonalCachePath({ deepersonalHome: '~/explicit-deepersonal' })).toBe(join(homedir(), 'explicit-deepersonal', 'cache'))
      expect(deepersonalCachePath({ deepersonalHome: './explicit-deepersonal' }, 'attachments', 'request-images'))
        .toBe(resolve('./explicit-deepersonal/cache/attachments/request-images'))
      expect(deepersonalCachePath({}, 'attachments')).toBe(join(homedir(), 'env-deepersonal', 'cache', 'attachments'))
    } finally {
      vi.unstubAllEnvs()
    }
  })

  it.each([
    [undefined, join(homedir(), '.deepersonal')],
    ['', join(homedir(), '.deepersonal')],
    ['~/env-deepersonal', join(homedir(), 'env-deepersonal')],
    ['./relative-deepersonal', resolve('./relative-deepersonal')],
  ] as const)('resolves category paths with DEEPERSONAL_HOME=%j', (home, expectedHome) => {
    vi.stubEnv('DEEPERSONAL_HOME', home)
    for (const category of ['config', 'data', 'state', 'cache', 'backup'] as const) {
      expect(deepersonalPath(category)).toBe(join(expectedHome, category))
      expect(deepersonalPath(category, 'owner', 'file.json')).toBe(join(expectedHome, category, 'owner', 'file.json'))
    }
  })

  it('resolves a configured category home before the environment', () => {
    vi.stubEnv('DEEPERSONAL_HOME', '~/env-deepersonal')
    expect(deepersonalPath({ category: 'state', deepersonalHome: '~/explicit-deepersonal' }, 'logs')).toBe(join(homedir(), 'explicit-deepersonal', 'state', 'logs'))
    expect(deepersonalPath({ category: 'data', deepersonalHome: undefined })).toBe(join(homedir(), 'env-deepersonal', 'data'))
  })

  it('canonicalizes a watcher ancestor while preserving a missing suffix', async () => {
    const root = await mkdtemp(join(tmpdir(), 'deepersonal-watch-path-'))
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
