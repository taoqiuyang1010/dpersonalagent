import { useReducer } from 'react'
import type { InjectFace, PropsRuntime } from '@deepersonal/client-ui-slots'
import type { SessionId } from '@deepersonal/session/types'

/** Registration-side knowledge switch address; ui-conversation owns the per-Session value. */
export interface KnowledgeToggleInjected {
  /** Whether one Session answers with knowledge retrieval. */
  knowledgeEnabled: (sessionId: SessionId) => boolean
  /** Turn one Session's knowledge retrieval on or off, persisting the choice. */
  setKnowledgeEnabled: (sessionId: SessionId, enabled: boolean) => void
}

/** Composer pill props: the Session scope plus the switch callbacks. */
export type KnowledgeToggleProps = PropsRuntime<'conversation.input.left'> & InjectFace<KnowledgeToggleInjected>

/** Composer switch that gates knowledge retrieval for the current Session's prompts. */
export function KnowledgeToggle({ sessionId, knowledgeEnabled, setKnowledgeEnabled }: KnowledgeToggleProps) {
  const [, repaint] = useReducer((version: number) => version + 1, 0)
  const enabled = knowledgeEnabled(sessionId)
  return (
    <button
      type="button"
      aria-pressed={enabled}
      title={enabled ? '知识库检索已开启' : '知识库检索已关闭，直接使用大模型'}
      onClick={() => {
        setKnowledgeEnabled(sessionId, !enabled)
        repaint()
      }}
      style={{
        display: 'inline-flex', alignItems: 'center', gap: 6, border: '1px solid #d8e3f2',
        borderRadius: 16, padding: '5px 10px', background: enabled ? '#eef6ff' : '#f5f7fa',
        color: enabled ? '#175cd3' : '#667085', fontSize: 12, cursor: 'pointer', whiteSpace: 'nowrap',
      }}
    >
      <span style={{ width: 8, height: 8, borderRadius: '50%', background: enabled ? '#1677ff' : '#98a2b3' }} />
      知识库 {enabled ? '开' : '关'}
    </button>
  )
}
