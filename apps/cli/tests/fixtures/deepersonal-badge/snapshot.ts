import { executeToolFixture } from '@deepersonal/tool-testkit'
import { fileURLToPath } from 'node:url'
import { agentEvents, type Agent } from '@deepersonal/agent'
import { brandString } from '@deepersonal/brand'
import type { ToolCallId } from '@deepersonal/llm'
import { boot, loadOverlayPatches } from '@deepersonal/app-boot'
import type { SessionId } from '@deepersonal/session'
import type {} from '@deepersonal/skill'
import type {} from '@deepersonal/tools'
import { unsupportedModel, unsupportedInbox } from '@deepersonal/agent-loop-testkit'

const overlayPath = process.argv[2]
if (overlayPath === undefined) throw new Error('deepersonal-badge snapshot requires an overlay path')
const rootConfigPath = fileURLToPath(new URL('../../../../../packages/bundle/base/tests/fixtures/root.deepersonal.yml', import.meta.url))
const basePatchPath = fileURLToPath(new URL('../../../../../packages/bundle/base/deepersonal.patch.yml', import.meta.url))
// The fixture owns the optional provider; the base bundle has no dependency on it.
const overlays = loadOverlayPatches('deepersonal-badge-snapshot', overlayPath).map(patch => patch.insert === undefined ? patch : {
  ...patch,
  insert: patch.insert.map(row => row.name === '@deepersonal/skill-badge'
    ? { ...row, name: import.meta.resolve('@deepersonal/skill-badge') }
    : row),
})
const ctx = await boot('deepersonal-badge-snapshot', rootConfigPath, [
  ...loadOverlayPatches('deepersonal-badge-snapshot', basePatchPath),
  ...overlays,
])

try {
  const agentId = brandString<SessionId>('deepersonal-badge-snapshot')
  const session = ctx.sessions.create(agentId, { meta: { cwd: process.cwd() } })
  const agent: Agent = {
    ctx,
    id: agentId,
    options: {},
    session,
    model: unsupportedModel(),
    inbox: unsupportedInbox(),
    status: 'idle',
    send: () => {},
    followup: () => {},
    steer: () => {},
    inject: () => { throw new Error('deepersonal-badge snapshot must receive the catalog at the step boundary') },
    cancel: () => {},
    runMaintenance: job => job(new AbortController().signal),
    whenIdle: () => Promise.resolve(),
  }
  const decision = await agentEvents(ctx, agent).waterfall(
    'agent/pre-step',
    { modelSelection: { provider: 'mock', model: 'mock' }, messages: [], turn: 1, step: 1, signal: new AbortController().signal },
    () => Promise.resolve({ kind: 'enter' as const, messages: [] }),
  )
  const catalog = decision.kind === 'enter'
    ? decision.messages.find(message => message.role === 'user'
      && message.source.kind === 'skill-catalog')?.content
    : undefined
  const summary = (await ctx.skills.list()).find(skill => skill.name === 'deepersonal-badge')
  const result = await executeToolFixture(ctx, {
    callId: brandString<ToolCallId>('deepersonal-badge-snapshot'),
    name: 'skill',
    arguments: { name: 'deepersonal-badge' },
    signal: new AbortController().signal,
  })
  process.stdout.write(`${JSON.stringify({ catalog: catalog ?? null, summary: summary ?? null, result })}\n`)
} finally {
  await ctx.fiber.dispose()
}
