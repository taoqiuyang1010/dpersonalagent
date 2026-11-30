/** The bundle package names the deepersonal installation selects, offers, installs on demand, or retires. */

/** Installation-owned defaults used when a shipped profile is first opened. */
export interface ProfileTemplate {
  /** Ordered bundle layer list. */
  bundles: readonly string[]
}

/** The shipped profile templates auto-initialized on first use, by name. */
export const PROFILE_TEMPLATES: Record<string, ProfileTemplate> = {
  acp: {
    bundles: ['@deepersonal/base', '@deepersonal/acp-app'],
  },
  web: {
    bundles: ['@deepersonal/base', '@deepersonal/web-app'],
  },
  headless: {
    bundles: ['@deepersonal/base', '@deepersonal/headless'],
  },
  sdk: {
    bundles: ['@deepersonal/base', '@deepersonal/sdk-app'],
  },
  'sdk-minimal': {
    bundles: ['@deepersonal/sdk-minimal'],
  },
}

/**
 * Installation-owned bundle tuples that an earlier release wrote into a shipped profile; app-boot replaces an exact
 * match with the {@link PROFILE_TEMPLATES} entry of the same name and leaves every other list untouched.
 */
export const INSTALLATION_OWNED_PROFILE_TUPLES: Readonly<Record<string, readonly string[]>> = {
  headless: ['@deepersonal/base', '@deepersonal/web-app', '@deepersonal/headless'],
}

/** Bundles an earlier release shipped and the installation no longer carries; app-boot removes them from profiles. */
export const RETIRED_BUNDLES: ReadonlySet<string> = new Set([
  // The Web composition mounts Schedule itself
  // ([upgrade guide](../../../../docs/upgrade-guide/v0.2.0-rc.2/schedule-bundle-retired/guide.md)).
  '@deepersonal/experimental-schedule-bundle',
  '@deepersonal/experimental-agent-team-profile',
  // The Web composition mounts personalized recommendations itself
  // ([upgrade guide](../../../../docs/upgrade-guide/v0.2.2-rc.5/personalized-recommendations-bundle-retired/guide.md)).
  '@deepersonal/personalized-recommendations',
])

/** The bundle list a `deepersonal plugin` init uses for a name with no shipped template. */
export const DEFAULT_PROFILE_BUNDLES: readonly string[] = ['@deepersonal/base']

/**
 * The bundles the deepersonal installation ships for a person to switch on: each a
 * runtime dependency of the installation that declares `deepersonal.bundle.patch`,
 * an `icon`, and `./locale/*.json` display metadata, selected by no shipped
 * template, and offered switched off by the plugin manager when listed
 * ([rationale](../../../../.deepersonal-agents/notes/implemented/process/2026-09-15-shipped-optional-bundles.md),
 * [admission](../../../../.deepersonal-agents/notes/implemented/architecture/2026-09-21-experimental-capabilities-as-optional-bundles.md)).
 */
export const OPTIONAL_BUNDLES: readonly string[] = [
  '@deepersonal/cua-bundle',
  '@deepersonal/cua-mcp',
  '@deepersonal/timeline',
  '@deepersonal/experimental-session-search',
  '@deepersonal/experimental-ralph-bundle',
  '@deepersonal/experimental-terminal-bundle',
  '@deepersonal/experimental-badge-skill-bundle',
  '@deepersonal/experimental-session-titles-bundle',
  '@deepersonal/experimental-voice-input-bundle',
  '@deepersonal/experimental-cot-translation-bundle',
  '@deepersonal/experimental-auto-review',
  '@deepersonal/experimental-inspector-profile',
  '@deepersonal/experimental-liveshare',
  '@deepersonal/experimental-plugin-market-bundle',
  '@deepersonal/experimental-tool-worktree',
  '@deepersonal/experimental-forge-bundle',
  '@deepersonal/deepseek-chat-import',
]

/** Public DEEPERSONAL release members available through the ordinary on-demand bundle installer. */
export const ON_DEMAND_BUNDLES: readonly string[] = [
  '@deepersonal/subagent-claude-code',
  '@deepersonal/subagent-codex',
]
