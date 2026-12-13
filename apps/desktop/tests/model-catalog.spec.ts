/** The desktop keeps the gateway provider's model list valid inside the profile patch. */
import { describe, expect, it } from 'vitest'
import {
  ensureProviderBlock, patchedModelIds, PROVIDER_TEMPLATE, renderModelsBlock, replaceModelsBlock,
} from '../src/model-catalog.ts'

const PLACEHOLDER = `# Your patch layer for this deepersonal profile, applied after every bundle layer:
# a top-level YAML array of loader patch entries (id-targeted config
# overrides, disables, and insert lists; \`!!js\` expressions allowed).
[]
`

const MODELS = [
  { id: 'm1', displayName: 'Qwen Plus', contextWindow: 131072, maxOutputTokens: 8192 },
  { id: 'm2', displayName: 'Qwen3 Max', contextWindow: 262144, maxOutputTokens: 32768 },
]

/**
 * Assert the patch is one YAML sequence: at most one top-level entry, no leftover
 * empty-array placeholder, and exactly one `models:` key under the provider.
 * @param patch the patch text
 */
function assertSequence(patch: string): void {
  expect(patch).not.toMatch(/^\[\][ \t]*$/m)
  expect(patch.match(/^- /gm) ?? []).toHaveLength(1)
  expect(patch.match(/^ {8}models:/gm) ?? []).toHaveLength(1)
}

describe('profile patch model catalog', () => {
  it('replaces the empty-array placeholder of a fresh profile', () => {
    const patch = ensureProviderBlock(PLACEHOLDER, MODELS)
    assertSequence(patch)
    expect(patchedModelIds(patch)).toEqual(['m1', 'm2'])
    expect(patch.startsWith('# Your patch layer')).toBe(true)
    expect(patch).toContain('baseURL: http://127.0.0.1:8080/v1')
  })

  it('writes an empty inline sequence for an account with no grant', () => {
    const patch = ensureProviderBlock(PLACEHOLDER, [])
    assertSequence(patch)
    expect(patch).toContain('        models: []')
    expect(patchedModelIds(patch)).toEqual([])
  })

  it('keeps the provider block when the refreshed catalog is empty', () => {
    const filled = ensureProviderBlock(PLACEHOLDER, MODELS)
    const emptied = ensureProviderBlock(filled, [])
    assertSequence(emptied)
    expect(emptied).toContain('        models: []')
    expect(patchedModelIds(emptied)).toEqual([])
    expect(patchedModelIds(ensureProviderBlock(emptied, MODELS))).toEqual(['m1', 'm2'])
  })

  it('rewrites an inline empty list in place', () => {
    const inline = [...PROVIDER_TEMPLATE, '        models: []', ''].join('\n')
    const patch = ensureProviderBlock(inline, MODELS)
    assertSequence(patch)
    expect(patchedModelIds(patch)).toEqual(['m1', 'm2'])
    expect(patch).not.toContain('models: []')
  })

  it('repairs a patch that already appended entries after the placeholder', () => {
    // The shape a pre-fix refresh left behind: the placeholder beside a block entry.
    const corrupted = `${PLACEHOLDER}- id: llm-pi-ai
  config:
    providers:
      deepersonal-server:
        models: []
        models:
          - id: stale
            name: Stale
            contextWindow: 1
            maxTokens: 1
`
    const updated = ensureProviderBlock(corrupted, MODELS)
    assertSequence(updated)
    expect(patchedModelIds(updated)).toEqual(['m1', 'm2'])
  })

  it('preserves hand-written provider settings around the model list', () => {
    const patch = `- id: llm-pi-ai
  config:
    providers:
      deepersonal-server:
        baseURL: https://gateway.example/v1
        models:
          - id: old
            name: Old
            contextWindow: 1
            maxTokens: 1
`
    const updated = ensureProviderBlock(patch, MODELS)
    assertSequence(updated)
    expect(updated).toContain('baseURL: https://gateway.example/v1')
    expect(updated).not.toContain('id: old')
    expect(patchedModelIds(updated)).toEqual(['m1', 'm2'])
  })

  it('leaves a patch without the provider block alone when it has no models line', () => {
    const unrelated = '# only comments\n'
    expect(replaceModelsBlock(unrelated, MODELS)).toBeUndefined()
    expect(renderModelsBlock([])).toEqual(['        models: []'])
  })
})
