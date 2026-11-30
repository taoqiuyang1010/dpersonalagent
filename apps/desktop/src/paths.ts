/** Filesystem ownership for the Electron-managed desktop installation. */

import { join } from 'node:path'
import { resolveDeepersonalHome } from '@deepersonal/home-paths'

/** Stable desktop installation paths under the shared Harness home. */
export interface DesktopPaths {
  readonly profile: string
  readonly lock: string
}

/**
 * Resolve every Electron-owned path without changing the shared data roots.
 * @param deepersonalHome - Harness home shared with npm-installed deepersonal.
 * @returns immutable desktop path set.
 */
export function resolveDesktopPaths(deepersonalHome: string = resolveDeepersonalHome()): DesktopPaths {
  return {
    profile: join(deepersonalHome, 'profiles', 'desktop'),
    lock: join(deepersonalHome, 'profiles', 'desktop', 'lock'),
  }
}
