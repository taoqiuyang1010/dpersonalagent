/**
 * Registry tests for `@deepersonal/shell-env`: built-in facts, contributor
 * ownership and validation, collection ordering, effect-scoped disposal, and
 * the explicit disposer contract.
 */

import { homedir } from 'node:os'
import { join, resolve } from 'node:path'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { Context } from '@deepersonal/cordis'
import type { ToolCallId } from '@deepersonal/llm'
import type { Agent } from '@deepersonal/agent'
import { SESSION_FORMAT_VERSION } from '@deepersonal/session'
import type { ToolExecution } from '@deepersonal/tools'
import { ShellEnvRegistry } from '@deepersonal/shell-env'
import * as BashEnvPlugin from '@deepersonal/shell-env'
import { brandString } from '@deepersonal/brand'

const testToolSignal = new AbortController().signal

afterEach(() => { vi.unstubAllEnvs(); vi.restoreAllMocks() })

function execution(sessionId?: string): ToolExecution {
  return {
    signal: testToolSignal,
    token: Symbol('bash-env-test') as ToolExecution['token'],
    callId: brandString<ToolCallId>('bash-env-call'),
    rootCallId: brandString<ToolCallId>('bash-env-call'),
    name: 'bash',
    arguments: { command: 'true' },
    ...(sessionId === undefined
      ? {}
      : {
        agent: {
          session: {
            header: { version: SESSION_FORMAT_VERSION, id: sessionId, createdAt: 0, isSeeded: false },
          },
        } as unknown as Agent,
      }),
  }
}

