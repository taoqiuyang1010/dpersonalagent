/** The package names the plugin manager protects, hides, orders, or marks experimental. */

/**
 * Plugin packages the plugin manager refuses to disable or remove, because management itself needs them; a bundle that
 * contains one is read-only as well. Removing a name drops only this `management-required` refusal; the manager's own
 * entry, installation-carried bundles, and unaddressable rows stay protected by their own rules.
 */
export const PROTECTED_PLUGINS: ReadonlySet<string> = new Set([
  '@deepersonal/plugin-manager', '@deepersonal/cordis-plugin-loader',
  '@deepersonal/cordis-plugin-include', '@deepersonal/api-gateway',
  '@deepersonal/host-webserver', '@deepersonal/client-modules',
  '@deepersonal/client-ui-plugin-manager',
  '@deepersonal/host-plugin-inventory', '@deepersonal/typert-registry',
  '@deepersonal/api-remotes', '@deepersonal/api-remote-access',
  '@deepersonal/cordis-plugin-timer', '@deepersonal/client-connection',
  '@deepersonal/host-frontend-static', '@deepersonal/tools',
  '@deepersonal/hmr',
])

/**
 * Built-in profile bundles, the standalone worktree tool, and the Computer Use MCP profile
 * bundle, which have no plugin manager page.
 * Their Host availability and activation stay intact.
 */
export const HIDDEN_BUNDLES: ReadonlySet<string> = new Set([
  '@deepersonal/base',
  '@deepersonal/web-app',
  '@deepersonal/headless',
  '@deepersonal/sdk-app',
  '@deepersonal/acp-app',
  '@deepersonal/sdk-minimal',
  '@deepersonal/experimental-tool-worktree',
  '@deepersonal/cua-mcp',
])

/**
 * The optional bundles the plugin manager's main and More lists rank first, in this order. {@link MORE_BUNDLES}, not
 * this list, decides whether a bundle appears on the main list.
 */
export const EXTENSION_BUNDLES: readonly string[] = [
  '@deepersonal/experimental-voice-input-bundle',
  '@deepersonal/experimental-plugin-market-bundle',
  '@deepersonal/experimental-auto-review',
]

/**
 * The optional bundles the plugin manager's main list leaves out until the profile enables them; its More list,
 * which includes every eligible bundle, ranks them last in this order.
 */
export const MORE_BUNDLES: readonly string[] = [
  '@deepersonal/experimental-inspector-profile',
  '@deepersonal/cua-bundle',
  '@deepersonal/timeline',
  '@deepersonal/experimental-terminal-bundle',
  '@deepersonal/experimental-cot-translation-bundle',
  '@deepersonal/experimental-session-search',
  '@deepersonal/experimental-session-titles-bundle',
  '@deepersonal/experimental-badge-skill-bundle',
  '@deepersonal/experimental-ralph-bundle',
  '@deepersonal/deepseek-chat-import',
  '@deepersonal/subagent-codex',
  '@deepersonal/subagent-claude-code',
]

/** Official bundles the plugin manager marks with the Experimental badge. */
export const EXPERIMENTAL_BUNDLES: ReadonlySet<string> = new Set([
  '@deepersonal/cua-bundle',
  '@deepersonal/cua-mcp',
  '@deepersonal/timeline',
  '@deepersonal/experimental-terminal-bundle',
  '@deepersonal/experimental-voice-input-bundle',
  '@deepersonal/experimental-auto-review',
  '@deepersonal/experimental-inspector-profile',
  '@deepersonal/experimental-forge-bundle',
  '@deepersonal/experimental-tool-worktree',
  '@deepersonal/experimental-cot-translation-bundle',
  '@deepersonal/experimental-session-search',
  '@deepersonal/experimental-session-titles-bundle',
  '@deepersonal/experimental-badge-skill-bundle',
  '@deepersonal/experimental-ralph-bundle',
  '@deepersonal/experimental-plugin-market-bundle',
  '@deepersonal/experimental-liveshare',
  '@deepersonal/deepseek-chat-import',
])
