/** Mount source modules through a real profile, patch file, and reload coordinator. */
import { mkdir, readFile, writeFile } from 'node:fs/promises'
import { join } from 'node:path'
import type { Context } from '@deepersonal/cordis'
import { parseEntryYaml, stringifyEntryYaml } from '@deepersonal/cordis-plugin-include'
import type { EntryOptions } from '@deepersonal/cordis-plugin-loader'
import Timer from '@deepersonal/cordis-plugin-timer'
import { initProfile, mountRootInclude, readProfilePatches, type ProfileContext } from '@deepersonal/app-boot'
import Hmr from '@deepersonal/hmr'
import ConfigEditor from '@deepersonal/config-editor'
import Settings from '../src/index.ts'

/** Attach the profile runtime to an initialized Loader with a source-module importer. */
export async function profileComposition(ctx: Context, home: string, baseFile: string): Promise<string> {
  const dir = join(home, 'profile')
  initProfile(dir, ['test-profile-bundle'])
  const bundle = join(dir, 'node_modules', 'test-profile-bundle')
  await mkdir(bundle, { recursive: true })
  await writeFile(join(home, 'package.json'), '{"name":"test-installation"}\n')
  await writeFile(join(bundle, 'package.json'), JSON.stringify({ name: 'test-profile-bundle', version: '1.0.0', deepersonal: { bundle: { patch: 'deepersonal.patch.yml' } } }))
  const rows = parseEntryYaml(await readFile(baseFile, 'utf8')) as EntryOptions[]
  for (const row of rows) row.id ??= row.name.replace('@deepersonal/', '')
  await writeFile(join(bundle, 'deepersonal.patch.yml'), stringifyEntryYaml([{ insert: rows }]))
  await writeFile(join(dir, 'deepersonal.yml'), '[]\n')
  const profile: ProfileContext = {
    name: 'test', startedBundles: ['test-profile-bundle'], dir, patchPath: join(dir, 'deepersonal.patch.yml'),
    installAnchor: join(home, 'package.json'), cwd: home, home, overlayPaths: [], telemetryDisabledEnv: undefined,
  }
  ctx.provide('profileContext', profile)
  ctx.provide('appReady', { onReady: (listener: () => void) => { listener(); return () => {} } })
  await ctx.plugin(ConfigEditor)
  await ctx.plugin(Settings)
  await mountRootInclude(ctx, join(dir, 'deepersonal.yml'), readProfilePatches('test', profile))
  await ctx.loader.await()
  await ctx.plugin(Timer)
  await ctx.plugin(Hmr, { root: [], ignored: [], debounce: 0 })
  await ctx.hmr.runExclusive(async () => {})
  return profile.patchPath
}