describe('ShellEnvRegistry', () => {
  it('collects unconditional shell facts and the current agent session id', () => {
    const ctx = new Context()
    const registry = new ShellEnvRegistry(ctx, { deepersonalHome: './test-deepersonal-home' })

    expect(registry.collect(execution())).toEqual({
      DEEPERSONAL_HOME: resolve('./test-deepersonal-home'),
      DEEPERSONAL_NODE_EXECUTABLE: process.execPath,
      DEEPERSONAL_SHELL: '1',
    })
    expect(registry.collect(execution('session-a'))).toEqual({
      DEEPERSONAL_HOME: resolve('./test-deepersonal-home'),
      DEEPERSONAL_NODE_EXECUTABLE: process.execPath,
      DEEPERSONAL_SESSION_ID: 'session-a',
      DEEPERSONAL_SHELL: '1',
    })
  })

  it('omits the Node executable inside a single-executable application', () => {
    vi.spyOn(process, 'getBuiltinModule').mockReturnValue({ isSea: () => true })
    expect(new ShellEnvRegistry(new Context()).collect(execution())).not.toHaveProperty('DEEPERSONAL_NODE_EXECUTABLE')
  })

  it('keeps the Node executable where the runtime answers no single-executable module', () => {
    vi.spyOn(process, 'getBuiltinModule').mockReturnValue(undefined)
    expect(new ShellEnvRegistry(new Context()).collect(execution()).DEEPERSONAL_NODE_EXECUTABLE).toBe(process.execPath)
  })

  it('collects the launcher-provided profile name, directory, and installation directory when a profile context exists', () => {
    const ctx = new Context()
    ctx.provide('profileContext', {
      name: 'web', dir: '/profiles/web', patchPath: '/profiles/web/deepersonal.patch.yml', installAnchor: '/deepersonal/package.json',
      cwd: '/work', home: '/home', startedBundles: [], overlayPaths: [], telemetryDisabledEnv: undefined,
    })
    const registry = new ShellEnvRegistry(ctx, { deepersonalHome: './test-deepersonal-home' })
    expect(registry.collect(execution())).toMatchObject({
      DEEPERSONAL_INSTALL_DIR: '/deepersonal', DEEPERSONAL_PROFILE: 'web', DEEPERSONAL_PROFILE_DIR: '/profiles/web',
    })
    for (const key of ['DEEPERSONAL_PROFILE', 'DEEPERSONAL_INSTALL_DIR', 'DEEPERSONAL_NODE_EXECUTABLE']) {
      expect(() => registry.register({
        name: `${key}-claimer`,
        variables: { [key]: { description: 'Reserved key.' } },
        resolve: () => ({}),
      })).toThrow(new RegExp(`reserved key "${key}"`))
    }
  })

  it('resolves DEEPERSONAL_HOME from the ambient override or the user-home default', () => {
    vi.stubEnv('DEEPERSONAL_HOME', './ambient-deepersonal-home')
    const fromEnvironment = new ShellEnvRegistry(new Context())
    expect(fromEnvironment.collect(execution()).DEEPERSONAL_HOME).toBe(resolve('./ambient-deepersonal-home'))

    vi.stubEnv('DEEPERSONAL_HOME', undefined)
    const fromDefault = new ShellEnvRegistry(new Context())
    expect(fromDefault.collect(execution()).DEEPERSONAL_HOME).toBe(join(homedir(), '.deepersonal'))
  })

  it('collects declared contributor variables and omits unavailable values', () => {
    const ctx = new Context()
    const registry = new ShellEnvRegistry(ctx, { deepersonalHome: './test-deepersonal-home' })
    registry.register({
      name: 'optional-session-fact',
      variables: {
        DEEPERSONAL_SESSION_OPTIONAL: { description: 'Optional session-scoped test fact.' },
      },
      resolve: exec => exec.agent === undefined ? {} : { DEEPERSONAL_SESSION_OPTIONAL: exec.agent.session.header.id },
    })
    registry.register({
      name: 'always-available-fact',
      variables: {
        DEEPERSONAL_ALWAYS_AVAILABLE: { description: 'Always-available test fact.' },
      },
      resolve: () => ({ DEEPERSONAL_ALWAYS_AVAILABLE: 'yes' }),
    })

    expect(registry.collect(execution())).not.toHaveProperty('DEEPERSONAL_SESSION_OPTIONAL')
    expect(registry.collect(execution()).DEEPERSONAL_ALWAYS_AVAILABLE).toBe('yes')
    expect(registry.collect(execution('session-b')).DEEPERSONAL_SESSION_OPTIONAL).toBe('session-b')
    expect(registry.list()).toEqual([
      {
        contributor: 'always-available-fact',
        description: 'Always-available test fact.',
        key: 'DEEPERSONAL_ALWAYS_AVAILABLE',
      },
      {
        contributor: 'optional-session-fact',
        description: 'Optional session-scoped test fact.',
        key: 'DEEPERSONAL_SESSION_OPTIONAL',
      },
    ])
  })

  it('rejects duplicate variable ownership at registration time', () => {
    const ctx = new Context()
    const registry = new ShellEnvRegistry(ctx, { deepersonalHome: './test-deepersonal-home' })
    registry.register({
      name: 'first',
      variables: { DEEPERSONAL_SHARED: { description: 'First owner.' } },
      resolve: () => ({ DEEPERSONAL_SHARED: 'first' }),
    })

    expect(() => registry.register({
      name: 'second',
      variables: { DEEPERSONAL_SHARED: { description: 'Second owner.' } },
      resolve: () => ({ DEEPERSONAL_SHARED: 'second' }),
    })).toThrow(/DEEPERSONAL_SHARED.*first.*second|DEEPERSONAL_SHARED.*second.*first/)
  })

  it('rejects duplicate contributor names and malformed declarations', () => {
    const registry = new ShellEnvRegistry(new Context(), { deepersonalHome: './test-deepersonal-home' })
    registry.register({
      name: 'declared',
      variables: { DEEPERSONAL_DECLARED: { description: 'Declared fact.' } },
      resolve: () => ({}),
    })

    expect(() => registry.register({
      name: 'declared',
      variables: { DEEPERSONAL_ANOTHER: { description: 'Another fact.' } },
      resolve: () => ({}),
    })).toThrow(/already registered/)
    expect(() => registry.register({
      name: ' ',
      variables: { DEEPERSONAL_BLANK_NAME: { description: 'Blank owner.' } },
      resolve: () => ({}),
    })).toThrow(/name must be non-empty/)
    expect(() => registry.register({
      name: 'invalid-key',
      variables: { deepersonal_invalid: { description: 'Invalid key.' } } as unknown as Record<'DEEPERSONAL_INVALID', { description: string }>,
      resolve: () => ({}),
    })).toThrow(/invalid key/)
    expect(() => registry.register({
      name: 'reserved-key',
      variables: { DEEPERSONAL_HOME: { description: 'Reserved key.' } },
      resolve: () => ({}),
    })).toThrow(/reserved key/)
    expect(() => registry.register({
      name: 'blank-description',
      variables: { DEEPERSONAL_BLANK_DESCRIPTION: { description: ' ' } },
      resolve: () => ({}),
    })).toThrow(/must describe/)
  })

  it('rejects undeclared variables returned by a contributor', () => {
    const ctx = new Context()
    const registry = new ShellEnvRegistry(ctx, { deepersonalHome: './test-deepersonal-home' })
    registry.register({
      name: 'drifted-provider',
      variables: { DEEPERSONAL_DECLARED: { description: 'Declared fact.' } },
      resolve: () => ({ DEEPERSONAL_UNDECLARED: 'bad' }),
    })

    expect(() => registry.collect(execution())).toThrow(/drifted-provider.*DEEPERSONAL_UNDECLARED/)
    expect(() => registry.collect(execution())).toThrow(expect.objectContaining({ name: 'ShellEnvError', code: 'SHELL_ENV_CONTRIBUTION_INVALID' }))
  })

  it('rejects non-string values returned by a contributor', () => {
    const registry = new ShellEnvRegistry(new Context(), { deepersonalHome: './test-deepersonal-home' })
    registry.register({
      name: 'wrong-value-type',
      variables: { DEEPERSONAL_STRING: { description: 'String fact.' } },
      resolve: () => ({ DEEPERSONAL_STRING: 42 }) as unknown as Record<'DEEPERSONAL_STRING', string>,
    })

    expect(() => registry.collect(execution())).toThrow(/wrong-value-type.*non-string.*DEEPERSONAL_STRING/)
    expect(() => registry.collect(execution())).toThrow(expect.objectContaining({ name: 'ShellEnvError', code: 'SHELL_ENV_CONTRIBUTION_INVALID' }))
  })

  it('removes an effect-scoped contributor when its plugin is disposed', async () => {
    const ctx = new Context()
    const registry = new ShellEnvRegistry(ctx, { deepersonalHome: './test-deepersonal-home' })
    const fiber = await ctx.plugin({
      inject: ['shellEnv'],
      apply(inner: Context) {
        inner.shellEnv.register({
          name: 'temporary',
          variables: { DEEPERSONAL_TEMPORARY: { description: 'Temporary fact.' } },
          resolve: () => ({ DEEPERSONAL_TEMPORARY: 'present' }),
        })
      },
    })

    expect(registry.collect(execution()).DEEPERSONAL_TEMPORARY).toBe('present')
    await fiber.dispose()
    expect(registry.collect(execution())).not.toHaveProperty('DEEPERSONAL_TEMPORARY')
  })

  it('returns an explicit contributor disposer', () => {
    const registry = new ShellEnvRegistry(new Context(), { deepersonalHome: './test-deepersonal-home' })
    const dispose = registry.register({
      name: 'explicit-disposal',
      variables: { DEEPERSONAL_EXPLICIT_DISPOSAL: { description: 'Explicitly disposed fact.' } },
      resolve: () => ({ DEEPERSONAL_EXPLICIT_DISPOSAL: 'present' }),
    })

    expect(registry.collect(execution()).DEEPERSONAL_EXPLICIT_DISPOSAL).toBe('present')
    dispose()
    expect(registry.collect(execution())).not.toHaveProperty('DEEPERSONAL_EXPLICIT_DISPOSAL')
  })

  it('the plugin registers the service with no contributors on load', async () => {
    const ctx = new Context()
    await ctx.plugin(BashEnvPlugin)
    expect(ctx.shellEnv).toBeInstanceOf(ShellEnvRegistry)
    expect(ctx.shellEnv.list()).toEqual([])
  })
})
