/** Release family discovery, publish order, tag naming, and the bump judgements. */

import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join, resolve } from 'node:path'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { officialClientBuildEnvironment, writeClientBuildRecord } from '../client-build-environment.ts'
import { ON_DEMAND_BUNDLES } from '../../packages/util/official-bundles/src/bundles.ts'
import { releaseFamily, type ReleaseMember } from './families.ts'
import { compareVersions, nextVendorVersion, planShared, reachesPayload } from './bump.ts'

/**
 * A release member standing in for a manifest on disk.
 * @param directory - repository-relative package directory.
 * @param name - package name.
 * @param manifest - manifest fields the subject reads.
 * @returns The member.
 */
function member(directory: string, name: string, manifest: Record<string, unknown> = {}): ReleaseMember {
  return { directory, name, version: '0.0.1', manifest }
}

const roots: string[] = []

function write(path: string, content: string): void {
  mkdirSync(dirname(path), { recursive: true })
  writeFileSync(path, content)
}

function buildFixture(environment: Record<string, string>): string {
  const root = mkdtempSync(join(tmpdir(), 'deepersonal-release-build-'))
  roots.push(root)
  write(join(root, 'package.json'), `${JSON.stringify({ version: environment.DEEPERSONAL_CLIENT_VERSION ?? '0.0.1' })}\n`)
  write(join(root, 'apps/web/dist/index.html'), '<main></main>')
  write(join(root, 'packages/client/example/lib/client.js'), 'module.exports = {}\n')
  writeClientBuildRecord(root, environment)
  return root
}

afterEach(() => {
  for (const root of roots.splice(0)) rmSync(root, { recursive: true, force: true })
  vi.unstubAllEnvs()
})

