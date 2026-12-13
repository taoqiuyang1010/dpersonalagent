/** Keep the desktop provider's model list in step with the server catalog without a re-login. */

/** One model the server exposes to clients. */
export interface CatalogModel {
  id: string
  displayName: string
  contextWindow: number
  maxOutputTokens: number
}

/** Provider entry the desktop patch configures for the enterprise gateway. */
const PROVIDER_BLOCK = 'deepersonal-server:'

/**
 * Render the provider's `models:` list at the indentation the patch uses.
 * @param models the catalog models to advertise
 * @returns YAML lines, starting with `models:` and ending after the last entry; an empty
 *   catalog writes the inline empty sequence, because a bare `models:` key is null
 */
export function renderModelsBlock(models: readonly CatalogModel[]): string[] {
  if (models.length === 0) return ['        models: []']
  const lines = ['        models:']
  for (const model of models) {
    lines.push(`          - id: ${model.id}`)
    lines.push(`            name: ${model.displayName}`)
    lines.push(`            contextWindow: ${String(model.contextWindow)}`)
    lines.push(`            maxTokens: ${String(model.maxOutputTokens)}`)
  }
  return lines
}

/**
 * Drop the empty-array placeholder an initialized profile's patch layer carries.
 * Appending entries after `[]`, or keeping `[]` beside them, makes the document an
 * array followed by a second array, which no YAML parser accepts.
 * @param patch the current patch text
 * @returns the patch without its top-level placeholder line
 */
function withoutEmptyPlaceholder(patch: string): string {
  return patch.replace(/^\[\][ \t]*\r?\n?/m, '')
}

/**
 * Replace the gateway provider's `models:` list inside a profile patch.
 * Everything outside that list is preserved byte for byte, so hand-written
 * provider settings survive the refresh.
 * @param patch the current patch text
 * @param models the catalog models to advertise
 * @returns the updated patch text, or undefined when the provider block is absent
 */
export function replaceModelsBlock(patch: string, models: readonly CatalogModel[]): string | undefined {
  const lines = patch.split('\n')
  const providerIndex = lines.findIndex(line => line.trim() === PROVIDER_BLOCK)
  if (providerIndex < 0) return undefined
  const modelsIndex = lines.findIndex((line, index) => index > providerIndex
    && (line.trim() === 'models:' || line.trim() === 'models: []'))
  if (modelsIndex < 0) return undefined
  const indent = lines[modelsIndex]?.match(/^\s*/)?.[0].length ?? 0
  let end = modelsIndex + 1
  while (end < lines.length) {
    const line = lines[end] ?? ''
    const trimmed = line.trim()
    if (trimmed === '') break
    const own = line.match(/^\s*/)?.[0].length ?? 0
    if (own < indent) break
    end += 1
  }
  const replacement = renderModelsBlock(models).map((line, index) => index === 0
    ? `${' '.repeat(indent)}${line.trimStart()}`
    : line)
  return [...lines.slice(0, modelsIndex), ...replacement, ...lines.slice(end)].join('\n')
}

/**
 * Report the model ids a patch currently advertises.
 * @param patch the patch text
 * @returns the ids in file order
 */
export function patchedModelIds(patch: string): string[] {
  return [...patch.matchAll(/^ {10}- id: (\S+)$/gm)].map(match => match[1] ?? '')
}

/** Provider block the desktop needs before any model can be selected; `renderModelsBlock` supplies its model list. */
export const PROVIDER_TEMPLATE = [
  '- id: llm-pi-ai',
  '  name: "@deepersonal/llm-pi-ai"',
  '  config:',
  '    providers:',
  '      deepersonal-server:',
  '        displayName: Deepersonal Server',
  '        api: openai-completions',
  '        baseURL: http://127.0.0.1:8080/v1',
  '        apiKeyEnv: DEEPERSONAL_SERVER_TOKEN',
]

/**
 * Ensure the profile patch configures the gateway provider, inserting the block
 * when a fresh profile has none, then refreshing its model list.
 * @param patch the current patch text
 * @param models the catalog models to advertise
 * @returns the patch text that advertises every catalog model
 */
export function ensureProviderBlock(patch: string, models: readonly CatalogModel[]): string {
  const normalized = withoutEmptyPlaceholder(patch)
  if (normalized.includes(PROVIDER_BLOCK)) {
    return replaceModelsBlock(normalized, models) ?? normalized
  }
  const block = [...PROVIDER_TEMPLATE, ...renderModelsBlock(models)]
  return normalized.trimEnd() + '\n' + block.join('\n') + '\n'
}
