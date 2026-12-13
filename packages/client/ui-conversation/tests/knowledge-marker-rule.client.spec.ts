/** The gateway's retrieval-off marker is transport state and renders as nothing. */
import { Context } from '@deepersonal/cordis'
import { describe, expect, it, onTestFinished } from 'vitest'
import type { UserTextNode } from '@deepersonal/client-ui-conversation/client'
import { UserTextRegistry } from '../src/client/conversation/user-text-registry.ts'
import { knowledgeMarkerRule } from '../src/client/user-text/knowledge-marker-rule.ts'
import { collapseWhitespaceRule, trimWhitespaceRule } from '../src/client/user-text/whitespace-rules.ts'

const MARKER = '\u200B[KNOWLEDGE_OFF]\u200B'

function setup() {
  const ctx = new Context()
  onTestFinished(() => ctx.fiber.dispose())
  const registry = new UserTextRegistry(ctx)
  registry.register(knowledgeMarkerRule)
  registry.register(collapseWhitespaceRule)
  registry.register(trimWhitespaceRule)
  return registry.createEvaluator()
}

function visible(nodes: readonly UserTextNode[]): string {
  return nodes.map(node => node.id === 'text' ? node.data.display ?? node.data.text : `[${node.id}]`).join('')
}

function assertSource(text: string, nodes: readonly UserTextNode[]): void {
  let cursor = 0
  for (const node of nodes) {
    expect(node.start).toBe(cursor)
    expect(node.end).toBeGreaterThan(cursor)
    expect(node.id).toBe('text')
    if (node.id === 'text') expect(node.data.text).toBe(text.slice(node.start, node.end))
    cursor = node.end
  }
  expect(cursor).toBe(text.length)
}

describe('knowledge marker rule', () => {
  it('hides the marker and keeps the rest of the prompt', () => {
    const evaluate = setup()
    const text = `知识库关了吗${MARKER}`
    const nodes = evaluate({ text, facts: {} })
    expect(visible(nodes)).toBe('知识库关了吗')
    assertSource(text, nodes)
  })

  it('leaves a prompt without the marker visible', () => {
    const evaluate = setup()
    const text = '普通提问'
    expect(visible(evaluate({ text, facts: {} }))).toBe(text)
  })

  it('hides a marker that follows other text and keeps later text', () => {
    const evaluate = setup()
    const text = `甲${MARKER}乙`
    const nodes = evaluate({ text, facts: {} })
    expect(visible(nodes)).toBe('甲乙')
    assertSource(text, nodes)
  })

  it('consumes only the marker of a prompt that carries a bare spelled form', () => {
    const evaluate = setup()
    const text = `甲${MARKER}乙${MARKER}`
    expect(visible(evaluate({ text, facts: {} }))).toBe('甲乙')
  })
})