describe('release families', () => {
  it('publishes all current experimental packages', () => {
    const members = releaseFamily('deepersonal').members(resolve(import.meta.dirname, '../..'))

    expect(members
      .filter(member => member.directory.startsWith('packages/experimental/'))
      .map(member => member.name)).toEqual([
      '@deepersonal/experimental-api-speech-to-text',
      '@deepersonal/experimental-auto-review',
      '@deepersonal/experimental-badge-skill-bundle',
      '@deepersonal/experimental-browser-use-chrome-devtools-mcp',
      '@deepersonal/experimental-browser-use-playwright-mcp',
      '@deepersonal/experimental-browser-use-runtime',
      '@deepersonal/experimental-browser-use-stagehand-native',
      '@deepersonal/experimental-claude-code-mods',
      '@deepersonal/experimental-client-ui-claude-code-mods',
      '@deepersonal/experimental-client-ui-cot-translation',
      '@deepersonal/experimental-client-ui-forge',
      '@deepersonal/experimental-client-ui-stats',
      '@deepersonal/experimental-client-ui-voice-input',
      '@deepersonal/experimental-computer-use-cua-driver-mcp',
      '@deepersonal/experimental-computer-use-cua-driver-native',
      '@deepersonal/experimental-cot-translation-bundle',
      '@deepersonal/cua-bundle',
      '@deepersonal/cua-macos',
      '@deepersonal/cua-mcp',
      '@deepersonal/cua-windows',
      '@deepersonal/cua',
      '@deepersonal/deepseek-chat-import',
      '@deepersonal/experimental-forge-bundle',
      '@deepersonal/experimental-forge-github',
      '@deepersonal/forge-gitlab',
      '@deepersonal/experimental-forge-session',
      '@deepersonal/experimental-forge',
      '@deepersonal/hook-protocol',
      '@deepersonal/hooks-claude-code',
      '@deepersonal/hooks-codex',
      '@deepersonal/experimental-inspector-profile',
      '@deepersonal/experimental-inspector',
      '@deepersonal/experimental-liveshare-protocol',
      '@deepersonal/experimental-liveshare',
      '@deepersonal/experimental-plugin-market-bundle',
      '@deepersonal/experimental-ralph-bundle',
      '@deepersonal/experimental-session-inspector',
      '@deepersonal/experimental-session-search',
      '@deepersonal/session-title-all-prompts-llm',
      '@deepersonal/experimental-session-titles-bundle',
      '@deepersonal/skill-badge',
      '@deepersonal/experimental-speech-to-text-sensevoice',
      '@deepersonal/experimental-speech-to-text',
      '@deepersonal/experimental-subagent-oar',
      '@deepersonal/experimental-terminal-bundle',
      '@deepersonal/terminal-panel',
      '@deepersonal/timeline',
      '@deepersonal/tool-ralph',
      '@deepersonal/tool-session-query',
      '@deepersonal/experimental-tool-subagent-oar',
      '@deepersonal/tool-terminal',
      '@deepersonal/experimental-tool-worktree',
      '@deepersonal/experimental-translator',
      '@deepersonal/experimental-voice-input-bundle',
      '@deepersonal/webhook-github',
      '@deepersonal/webhook',
      '@deepersonal/experimental-webworker-packer',
      '@deepersonal/experimental-webworker-runtime',
      '@deepersonal/experimental-worktree',
    ])
  })

  it('excludes private applications from the publish set', () => {
    const root = mkdtempSync(join(tmpdir(), 'deepersonal-release-private-'))
    roots.push(root)
    write(join(root, 'apps/public/package.json'), '{"name":"@deepersonal/public","version":"0.0.1"}\n')
    write(join(root, 'apps/private/package.json'), '{"name":"@deepersonal/private","version":"0.0.1","private":true}\n')

    expect(releaseFamily('deepersonal').members(root).map(entry => entry.name)).toEqual(['@deepersonal/public'])
  })

  it('publishes unlisted experimental packages while retaining private exclusions', () => {
    const root = mkdtempSync(join(tmpdir(), 'deepersonal-release-experimental-'))
    roots.push(root)
    write(join(root, 'packages/experimental/prototype/package.json'), JSON.stringify({
      name: '@deepersonal/experimental-prototype',
      version: '0.0.1',
      publishConfig: { access: 'public' },
    }))
    write(join(root, 'packages/experimental/inspector/package.json'), JSON.stringify({
      name: '@deepersonal/experimental-inspector',
      version: '0.0.1',
      private: true,
    }))

    expect(releaseFamily('deepersonal').members(root).map(entry => entry.name)).toEqual([
      '@deepersonal/experimental-prototype',
    ])
  })

  it('bumps private deepersonal workspaces without adding release tags', () => {
    const root = mkdtempSync(join(tmpdir(), 'deepersonal-release-version-'))
    roots.push(root)
    write(join(root, 'package.json'), '{"version":"0.0.1"}\n')
    write(join(root, 'apps/desktop/package.json'), '{"version":"0.0.1","private":true}\n')
    write(join(root, 'packages/experimental/prototype/package.json'), '{"version":"0.0.1","private":true}\n')
    write(join(root, 'packages/core/unselected/package.json'), '{"version":"0.0.1"}\n')

    const deepersonal = releaseFamily('deepersonal')
    const published = member('packages/core/published', '@deepersonal/published')
    const { planned } = planShared(deepersonal, root, [published], '0.0.2')

    expect(planned.map(entry => ({ path: entry.manifestPath, tag: entry.tag }))).toEqual([
      { path: 'package.json', tag: undefined },
      { path: 'packages/core/published/package.json', tag: 'deepersonal-v0.0.2' },
      { path: 'apps/desktop/package.json', tag: undefined },
      { path: 'packages/experimental/prototype/package.json', tag: undefined },
    ])
  })

  it.each(['0.0.2-alpha.1', '0.0.2-canary.1', '0.0.2-rc.1'])(
    'accepts the explicit deepersonal prerelease version %s',
    (version) => {
      const root = mkdtempSync(join(tmpdir(), 'deepersonal-release-prerelease-'))
      roots.push(root)
      write(join(root, 'package.json'), '{"version":"0.0.1"}\n')

      const deepersonal = releaseFamily('deepersonal')
      const published = member('packages/core/published', '@deepersonal/published')
      const plan = planShared(deepersonal, root, [published], version)

      expect(plan.version).toBe(version)
      expect(plan.planned[1]?.tag).toBe(`deepersonal-v${version}`)
    },
  )

  it('names one tag for the whole deepersonal family and one per vendored package', () => {
    const deepersonal = releaseFamily('deepersonal')
    const vendor = releaseFamily('vendor')
    const cli = member('apps/cli', '@deepersonal/app')
    const cordis = { ...member('vendor/cordis', '@deepersonal/cordis'), version: '4.0.1' }

    expect(deepersonal.tagFor(cli)).toBe('deepersonal-v0.0.1')
    expect(vendor.tagFor(cordis)).toBe('vendor-cordis-v4.0.1')
    // The prefix is constructed, not recovered from a tag: a version with a
    // hyphen would defeat any suffix-stripping.
    expect(vendor.tagPrefixFor({ ...cordis, version: '4.0.0-rc.7' })).toBe('vendor-cordis-v')
    expect(vendor.tagFor({ ...cordis, version: '4.0.0-rc.7' })).toBe('vendor-cordis-v4.0.0-rc.7')
  })

  it('assigns alpha and canary dist-tags only to deepersonal releases', () => {
    const deepersonal = releaseFamily('deepersonal')
    const vendor = releaseFamily('vendor')

    expect(deepersonal.distTagForVersion('0.0.2-alpha.1')).toBe('alpha')
    expect(deepersonal.distTagForVersion('0.0.2-canary.1')).toBe('canary')
    expect(deepersonal.distTagForVersion('0.0.2-rc.1')).toBe('next')
    expect(deepersonal.distTagForVersion('0.0.2')).toBeUndefined()
    expect(vendor.distTagForVersion('4.0.1-alpha.1')).toBe('next')
    expect(vendor.distTagForVersion('4.0.1-canary.1')).toBe('next')
  })

  it('rejects a family whose members disagree on the shared version', () => {
    const deepersonal = releaseFamily('deepersonal')
    const members = [member('apps/cli', '@deepersonal/app'), { ...member('apps/web', '@deepersonal/web-frontend'), version: '0.0.2' }]

    expect(() => { deepersonal.verifyVersions(members) }).toThrow(/must share one version/)
    expect(() => { deepersonal.verifyVersions([members[0]!]) }).not.toThrow()
  })

  it('accepts independent vendored versions and rejects an unpublishable one', () => {
    const vendor = releaseFamily('vendor')
    const members = [
      { ...member('vendor/cordis', '@deepersonal/cordis'), version: '4.0.1' },
      { ...member('vendor/cosmokit', '@deepersonal/cosmokit'), version: '1.8.2' },
    ]

    expect(() => { vendor.verifyVersions(members) }).not.toThrow()
    expect(() => { vendor.verifyVersions([{ ...members[0]!, version: 'latest' }]) }).toThrow(/unpublishable version/)
  })

  it('requires a current official client build only for deepersonal artifacts', () => {
    const deepersonal = releaseFamily('deepersonal')
    const vendor = releaseFamily('vendor')
    const officialEnvironment = officialClientBuildEnvironment(resolve(import.meta.dirname, '../..'))
    vi.stubEnv('DEEPERSONAL_CLIENT_COMMIT_HASH', officialEnvironment.DEEPERSONAL_CLIENT_COMMIT_HASH)
    const official = buildFixture(officialEnvironment)
    const defaultBuild = buildFixture({})
    const missing = join(defaultBuild, 'missing')
    write(join(missing, 'package.json'), `${JSON.stringify({ version: officialEnvironment.DEEPERSONAL_CLIENT_VERSION })}\n`)

    expect(() => { deepersonal.verifyBuildArtifacts(official) }).not.toThrow()
    expect(() => { deepersonal.verifyBuildArtifacts(defaultBuild) }).toThrow(/DEEPERSONAL_CLIENT_TITLE/)
    expect(() => { deepersonal.verifyBuildArtifacts(missing) }).toThrow(/record.*missing/)
    expect(() => { vendor.verifyBuildArtifacts(missing) }).not.toThrow()

    write(join(official, 'packages/client/example/lib/client.js'), 'module.exports = { changed: true }\n')
    expect(() => { deepersonal.verifyBuildArtifacts(official) }).toThrow(/artifacts differ/)
  })

  it('publishes a dependency before its consumer, and orders ties by name', () => {
    const deepersonal = releaseFamily('deepersonal')
    const members = [
      member('packages/a/consumer', '@deepersonal/consumer', { dependencies: { '@deepersonal/library': 'workspace:^' } }),
      member('packages/a/library', '@deepersonal/library'),
      member('packages/a/zebra', '@deepersonal/zebra'),
    ]

    expect(deepersonal.publishOrder(members).order.map(entry => entry.name)).toEqual([
      '@deepersonal/library',
      '@deepersonal/consumer',
      '@deepersonal/zebra',
    ])
  })

  it('publishes on-demand catalog members before deepersonal without adding installed dependencies', () => {
    const deepersonal = member('apps/cli', '@deepersonal/app')
    const providers = ON_DEMAND_BUNDLES.map(name => member(`packages/subagent/${name}`, name))
    const plan = releaseFamily('deepersonal').publishOrder([deepersonal, ...providers])
    expect(plan.order.map(entry => entry.name)).toEqual([...ON_DEMAND_BUNDLES.toSorted(), deepersonal.name])
    expect(deepersonal.manifest).toEqual({})
    expect(plan.droppedPeerEdges).toEqual([])
  })

  it('rejects an advertised provider missing from the public release family', () => {
    expect(() => releaseFamily('deepersonal').publishOrder([member('apps/cli', '@deepersonal/app')]))
      .toThrow('Official catalog prerequisite')
  })

  it('keeps catalog prerequisites ahead of a deepersonal peer declaration', () => {
    const deepersonal = member('apps/cli', '@deepersonal/app')
    const providers = ON_DEMAND_BUNDLES.map(name => member(`packages/subagent/${name}`, name, {
      peerDependencies: { '@deepersonal/app': 'workspace:*' },
    }))
    const plan = releaseFamily('deepersonal').publishOrder([deepersonal, ...providers])
    expect(plan.order.map(entry => entry.name)).toEqual([...ON_DEMAND_BUNDLES.toSorted(), deepersonal.name])
    expect(plan.droppedPeerEdges).toEqual(ON_DEMAND_BUNDLES.toSorted().map(name => ({ consumer: name, peer: deepersonal.name })))
  })

  it.each(['dependencies', 'optionalDependencies', 'peerDependencies'])(
    'requires exact packed DEEPERSONAL %s while preserving external ranges', (section) => {
      const pkg = member('packages/example/provider', '@deepersonal/provider')
      const family = releaseFamily('deepersonal')
      const manifest = { name: pkg.name, version: pkg.version, [section]: { '@deepersonal/tools': pkg.version, external: '^4.0.0' } }
      expect(() => { family.validatePackedManifest(pkg, manifest) }).not.toThrow()
      for (const range of ['workspace:*', '^0.0.1', '~0.0.1', '0.0.2', '*']) {
        expect(() => { family.validatePackedManifest(pkg, { ...manifest, [section]: { '@deepersonal/tools': range } }) })
          .toThrow(`packed ${section}.@deepersonal/tools must equal`)
      }
    },
  )

  it('checks packed identities and preserves independent vendor versions', () => {
    const pkg = member('vendor/example', '@deepersonal/example')
    const family = releaseFamily('vendor')
    expect(() => { family.validatePackedManifest(pkg, { name: pkg.name, version: pkg.version, dependencies: { '@deepersonal/tools': '^4.0.0' } }) })
      .not.toThrow()
    expect(() => { family.validatePackedManifest(pkg, { name: '@deepersonal/other', version: pkg.version }) }).toThrow('packed identity')
    expect(() => { family.validatePackedManifest(pkg, { name: pkg.name, version: '0.0.2' }) }).toThrow('packed identity')
  })

  it('reports a runtime dependency cycle instead of emitting an arbitrary order', () => {
    const deepersonal = releaseFamily('deepersonal')
    const members = [
      member('packages/a/left', '@deepersonal/left', { dependencies: { '@deepersonal/right': 'workspace:^' } }),
      member('packages/a/right', '@deepersonal/right', { dependencies: { '@deepersonal/left': 'workspace:^' } }),
    ]

    expect(() => { deepersonal.publishOrder(members) }).toThrow(/dependency cycle/)
  })

  it('publishes a peer before its consumer', () => {
    const deepersonal = releaseFamily('deepersonal')
    const members = [
      member('packages/a/consumer', '@deepersonal/consumer', { peerDependencies: { '@deepersonal/zebra': 'workspace:^' } }),
      member('packages/a/zebra', '@deepersonal/zebra'),
    ]

    // Name order alone would place the consumer first; the peer edge moves it.
    expect(deepersonal.publishOrder(members).order.map(entry => entry.name)).toEqual([
      '@deepersonal/zebra',
      '@deepersonal/consumer',
    ])
  })

  it('orders around a peer cycle rather than refusing to publish, and reports the edge it dropped', () => {
    const deepersonal = releaseFamily('deepersonal')
    const members = [
      member('packages/a/left', '@deepersonal/left', { peerDependencies: { '@deepersonal/right': 'workspace:^' } }),
      member('packages/a/right', '@deepersonal/right', { peerDependencies: { '@deepersonal/left': 'workspace:^' } }),
    ]

    // Sibling packages declare each other as peers, and npm treats an unmet peer
    // as a warning, so this pair has to publish rather than fail the release.
    const plan = deepersonal.publishOrder(members)
    expect(plan.order.map(entry => entry.name)).toEqual([
      '@deepersonal/right',
      '@deepersonal/left',
    ])
    // One of the two edges has to give, and which one it is belongs in the log.
    expect(plan.droppedPeerEdges).toEqual([
      { consumer: '@deepersonal/right', peer: '@deepersonal/left' },
    ])
  })

  it('honours an install edge even when a peer cycle surrounds it', () => {
    const deepersonal = releaseFamily('deepersonal')
    const members = [
      member('packages/a/base', '@deepersonal/base', { peerDependencies: { '@deepersonal/consumer': 'workspace:^' } }),
      member('packages/a/consumer', '@deepersonal/consumer', {
        dependencies: { '@deepersonal/base': 'workspace:^' },
        peerDependencies: { '@deepersonal/base': 'workspace:^' },
      }),
    ]

    // The install edge is absolute: base publishes first, and the peer edge that
    // would reverse it is the one dropped.
    const plan = deepersonal.publishOrder(members)
    expect(plan.order.map(entry => entry.name)).toEqual([
      '@deepersonal/base',
      '@deepersonal/consumer',
    ])
    expect(plan.droppedPeerEdges).toEqual([
      { consumer: '@deepersonal/base', peer: '@deepersonal/consumer' },
    ])
  })

  it('refuses an order that would publish a consumer before a dependency it installs', () => {
    const deepersonal = releaseFamily('deepersonal')
    const members = [
      member('packages/a/alpha', '@deepersonal/alpha', { peerDependencies: { '@deepersonal/bravo': 'workspace:^' } }),
      member('packages/a/bravo', '@deepersonal/bravo', { peerDependencies: { '@deepersonal/charlie': 'workspace:^' } }),
      member('packages/a/charlie', '@deepersonal/charlie', { dependencies: { '@deepersonal/alpha': 'workspace:^' } }),
    ]

    // A cycle of two peer edges closed by one install edge: dropping a peer edge
    // would order this, and the traversal drops the install edge instead. That
    // order would publish charlie before the alpha it installs, so it is refused
    // here rather than published.
    expect(() => { deepersonal.publishOrder(members) }).toThrow(/no publish order honours @deepersonal\/charlie -> @deepersonal\/alpha/)
  })

  it('ignores devDependencies when ordering', () => {
    const deepersonal = releaseFamily('deepersonal')
    const members = [
      member('packages/a/alpha', '@deepersonal/alpha', { devDependencies: { '@deepersonal/zebra': 'workspace:^' } }),
      member('packages/a/zebra', '@deepersonal/zebra'),
    ]

    // A dev dependency is absent from the published package, so it must not move
    // the consumer behind it.
    expect(deepersonal.publishOrder(members).order.map(entry => entry.name)).toEqual([
      '@deepersonal/alpha',
      '@deepersonal/zebra',
    ])
  })

  it('accepts the harness payload and keeps upstream payloads for vendored packages', () => {
    const deepersonal = releaseFamily('deepersonal')
    const vendor = releaseFamily('vendor')
    const harness = member('packages/a/library', '@deepersonal/library')
    const vendored = member('vendor/cordis', '@deepersonal/cordis')

    expect(() => { deepersonal.validatePayload(harness, ['package/lib/index.js', 'package/lib/index.js.map', 'package/src/index.ts']) }).not.toThrow()
    expect(() => { vendor.validatePayload(vendored, ['package/lib/index.js', 'package/src/index.ts']) }).not.toThrow()
    expect(() => { vendor.validatePayload(vendored, []) }).toThrow(/empty tarball/)
  })

  it('requires the installed package payload the staging hook supplies', () => {
    const deepersonal = releaseFamily('deepersonal')
    const installed = member('apps/cli', '@deepersonal/app')

    expect(() => { deepersonal.validatePayload(installed, ['package/lib/index.js', 'package/src/bin.ts']) })
      .toThrow(/@deepersonal\/app packed no documentation/)
    expect(() => { deepersonal.validatePayload(installed, ['package/lib/index.js', 'package/docs/guide.md', 'package/src/bin.ts']) })
      .toThrow(/@deepersonal\/app packed no upgrade guide index/)
    const docs = ['package/docs/guide.md', 'package/docs/upgrade-guide/README.md']
    expect(() => { deepersonal.validatePayload(installed, ['package/lib/index.js', ...docs]) })
      .toThrow(/@deepersonal\/app packed no source/)
    expect(() => { deepersonal.validatePayload(installed, ['package/lib/index.js', ...docs, 'package/src/bin.ts']) })
      .not.toThrow()
  })

  it('drives the installed entry only for the family that publishes one', () => {
    expect(releaseFamily('deepersonal').installedEntry).toEqual({ packageName: '@deepersonal/app', binPath: 'lib/bin.js' })
    expect(releaseFamily('vendor').installedEntry).toBeUndefined()
  })

  it('rejects an unknown family identifier', () => {
    expect(() => { releaseFamily('native') }).toThrow(/unknown release family/)
  })
})

