import { useEffect, useRef, useState } from 'react'
import type { ChangeEvent, FormEvent } from 'react'
import css from './KnowledgePage.module.css'

interface KnowledgeBase {
  id: string
  name: string
  description: string | null
  visibility: 'PRIVATE' | 'DEPARTMENT' | 'ORGANIZATION' | 'PUBLIC'
  ownerName: string
  departmentName: string | null
  documentCount: number
  canEdit: boolean
  updatedAt: string
}

interface KnowledgeDocument {
  id: string
  fileName: string
  mimeType: string
  sizeBytes: number
  status: 'PARSING' | 'READY' | 'FAILED'
  chunkCount: number
  failureReason: string | null
  uploaderName: string
  updatedAt: string
}

interface KnowledgeApi {
  bases(visibility: string, query: string): Promise<unknown>
  createBase(input: { name: string; description: string; visibility: string }): Promise<unknown>
  updateBase(id: string, input: { name: string; description: string; visibility: string }): Promise<unknown>
  deleteBase(id: string): Promise<void>
  documents(baseId: string): Promise<unknown>
  upload(baseId: string, fileName: string, mimeType: string, bytes: string): Promise<unknown>
  deleteDocument(baseId: string, documentId: string): Promise<void>
  reparse(baseId: string, documentId: string): Promise<unknown>
  download(baseId: string, documentId: string, fileName: string, mode: 'open' | 'save'): Promise<unknown>
}

const VISIBILITY_LABEL: Record<KnowledgeBase['visibility'], string> = {
  PRIVATE: '私有',
  DEPARTMENT: '部门共享',
  ORGANIZATION: '组织共享',
  PUBLIC: '公开',
}

const FILTERS = [
  { value: 'ALL', label: '全部' },
  { value: 'PUBLIC', label: '公开' },
  { value: 'DEPARTMENT', label: '部门' },
  { value: 'PRIVATE', label: '个人' },
] as const

function api(): KnowledgeApi | undefined {
  return (globalThis as { deepersonalDesktop?: { knowledge?: KnowledgeApi } }).deepersonalDesktop?.knowledge
}

function asArray<T>(value: unknown): T[] {
  return Array.isArray(value) ? value as T[] : []
}

function relTime(value: string): string {
  const minutes = Math.max(1, Math.floor((Date.now() - new Date(value).getTime()) / 60000))
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  return `${Math.floor(hours / 24)} 天前`
}

function sizeText(bytes: number): string {
  if (bytes >= 1024 * 1024) return `${(bytes / 1024 / 1024).toFixed(1)} MB`
  return `${Math.max(1, Math.round(bytes / 1024))} KB`
}

function bytesToBase64(bytes: Uint8Array): string {
  let binary = ''
  const chunk = 0x8000
  for (let offset = 0; offset < bytes.length; offset += chunk) {
    binary += String.fromCharCode(...bytes.subarray(offset, offset + chunk))
  }
  return btoa(binary)
}

function extension(name: string): string {
  const index = name.lastIndexOf('.')
  return index < 0 ? '' : name.slice(index + 1).toUpperCase()
}

function ScopeIcon({ scope }: { scope: KnowledgeBase['visibility'] }) {
  return <span className={css.scopeIcon} aria-hidden="true">{scope === 'PUBLIC' ? '◎' : scope === 'ORGANIZATION' ? '▦' : scope === 'DEPARTMENT' ? '♧' : '⌑'}</span>
}

