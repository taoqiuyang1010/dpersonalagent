import { createRequire } from 'node:module'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { APP_IDENTITY, attributionHeaders, userAgent } from '@deepersonal/llm'
import type { AppIdentity } from '@deepersonal/llm'

// The default identity must not depend on the developer's exported suffix.
beforeEach(() => { vi.stubEnv('DEEPERSONAL_USER_AGENT_SUFFIX', undefined) })
afterEach(() => { vi.unstubAllEnvs() })

const manifest = createRequire(import.meta.url)('../package.json') as { version: string }

/** A white-label identity exercising every override hook. */
const forkIdentity: AppIdentity = {
  product: 'fork-agent',
  version: '9.9.9',
  url: 'https://example.com/fork-agent',
}

describe('APP_IDENTITY', () => {
  it('sources the version from the package manifest, never a hand-copied constant', () => {
    expect(APP_IDENTITY.version).toBe(manifest.version)
  })

  it('carries only static public product facts', () => {
    expect(APP_IDENTITY).toEqual({
      product: 'deepersonal',
      version: manifest.version,
      url: 'https://github.com/deepersonal/deepersonal',
    })
  })
})

describe('userAgent', () => {
  it('renders product/version with the +url comment', () => {
    expect(userAgent()).toBe(
      `deepersonal/${manifest.version} (+https://github.com/deepersonal/deepersonal)`,
    )
  })

  it('renders a custom identity', () => {
    expect(userAgent(forkIdentity)).toBe('fork-agent/9.9.9 (+https://example.com/fork-agent)')
  })

  it('appends the identity suffix after the comment', () => {
    expect(userAgent({ ...forkIdentity, suffix: 'deepersonal-profile/web' })).toBe('fork-agent/9.9.9 (+https://example.com/fork-agent) deepersonal-profile/web')
  })
})

describe('DEEPERSONAL_USER_AGENT_SUFFIX', () => {
  it('appends the launch suffix to the default User-Agent when read', () => {
    vi.stubEnv('DEEPERSONAL_USER_AGENT_SUFFIX', 'deepersonal-profile/my%20web')
    expect(APP_IDENTITY.suffix).toBe('deepersonal-profile/my%20web')
    expect(userAgent()).toBe(`deepersonal/${manifest.version} (+https://github.com/deepersonal/deepersonal) deepersonal-profile/my%20web`)
  })

  it.each(['', undefined])('omits the suffix when it is %j', (value) => {
    vi.stubEnv('DEEPERSONAL_USER_AGENT_SUFFIX', value)
    expect(APP_IDENTITY.suffix).toBeUndefined()
    expect(userAgent()).toBe(`deepersonal/${manifest.version} (+https://github.com/deepersonal/deepersonal)`)
  })

  it.each(['deepersonal-profile/my web', 'deepersonal-profile/web\r\nx-injected: 1', 'deepersonal-profile/(web)', 'deepersonal-profile/a/b'])('rejects %j', (value) => {
    vi.stubEnv('DEEPERSONAL_USER_AGENT_SUFFIX', value)
    expect(() => userAgent()).toThrow('DEEPERSONAL_USER_AGENT_SUFFIX must be an RFC 9110 product token')
  })
})

describe('attributionHeaders', () => {
  it('defaults to the provider-neutral baseline: User-Agent and nothing else', () => {
    expect(attributionHeaders()).toEqual({ 'user-agent': userAgent() })
  })

  it('maps a custom identity onto the User-Agent header only', () => {
    expect(attributionHeaders(forkIdentity)).toEqual({
      'user-agent': 'fork-agent/9.9.9 (+https://example.com/fork-agent)',
    })
  })
})
