/**
 * Resolve the public SDK launch configuration to one deepersonal subprocess.
 * @module @deepersonal/sdk-client/launch
 */

import { existsSync, readFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import type { HarnessClientOptions } from './types.ts'

/** Default bound for a profile to answer the SDK initialize handshake. */
export const DEFAULT_INITIALIZE_TIMEOUT_MS = 10_000

/** Internal generic process launch used by the transport and fake-runtime tests. */
export interface RuntimeProcessOptions {
  command: string
  args: string[]
  cwd?: string
  /** Materialize the complete child environment when the client starts its subprocess. */
  environment: () => NodeJS.ProcessEnv
  description: string
  initializeTimeoutMs: number
  requestTimeoutMs?: number
  shutdownTimeoutMs?: number
  disposeEofGraceMs?: number
  disposeGraceMs?: number
}

/** Node argv plus internal profile patches required by one resolved deepersonal entry. */
export interface DeepersonalNodeLaunch {
  /** Arguments before the profile selector. */
  nodeArgs: string[]
  /** Internal patches applied below caller-supplied patches. */
  patches: string[]
  /** Environment values required by the resolved entry mode. */
  environment: NodeJS.ProcessEnv
}

interface PackageManifest {
  version?: unknown
  bin?: unknown
}

/** Read a package manifest from one resolved package.json URL. */
function manifest(url: string): PackageManifest {
  return JSON.parse(readFileSync(fileURLToPath(url), 'utf8')) as PackageManifest
}

/**
 * Resolve and version-check a deepersonal executable from package manifests.
 * @param deepersonalManifestUrl - resolved URL of the deepersonal package manifest.
 * @param clientManifestUrl - resolved URL of the SDK client manifest.
 * @returns the absolute deepersonal executable path.
 */
export function resolveDeepersonalBinFromManifests(deepersonalManifestUrl: string, clientManifestUrl: string): string {
  const deepersonalManifest = manifest(deepersonalManifestUrl)
  const clientManifest = manifest(clientManifestUrl)
  if (typeof deepersonalManifest.version !== 'string' || deepersonalManifest.version !== clientManifest.version) {
    throw new Error(`deepersonal SDK client ${String(clientManifest.version)} requires the same deepersonal version, got ${String(deepersonalManifest.version)}`)
  }
  const bin = typeof deepersonalManifest.bin === 'object' && deepersonalManifest.bin !== null
    ? (deepersonalManifest.bin as Record<string, unknown>).deepersonal
    : deepersonalManifest.bin
  if (typeof bin !== 'string' || bin === '') throw new Error('@deepersonal/app declares no deepersonal executable')
  return resolve(dirname(fileURLToPath(deepersonalManifestUrl)), bin)
}

/**
 * Resolve and version-check the built deepersonal executable installed with this SDK.
 * @returns the absolute built executable path, whether or not it exists in a source checkout.
 */
export function installedDeepersonalBin(): string {
  return resolveDeepersonalBinFromManifests(
    import.meta.resolve('@deepersonal/app/package.json'),
    new URL('../package.json', import.meta.url).href,
  )
}

/**
 * Resolve the Node launch for one same-version deepersonal package.
 * @param deepersonalManifestUrl - resolved URL of the deepersonal package manifest.
 * @param clientManifestUrl - resolved URL of the SDK client manifest.
 * @param sourceLoaderUrl - optional absolute tsx loader URL for deterministic tests.
 * @returns built output, or the source entry plus its compatibility patch and tsx environment.
 */
export function resolveDeepersonalNodeLaunchFromManifests(
  deepersonalManifestUrl: string,
  clientManifestUrl: string,
  sourceLoaderUrl?: string,
): DeepersonalNodeLaunch {
  const bin = resolveDeepersonalBinFromManifests(deepersonalManifestUrl, clientManifestUrl)
  if (existsSync(bin)) return { nodeArgs: [bin], patches: [], environment: {} }

  const packageDir = dirname(fileURLToPath(deepersonalManifestUrl))
  const sourceBin = resolve(packageDir, 'src/bin.ts')
  const sourcePatch = resolve(packageDir, 'src/sdk-source.deepersonal.patch.yml')
  const sourceTsconfig = resolve(packageDir, 'tsconfig.json')
  if (!existsSync(sourceBin) || !existsSync(sourcePatch) || !existsSync(sourceTsconfig)) {
    throw new Error(
      `@deepersonal/app is missing its built executable ${bin} and complete source launch files ${sourceBin}, ${sourcePatch}, ${sourceTsconfig}`,
    )
  }
  const loader = sourceLoaderUrl ?? import.meta.resolve('tsx/esm')
  return {
    nodeArgs: ['--import', loader, sourceBin],
    patches: [sourcePatch],
    environment: { TSX_TSCONFIG_PATH: sourceTsconfig },
  }
}

/**
 * Resolve the installed deepersonal package to a built or source Node launch.
 * @returns the launch descriptor for the current checkout or installed package.
 */
function installedDeepersonalNodeLaunch(): DeepersonalNodeLaunch {
  return resolveDeepersonalNodeLaunchFromManifests(
    import.meta.resolve('@deepersonal/app/package.json'),
    new URL('../package.json', import.meta.url).href,
  )
}

/**
 * Resolve caller-relative filesystem inputs and construct canonical deepersonal argv.
 * @param options - public SDK launch options.
 * @param callerCwd - parent-process directory used for lexical resolution.
 * @returns one generic subprocess spec for the JSON-RPC transport.
 */
export function resolveDeepersonalLaunch(
  options: HarnessClientOptions = {},
  callerCwd: string = process.cwd(),
): RuntimeProcessOptions {
  const profile = options.profile ?? 'sdk'
  const deepersonalLaunch = options.deepersonalBin === undefined
    ? installedDeepersonalNodeLaunch()
    : { nodeArgs: [resolve(callerCwd, options.deepersonalBin)], patches: [], environment: {} }
  const patches = [
    ...deepersonalLaunch.patches,
    ...(options.patches ?? []).map(path => resolve(callerCwd, path)),
  ]
  const deepersonalHome = options.deepersonalHome === undefined ? undefined : resolve(callerCwd, options.deepersonalHome)
  return {
    command: process.execPath,
    args: [...deepersonalLaunch.nodeArgs, '--profile', profile, ...patches.flatMap(path => ['--patch', path])],
    ...options.processCwd === undefined ? {} : { cwd: resolve(callerCwd, options.processCwd) },
    environment: () => ({
      ...(options.env ?? process.env),
      ...deepersonalLaunch.environment,
      ...deepersonalHome === undefined ? {} : { DEEPERSONAL_HOME: deepersonalHome },
    }),
    description: `deepersonal profile ${JSON.stringify(profile)}`,
    initializeTimeoutMs: options.initializeTimeoutMs ?? DEFAULT_INITIALIZE_TIMEOUT_MS,
    ...options.requestTimeoutMs === undefined ? {} : { requestTimeoutMs: options.requestTimeoutMs },
    ...options.shutdownTimeoutMs === undefined ? {} : { shutdownTimeoutMs: options.shutdownTimeoutMs },
    ...options.disposeEofGraceMs === undefined ? {} : { disposeEofGraceMs: options.disposeEofGraceMs },
    ...options.disposeGraceMs === undefined ? {} : { disposeGraceMs: options.disposeGraceMs },
  }
}