/** Knowledge base workspace rendered inside the existing shell overlay. */
export function KnowledgePage() {
  const knowledge = api()
  const [bases, setBases] = useState<KnowledgeBase[]>([])
  const [filter, setFilter] = useState('ALL')
  const [query, setQuery] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState<KnowledgeBase | null>(null)
  const [documents, setDocuments] = useState<KnowledgeDocument[]>([])
  const [documentsLoading, setDocumentsLoading] = useState(false)
  const [citationNote, setCitationNote] = useState('')
  const [baseDialog, setBaseDialog] = useState(false)
  const [editing, setEditing] = useState<KnowledgeBase | null>(null)
  const [baseError, setBaseError] = useState('')
  const [form, setForm] = useState({ name: '', description: '', visibility: 'PRIVATE' })
  const [uploading, setUploading] = useState<Array<{ name: string; state: string }>>([])
  const [dragActive, setDragActive] = useState(false)
  const fileInput = useRef<HTMLInputElement>(null)

  useEffect(() => {
    let active = true
    setLoading(true)
    setError('')
    if (knowledge === undefined) {
      setError('知识库服务不可用')
      setLoading(false)
      return () => { active = false }
    }
    void knowledge.bases(filter, query).then(value => {
      if (active) setBases(asArray<KnowledgeBase>(value))
    }).catch((reason: unknown) => {
      if (active) setError(reason instanceof Error ? reason.message : '知识库加载失败')
    }).finally(() => {
      if (active) setLoading(false)
    })
    return () => { active = false }
  }, [knowledge, filter, query])

  async function loadDocuments(base: KnowledgeBase): Promise<void> {
    if (knowledge === undefined) return
    setDocumentsLoading(true)
    try {
      setDocuments(asArray<KnowledgeDocument>(await knowledge.documents(base.id)))
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '文件加载失败')
    } finally {
      setDocumentsLoading(false)
    }
  }

  function openBase(base: KnowledgeBase): void {
    setCitationNote('')
    setSelected(base)
    setDocuments([])
    void loadDocuments(base)
  }

  function openCreate(): void {
    setEditing(null)
    setForm({ name: '', description: '', visibility: 'PRIVATE' })
    setBaseError('')
    setBaseDialog(true)
  }

  function openEdit(base: KnowledgeBase): void {
    setEditing(base)
    setForm({ name: base.name, description: base.description ?? '', visibility: base.visibility })
    setBaseError('')
    setBaseDialog(true)
  }

  async function saveBase(event: FormEvent): Promise<void> {
    event.preventDefault()
    if (knowledge === undefined) return
    setBaseError('')
    try {
      if (editing !== null) {
        await knowledge.updateBase(editing.id, form)
      } else {
        await knowledge.createBase(form)
      }
      setBaseDialog(false)
      setSelected(null)
      const value = await knowledge.bases(filter, query)
      setBases(asArray<KnowledgeBase>(value))
    } catch (reason) {
      setBaseError(reason instanceof Error ? reason.message : '保存失败')
    }
  }

  async function removeBase(base: KnowledgeBase): Promise<void> {
    if (knowledge === undefined) return
    if (!window.confirm(`确定删除知识库「${base.name}」吗？其中的文件也会删除。`)) return
    try {
      await knowledge.deleteBase(base.id)
      if (selected?.id === base.id) setSelected(null)
      setBases(await knowledge.bases(filter, query) as KnowledgeBase[])
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '删除失败')
    }
  }

  async function uploadFiles(event: ChangeEvent<HTMLInputElement>): Promise<void> {
    const files = [...(event.target.files ?? [])]
    event.target.value = ''
    await uploadSelectedFiles(files)
  }

  async function uploadSelectedFiles(files: File[]): Promise<void> {
    if (knowledge === undefined || selected === null || !files.length) return
    const allowed = new Set(['pdf', 'doc', 'docx', 'xls', 'xlsx', 'csv', 'ppt', 'pptx', 'txt', 'md', 'html', 'json', 'png', 'jpg', 'jpeg', 'webp'])
    const queue: Array<{ name: string; state: string }> = files.map(file => {
      const ext = file.name.includes('.') ? file.name.split('.').pop()!.toLowerCase() : ''
      if (!allowed.has(ext)) return { name: file.name, state: '不支持的文件格式' }
      if (file.size > 100 * 1024 * 1024) return { name: file.name, state: '文件超过 100 MB' }
      return { name: file.name, state: '上传中' }
    })
    setUploading(queue)
    for (let index = 0; index < files.length; index++) {
      const file = files[index]!
      if (queue[index]!.state !== '上传中') continue
      try {
        setUploading(current => current.map((item, itemIndex) => itemIndex === index ? { ...item, state: '上传中' } : item))
        const bytes = new Uint8Array(await file.arrayBuffer())
        const encoded = bytesToBase64(bytes)
        await knowledge.upload(selected.id, file.name, file.type, encoded)
        setUploading(current => current.map((item, itemIndex) => itemIndex === index ? { ...item, state: '解析中' } : item))
      } catch (reason) {
        setUploading(current => current.map((item, itemIndex) => itemIndex === index
          ? { ...item, state: reason instanceof Error ? reason.message : '上传失败' } : item))
      }
    }
    await loadDocuments(selected)
    window.setTimeout(() => { void loadDocuments(selected) }, 1500)
    window.setTimeout(() => { setUploading([]) }, 2400)
  }

  async function removeDocument(document: KnowledgeDocument): Promise<void> {
    if (knowledge === undefined || selected === null) return
    if (!window.confirm(`确定删除「${document.fileName}」吗？`)) return
    try {
      await knowledge.deleteDocument(selected.id, document.id)
      await loadDocuments(selected)
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '删除失败')
    }
  }

  async function reparse(document: KnowledgeDocument): Promise<void> {
    if (knowledge === undefined || selected === null) return
    try {
      await knowledge.reparse(selected.id, document.id)
      await loadDocuments(selected)
      window.setTimeout(() => { void loadDocuments(selected) }, 1200)
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '重新解析失败')
    }
  }

  async function openDocument(document: KnowledgeDocument): Promise<void> {
    if (knowledge === undefined || selected === null) return
    setError('')
    try {
      await knowledge.download(selected.id, document.id, document.fileName, 'open')
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '预览失败')
    }
  }

  async function saveDocument(document: KnowledgeDocument): Promise<void> {
    if (knowledge === undefined || selected === null) return
    setError('')
    try {
      await knowledge.download(selected.id, document.id, document.fileName, 'save')
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '下载失败')
    }
  }

  useEffect(() => {
    // Clear any conversation drop overlay left active before this page opened.
    window.dispatchEvent(new DragEvent('dragend'))
  }, [])

  useEffect(() => {
    const handle = (event: Event): void => {
      const detail = (event as CustomEvent<{ baseId?: string; documentId?: string | null; chunk?: number }>).detail
      if (detail?.baseId === undefined || knowledge === undefined) return
      void (async () => {
        try {
          const rows = asArray<KnowledgeBase>(await knowledge.bases('ALL', ''))
          setBases(rows)
          const base = rows.find(item => item.id === detail.baseId)
          if (base === undefined) {
            setError('该知识库你当前没有访问权限，无法跳转')
            return
          }
          setSelected(base)
          setCitationNote(`已从对话来源打开知识库「${base.name}」`)
          await loadDocuments(base)
        } catch (reason) {
          setError(reason instanceof Error ? reason.message : '无法打开知识库')
        }
      })()
    }
    window.addEventListener('deepersonal:knowledge-link', handle)
    return () => { window.removeEventListener('deepersonal:knowledge-link', handle) }
  }, [knowledge, loadDocuments])

  return <div className={css.root}
    onDragEnter={(event) => {
      if (selected === null) return
      event.preventDefault()
      event.stopPropagation()
      setDragActive(true)
    }}
    onDragOver={(event) => {
      if (selected === null) return
      event.preventDefault()
      event.stopPropagation()
      setDragActive(true)
    }}
    onDragLeave={(event) => {
      event.stopPropagation()
      if (!event.currentTarget.contains(event.relatedTarget as Node | null)) setDragActive(false)
    }}
    onDrop={(event) => {
      if (selected === null) return
      event.preventDefault()
      event.stopPropagation()
      setDragActive(false)
      void uploadSelectedFiles([...(event.dataTransfer.files ?? [])])
    }}>
    {selected !== null && <div className={css.topbar}>
      <button type="button" className={css.back} onClick={() => { setSelected(null); setCitationNote('') }}>‹ 返回知识库</button>
    </div>}
    <div className={css.page}>
      {selected === null ? <KnowledgeList
        bases={bases} filter={filter} query={query} loading={loading} error={error}
        onFilter={setFilter} onQuery={setQuery} onOpen={openBase} onCreate={openCreate}
        onEdit={openEdit} onDelete={removeBase}
      /> : <KnowledgeDetail
        base={selected} documents={documents} loading={documentsLoading} uploading={uploading}
        citationNote={citationNote}
        dragActive={dragActive} onDragActive={setDragActive}
        onBack={() => setSelected(null)} onEdit={() => openEdit(selected)} onUpload={() => fileInput.current?.click()}
        onDropFiles={(files) => { setDragActive(false); void uploadSelectedFiles(files) }}
        onDeleteDocument={removeDocument} onReparse={reparse} onPreview={openDocument} onDownload={saveDocument}
      />}
    </div>
    <input ref={fileInput} type="file" multiple hidden
      accept=".pdf,.doc,.docx,.xls,.xlsx,.csv,.ppt,.pptx,.txt,.md,.html,.json,.png,.jpg,.jpeg,.webp"
      onChange={(event) => { void uploadFiles(event) }} />
    {baseDialog && <div className={css.mask} onClick={(event) => { if (event.target === event.currentTarget) setBaseDialog(false) }}>
      <form className={css.modal} onSubmit={(event) => { void saveBase(event) }}>
        <div className={css.modalHead}><h2>{editing === null ? '新建知识库' : '编辑知识库'}</h2><button type="button" className={css.close} onClick={() => setBaseDialog(false)}>✕</button></div>
        {baseError !== '' && <div className={css.error}>{baseError}</div>}
        <div className={css.field}><label>知识库名称<span>*</span></label><input value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} autoFocus placeholder="例如：RAgents客服" /></div>
        <div className={css.field}><label>说明</label><textarea value={form.description} onChange={(event) => setForm({ ...form, description: event.target.value })} placeholder="描述这个知识库的用途" /></div>
        <div className={css.field}><label>共享范围<span>*</span></label><div className={css.scopes}>
          {(Object.keys(VISIBILITY_LABEL) as KnowledgeBase['visibility'][]).map(scope => <button key={scope} type="button"
            className={form.visibility === scope ? css.scopeSelected : css.scope}
            onClick={() => setForm({ ...form, visibility: scope })}>
            <b>{VISIBILITY_LABEL[scope]}</b>
            <small>{scope === 'PRIVATE' ? '仅自己可见' : scope === 'DEPARTMENT' ? '同部门用户可见' : scope === 'ORGANIZATION' ? '同组织用户可见' : '所有用户可见'}</small>
          </button>)}
        </div></div>
        <div className={css.modalFoot}><button type="button" className={css.secondary} onClick={() => setBaseDialog(false)}>取消</button><button type="submit" className={css.primary}>{editing === null ? '创建知识库' : '更新'}</button></div>
      </form>
    </div>}
  </div>
}