describe('vendored version baseline', () => {
  it('drops an upstream prerelease segment and increments the patch', () => {
    expect(nextVendorVersion('4.0.0-rc.7', undefined)).toBe('4.0.1')
    expect(nextVendorVersion('1.0.0-rc.5', undefined)).toBe('1.0.1')
    expect(nextVendorVersion('1.8.1', undefined)).toBe('1.8.2')
  })

  it('increments from the last published version when a re-sync restored a lower one', () => {
    // Upstream moved rc.7 -> rc.8 after this repository published 4.0.1;
    // incrementing the manifest alone would name 4.0.1 a second time.
    expect(nextVendorVersion('4.0.0-rc.8', '4.0.1')).toBe('4.0.2')
    expect(nextVendorVersion('4.1.0', '4.0.1')).toBe('4.1.1')
  })

  it('appends a rehearsal prerelease without consuming its release numbers', () => {
    // A rehearsal burns 4.0.1-rc.1 and leaves 4.0.1 free, so the stable release
    // that follows takes those same numbers instead of skipping to 4.0.2.
    expect(nextVendorVersion('4.0.0-rc.7', undefined, 'rc.1')).toBe('4.0.1-rc.1')
    expect(nextVendorVersion('4.0.0-rc.7', '4.0.1-rc.1', 'rc.2')).toBe('4.0.1-rc.2')
    expect(nextVendorVersion('4.0.0-rc.7', '4.0.1-rc.1')).toBe('4.0.1')
    expect(nextVendorVersion('4.0.0-rc.7', '4.0.1')).toBe('4.0.2')
  })
})

