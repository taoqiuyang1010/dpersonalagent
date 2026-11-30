import { mkdir, mkdtemp, rm, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { expect, it } from 'vitest'
import type {} from '@deepersonal/skill'
import type { SessionId } from '@deepersonal/session'
import type {} from '@deepersonal/agent-preset-registry'
import { launchWebScaffold, type WebScaffold } from './scaffold.ts'
import { brandString } from '@deepersonal/brand'

async function writeSkill(root: string, name: string): Promise<void> {
  const bundle = join(root, name)
  await mkdir(bundle, { recursive: true })
  await writeFile(join(bundle, 'SKILL.md'), `---
name: ${name}
description: Must not enter the Web replay scaffold
---

Ambient host state.
`)
}

it('isolates replay skill discovery from every ambient host root', async () => {
  const ambient = await mkdtemp(join(tmpdir(), 'deepersonal-web-ambient-skills-'))
  const deepersonalHome = join(ambient, 'deepersonal-home')
  const agentsHome = join(ambient, 'agents-home')
  const bundled = join(ambient, 'bundled')
  await Promise.all([
    writeSkill(join(deepersonalHome, 'skills'), 'ambient-deepersonal'),
    writeSkill(join(agentsHome, 'skills'), 'ambient-agents'),
    writeSkill(bundled, 'ambient-bundled'),
  ])

  const originalDeepersonalHome = process.env.DEEPERSONAL_HOME
  const originalAgentsHome = process.env.DEEPERSONAL_AGENTS_HOME
  const originalBundled = process.env.DEEPERSONAL_BUNDLED_SKILL_DIR
  process.env.DEEPERSONAL_HOME = deepersonalHome
  process.env.DEEPERSONAL_AGENTS_HOME = agentsHome
  process.env.DEEPERSONAL_BUNDLED_SKILL_DIR = bundled
  let scaffold: WebScaffold | undefined
  try {
    scaffold = await launchWebScaffold()
    const ctx = scaffold.ctx
    // Local skill discovery belongs to the agent's preset LAYER of the host
    // registry, so the roots under test are only reachable through a composed
    // agent's view — the same scope the `skills/list` Remote resolves for a
    // browser request about a session.
    const handle = await ctx.agents.create({
      sessionId: brandString<SessionId>('hermetic-skills'),
      setup: agentCtx => ctx.agentPresets.mount(agentCtx).then(() => undefined),
    })
    try {
      const skills = ctx.get('skills')
      if (skills === undefined) throw new Error('the composition mounts no skill registry')
      const names = (await skills.list({ cwd: scaffold.workspaceCwd, scope: handle.agent })).map(skill => skill.name)
      expect(names).not.toContain('ambient-deepersonal')
      expect(names).not.toContain('ambient-agents')
      expect(names).not.toContain('ambient-bundled')
    } finally {
      await handle.dispose()
    }
  } finally {
    try {
      await scaffold?.close()
    } finally {
      if (originalDeepersonalHome === undefined) delete process.env.DEEPERSONAL_HOME
      else process.env.DEEPERSONAL_HOME = originalDeepersonalHome
      if (originalAgentsHome === undefined) delete process.env.DEEPERSONAL_AGENTS_HOME
      else process.env.DEEPERSONAL_AGENTS_HOME = originalAgentsHome
      if (originalBundled === undefined) delete process.env.DEEPERSONAL_BUNDLED_SKILL_DIR
      else process.env.DEEPERSONAL_BUNDLED_SKILL_DIR = originalBundled
      await rm(ambient, { recursive: true, force: true })
    }
  }
})