function KnowledgeList(props: {
  bases: KnowledgeBase[]
  filter: string
  query: string
  loading: boolean
  error: string
  onFilter: (value: string) => void
  onQuery: (value: string) => void
  onOpen: (base: KnowledgeBase) => void
  onCreate: () => void
  onEdit: (base: KnowledgeBase) => void
  onDelete: (base: KnowledgeBase) => Promise<void>
}) {
  return <>
    <div className={css.head}><div><h1>知识库管理</h1><p>管理和组织您的知识库文件</p></div><button type="button" className={css.primary} onClick={props.onCreate}>＋ 新建知识库</button></div>
    <div className={css.toolbar}>
      <div className={css.filterTabs}>{FILTERS.map(item => <button key={item.value} type="button"
        className={props.filter === item.value ? css.filterTabActive : css.filterTab} onClick={() => props.onFilter(item.value)}>{item.label}</button>)}</div>
    </div>
    <div className={css.searchTools}>
      <label className={css.searchField}><span className={css.searchGlyph}>⌕</span><input value={props.query} onChange={(event) => props.onQuery(event.target.value)} placeholder="搜索知识库" /></label>
    </div>
    {props.error !== '' && <div className={css.error}>{props.error}</div>}
    {props.loading ? <div className={css.empty}>正在加载知识库…</div>
      : props.bases.length === 0 ? <div className={css.empty}><b>还没有知识库</b><span>创建第一个知识库，上传文档后即可让智能体基于它回答。</span><button type="button" className={css.primary} onClick={props.onCreate}>＋ 新建知识库</button></div>
        : <div className={css.grid}>{props.bases.map(base => <div key={base.id} className={css.card} onClick={() => props.onOpen(base)}>
          <div className={css.cardHead}>
            <span className={css.cardIcon}><ScopeIcon scope={base.visibility} /></span>
            <div className={css.cardHeading}><div className={css.cardTitle}>{base.name}</div><div className={css.cardScope}>{VISIBILITY_LABEL[base.visibility]}</div></div>
            <div className={css.cardActions}>
              {base.canEdit && <button type="button" className={css.cardAction} onClick={(event) => { event.stopPropagation(); props.onEdit(base) }}>编辑</button>}
              {base.canEdit && <button type="button" className={css.cardActionDanger} onClick={(event) => { event.stopPropagation(); void props.onDelete(base) }}>删除</button>}
            </div>
          </div>
          <div className={css.cardDesc}>{base.description || '暂无说明'}</div>
          <div className={css.cardChips}><span className={css.cardChip}>{base.documentCount} 个文件</span></div>
          <div className={css.cardFooter}><span>更新于 {relTime(base.updatedAt)}</span><span className={css.cardOpen}>打开 ›</span></div>
        </div>)}</div>}
  </>
}