describe('version precedence', () => {
  it('orders alpha, canary, and release-candidate versions by semver precedence', () => {
    expect(compareVersions('4.0.1-alpha.1', '4.0.1-canary.1')).toBeLessThan(0)
    expect(compareVersions('4.0.1-canary.1', '4.0.1-rc.1')).toBeLessThan(0)
    expect(compareVersions('4.0.1-rc.1', '4.0.1')).toBeLessThan(0)
  })

  it('ranks a release above the prerelease it follows', () => {
    // git --sort=v:refname disagrees, placing 4.0.1-rc.1 above 4.0.1, which is
    // why the newest published version is chosen here rather than by git.
    expect(compareVersions('4.0.1', '4.0.1-rc.1')).toBeGreaterThan(0)
    expect(compareVersions('4.0.1-rc.1', '4.0.1')).toBeLessThan(0)
  })

  it('compares numeric prerelease fields numerically', () => {
    expect(compareVersions('4.0.1-rc.10', '4.0.1-rc.1')).toBeGreaterThan(0)
    expect(compareVersions('4.0.1-rc.2', '4.0.1-rc.10')).toBeLessThan(0)
  })

  it('ranks a numeric field below an alphanumeric one, and a shorter list below a longer', () => {
    expect(compareVersions('4.0.1-1', '4.0.1-alpha')).toBeLessThan(0)
    expect(compareVersions('4.0.1-rc', '4.0.1-rc.1')).toBeLessThan(0)
    expect(compareVersions('4.0.2', '4.0.1')).toBeGreaterThan(0)
    expect(compareVersions('4.0.1-rc.1', '4.0.1-rc.1')).toBe(0)
  })
})

