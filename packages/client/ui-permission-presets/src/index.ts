/**
 * Permission surfaces plugin, node half. The empty apply exists so the plugin
 * appears in the host deepersonal.yml / Loader; the browser half ships the
 * new-session Settings row and current-session command picker through
 * exports["./client"], discovered from the package.json deepersonal.client declaration.
 */

/** Host plugin body — no host-side behavior for this surface plugin. */
export function apply(): void {}