function KnowledgeDetail(props: {
  base: KnowledgeBase
  documents: KnowledgeDocument[]
  loading: boolean
  uploading: Array<{ name: string; state: string }>
  citationNote: string
  dragActive: boolean
  onDragActive: (active: boolean) => void
  onDropFiles: (files: File[]) => void
  onBack: () => void
  onEdit: () => void
  onUpload: () => void
  onDeleteDocument: (document: KnowledgeDocument) => Promise<void>
  onReparse: (document: KnowledgeDocument) => Promise<void>
  onPreview: (document: KnowledgeDocument) => Promise<void>
  onDownload: (document: KnowledgeDocument) => Promise<void>
}) {
  return <>
    <div className={css.detailHead}>
      <div><div className={css.detailTitle}><ScopeIcon scope={props.base.visibility} /><h1>{props.base.name}</h1><span className={css.badge}>{VISIBILITY_LABEL[props.base.visibility]}</span></div>
        <p>{props.base.description || '暂无说明'}</p></div>
      <div className={css.headActions}><button type="button" className={css.secondary} onClick={props.onEdit}>编辑知识库</button><button type="button" className={css.primary} onClick={props.onUpload}>＋ 上传文档（可多选）</button></div>
    </div>
    <div className={css.summary}><span>文件总数 <b>{props.documents.length}</b></span><span>可用 <b>{props.documents.filter(d => d.status === 'READY').length}</b></span><span>所属部门 <b>{props.base.departmentName ?? '—'}</b></span><span>所有者 <b>{props.base.ownerName}</b></span></div>
    {props.citationNote !== '' && <div className={css.citationNote}>{props.citationNote}</div>}
    <div className={props.dragActive ? css.dropzoneActive : css.dropzone}
      onClick={props.onUpload}>
      <b>拖拽多个文件到这里，或点击选择文件</b>
      <small>支持多选 PDF、Word、Excel、PowerPoint、TXT、Markdown、CSV、图片，单个文件不超过 100 MB</small>
    </div>
    {props.uploading.length > 0 && <div className={css.uploadQueue}>{props.uploading.map(item => <div key={item.name}><span>{item.name}</span><em>{item.state}</em></div>)}</div>}
    {props.loading ? <div className={css.empty}>正在加载文件…</div>
      : props.documents.length === 0 ? <div className={css.empty}><b>这个知识库还没有文件</b><span>上传 PDF、Word、Excel、PPT 或文本文件开始构建知识。</span><button type="button" className={css.primary} onClick={props.onUpload}>＋ 上传文档</button></div>
        : <div className={css.tableWrap}><table><thead><tr><th>文件名</th><th>类型</th><th>大小</th><th>状态</th><th>分块</th><th>上传人</th><th>更新时间</th><th>操作</th></tr></thead>
          <tbody>{props.documents.map(document => <tr key={document.id}>
            <td><div className={css.file}><span className={css.fileIcon}>{extension(document.fileName)}</span><button type="button" className={css.fileButton} onClick={() => { void props.onPreview(document) }}>{document.fileName}</button></div></td>
            <td>{extension(document.fileName)}</td><td>{sizeText(document.sizeBytes)}</td>
            <td><span className={document.status === 'READY' ? css.stateReady : document.status === 'FAILED' ? css.stateFailed : css.stateParsing}>{document.status === 'READY' ? '可用' : document.status === 'FAILED' ? '解析失败' : '解析中'}</span>{document.failureReason !== null && <div className={css.failure}>{document.failureReason}</div>}</td>
            <td>{document.chunkCount}</td><td>{document.uploaderName}</td><td>{relTime(document.updatedAt)}</td>
            <td><div className={css.rowActions}><button type="button" onClick={() => { void props.onPreview(document) }}>预览</button><button type="button" onClick={() => { void props.onDownload(document) }}>下载</button>{document.status === 'FAILED' && <button type="button" onClick={() => { void props.onReparse(document) }}>重新解析</button>}<button type="button" className={css.danger} onClick={() => { void props.onDeleteDocument(document) }}>删除</button></div></td>
          </tr>)}</tbody></table></div>}
  </>
}
