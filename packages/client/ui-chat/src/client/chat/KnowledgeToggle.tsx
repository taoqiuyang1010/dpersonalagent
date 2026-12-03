import { useEffect, useState } from 'react'

const STORAGE_KEY = 'deepersonal.knowledge.enabled'

/** Composer switch that gates knowledge retrieval for subsequent messages. */
export function KnowledgeToggle() {
  const [enabled, setEnabled] = useState(() => localStorage.getItem(STORAGE_KEY) !== 'false')
  useEffect(() => {
    ;(globalThis as { __deepersonalKnowledgeEnabled?: boolean }).__deepersonalKnowledgeEnabled = enabled
  }, [enabled])
  return (
    <button
      type="button"
      aria-pressed={enabled}
      title={enabled ? '知识库检索已开启' : '知识库检索已关闭，直接使用大模型'}
      onClick={() => {
        const next = !enabled
        setEnabled(next)
        localStorage.setItem(STORAGE_KEY, String(next))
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
