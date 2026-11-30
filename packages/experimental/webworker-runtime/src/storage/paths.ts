/**
 * Virtual root of the worker host's in-memory filesystem. Kept
 * in one module so the process shim, the path/os shims, and the VFS image
 * collector cannot drift apart.
 */

/** Virtual filesystem root; `process.cwd()` and every absolute path start here. */
export const DEEPERSONAL_ROOT = '/deepersonal'

/** `$DEEPERSONAL_HOME`: durable-state directory inside the image. */
export const DEEPERSONAL_HOME = `${DEEPERSONAL_ROOT}/home`

/** Flat, symlink-free package tree resolved by the worker module loader. */
export const DEEPERSONAL_NODE_MODULES = `${DEEPERSONAL_ROOT}/node_modules`

/** Image configuration directory: the VFS manifest and the shipped agent presets. */
export const DEEPERSONAL_CONFIG = `${DEEPERSONAL_ROOT}/config`

/** Default (empty) workspace directory. */
export const DEEPERSONAL_WORKSPACE = `${DEEPERSONAL_ROOT}/workspace`

/** Temporary directory reported by `os.tmpdir()`. */
export const DEEPERSONAL_TMP = `${DEEPERSONAL_ROOT}/tmp`
