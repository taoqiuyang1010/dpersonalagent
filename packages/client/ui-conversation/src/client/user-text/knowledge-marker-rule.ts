/** Hide the gateway's retrieval-off marker from rendered prompt text. */
import type { UserTextNode, UserTextRule } from '@deepersonal/client-ui-conversation/client'

/** Spelled form of the marker; the Client appends it surrounded by zero-width spaces. */
const MARKER = '[KNOWLEDGE_OFF]'
const ZERO_WIDTH_SPACE = 0x200B

/**
 * Consume the marker the Client appends to prompts sent with knowledge retrieval off.
 *
 * The marker travels inside the prompt text because the model request carries no other
 * per-Session channel, and the gateway strips it before dispatch. Rendering it would
 * show transport state in the user's own message, so the matched span renders as nothing.
 */
export const knowledgeMarkerRule: UserTextRule = {
  id: 'knowledge-marker',
  order: 5,
  match(text, from): UserTextNode<'text'> | undefined {
    const markerStart = text.indexOf(MARKER, from)
    if (markerStart < 0) return undefined
    const start = markerStart > 0 && text.charCodeAt(markerStart - 1) === ZERO_WIDTH_SPACE
      ? markerStart - 1
      : markerStart
    let end = markerStart + MARKER.length
    if (text.charCodeAt(end) === ZERO_WIDTH_SPACE) end += 1
    return { id: 'text', start, end, data: { text: text.slice(start, end), display: '' } }
  },
}
