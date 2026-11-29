/**
 * Import-free type declarations of the `workingDirectory` Session projection, for Client programs that read it.
 * @module @deepersonal/working-directory/types
 */

import type {} from '@deepersonal/session-projection/types'

declare module '@deepersonal/session-projection/types' {
  interface SessionProjectionMap {
    /** Recorded directory of the Session for observations, or null when none is recorded. */
    workingDirectory: string | null
  }
}