describe('payload change judgement', () => {
  const sourceShipping = member('vendor/cosmokit', '@deepersonal/cosmokit', {
    files: ['lib/index.js', 'lib/types/**/*.d.ts', 'src'],
  })
  const buildOutputOnly = member('vendor/cordis', '@deepersonal/cordis', {
    files: ['lib/index.js', 'lib/types/**/*.d.ts', 'bin.js'],
  })

  it('counts the manifest and the files npm always publishes', () => {
    expect(reachesPayload(sourceShipping, 'vendor/cosmokit/package.json')).toBe(true)
    expect(reachesPayload(sourceShipping, 'vendor/cosmokit/README.md')).toBe(true)
    expect(reachesPayload(sourceShipping, 'vendor/cosmokit/src/index.ts')).toBe(true)
  })

  it('counts build inputs for a package whose payload is build output', () => {
    // cordis publishes lib/ only, and lib/ is not tracked: without this, a real
    // source change reads as "nothing changed" and the next publish fails on a
    // version whose bytes moved.
    expect(reachesPayload(buildOutputOnly, 'vendor/cordis/src/context.ts')).toBe(true)
    expect(reachesPayload(buildOutputOnly, 'vendor/cordis/tsconfig.json')).toBe(true)
  })

  it('ignores paths no tarball carries', () => {
    expect(reachesPayload(sourceShipping, 'vendor/cosmokit/tests/unit.spec.ts')).toBe(false)
    expect(reachesPayload(sourceShipping, 'vendor/cosmokit/CHANGELOG.md')).toBe(false)
    // The README pattern is deliberately loose: over-reporting a change costs one
    // unnecessary patch bump, while under-reporting fails the next publish on a
    // version whose bytes moved.
    expect(reachesPayload(sourceShipping, 'vendor/cosmokit/README.i18n.yaml')).toBe(true)
    expect(reachesPayload(member('packages/a/library', '@deepersonal/library', { files: ['lib/index.js'] }),
      'packages/a/library/tests/library.spec.ts')).toBe(false)
  })
})
