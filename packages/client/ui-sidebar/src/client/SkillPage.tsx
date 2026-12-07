import { useEffect, useMemo, useRef, useState } from 'react'
import css from './SkillPage.module.css'

interface SkillSummary {
  id: string
  name: string
  displayName: string
  description: string
  whenToUse?: string
  category?: string
  visibility: 'PRIVATE' | 'PUBLIC'
  status: string
  currentVersion: number | null
  pendingVersion: number | null
  ownerId: string
  canManage: boolean
  canReview: boolean
  updatedAt: string
}
interface SkillVersion { version: number; status: string; changeNote?: string; reviewComment?: string; createdAt: string; publishedAt?: string }
interface SkillResource { id: string; fileName: string; mimeType: string; sizeBytes: number }
interface SkillDetail { summary: SkillSummary; editingVersion: number | null; body: string; versions: SkillVersion[]; resources: SkillResource[] }
interface SkillApi {
  list(scope?: string): Promise<unknown>
  detail(id: string): Promise<unknown>
  create(input: unknown): Promise<unknown>
  update(id: string, input: unknown): Promise<unknown>
  disable(id: string): Promise<void>
  upload(id: string, fileName: string, mimeType: string, bytes: string): Promise<unknown>
  importFile(fileName: string, bytes: string, visibility: string): Promise<unknown>
  deleteResource(id: string, resourceId: string): Promise<void>
  review(id: string, decision: string, comment: string): Promise<unknown>
  sync(): Promise<unknown>
}
interface FormState {
  name: string
  displayName: string
  description: string
  whenToUse: string
  category: string
  visibility: 'PRIVATE' | 'PUBLIC'
  body: string
  changeNote: string
}

const EMPTY: FormState = {
  name: '', displayName: '', description: '', whenToUse: '', category: '',
  visibility: 'PRIVATE', body: '# 技能名称\n\n## 目标\n\n## 使用步骤\n\n## 输出格式\n', changeNote: '',
}

function api(): SkillApi | undefined {
  return (globalThis as { deepersonalDesktop?: { skills?: SkillApi } }).deepersonalDesktop?.skills
}
function statusLabel(skill: SkillSummary): string {
  if (skill.pendingVersion !== null) return '待审核'
  if (skill.status === 'PUBLISHED') return '已发布'
  if (skill.status === 'REJECTED') return '已驳回'
  if (skill.status === 'DISABLED') return '已停用'
  return '草稿'
}
function statusClass(skill: SkillSummary): string {
  if (skill.pendingVersion !== null) return css.amber ?? ''
  if (skill.status === 'PUBLISHED') return css.green ?? ''
  if (skill.status === 'REJECTED' || skill.status === 'DISABLED') return css.red ?? ''
  return ''
}
function formatDate(value: string): string {
  const date = new Date(value)
  return `${date.getMonth() + 1}/${date.getDate()} ${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}
function toBase64(bytes: Uint8Array): string {
  let binary = ''
  for (const byte of bytes) binary += String.fromCharCode(byte)
  return btoa(binary)
}

/** User-facing managed SKILL library. */
export function SkillPage() {
  const [items, setItems] = useState<SkillSummary[]>([])
  const [tab, setTab] = useState<'all' | 'mine' | 'pending'>('all')
  const [query, setQuery] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [detail, setDetail] = useState<SkillDetail>()
  const [dialog, setDialog] = useState(false)
  const [editing, setEditing] = useState<SkillDetail>()
  const [form, setForm] = useState<FormState>(EMPTY)
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState('')
  const [reviewComment, setReviewComment] = useState('')
  const [notice, setNotice] = useState('')
  const [menuOpen, setMenuOpen] = useState(false)
  const [importOpen, setImportOpen] = useState(false)
  const [importFile, setImportFile] = useState<File>()
  const [importVisibility, setImportVisibility] = useState<'PRIVATE' | 'PUBLIC'>('PRIVATE')
  const [importing, setImporting] = useState(false)
  const [importError, setImportError] = useState('')
  const [dragImport, setDragImport] = useState(false)
  const fileInput = useRef<HTMLInputElement>(null)
  const importInput = useRef<HTMLInputElement>(null)
  const bridge = api()

  const load = (): void => {
    if (bridge === undefined) { setError('当前客户端不支持 SKILL 管理'); setLoading(false); return }
    setLoading(true)
    setError('')
    void bridge.list('all').then((value) => {
      setItems(Array.isArray(value) ? value as SkillSummary[] : [])
    }).catch((reason: unknown) => {
      setError(reason instanceof Error ? reason.message : 'SKILL 加载失败')
    }).finally(() => { setLoading(false) })
  }
  useEffect(() => { load(); void bridge?.sync().catch(() => undefined) }, []) // eslint-disable-line react-hooks/exhaustive-deps

  const filtered = useMemo(() => items.filter((item) => {
    if (tab === 'mine' && !item.canManage) return false
    if (tab === 'pending' && item.pendingVersion === null) return false
    const text = `${item.displayName} ${item.name} ${item.description}`.toLowerCase()
    return text.includes(query.trim().toLowerCase())
  }), [items, query, tab])

  const openDetail = (id: string): void => {
    if (bridge === undefined) return
    setNotice('')
    setReviewComment('')
    void bridge.detail(id).then((value) => { setDetail(value as SkillDetail) }).catch((reason: unknown) => {
      setError(reason instanceof Error ? reason.message : 'SKILL 详情加载失败')
    })
  }
  const openCreate = (): void => { setEditing(undefined); setForm(EMPTY); setFormError(''); setDialog(true) }
  const openEdit = (): void => {
    if (detail === undefined) return
    setEditing(detail)
    setForm({
      name: detail.summary.name,
      displayName: detail.summary.displayName,
      description: detail.summary.description,
      whenToUse: detail.summary.whenToUse ?? '',
      category: detail.summary.category ?? '',
      visibility: detail.summary.visibility,
      body: detail.body,
      changeNote: '',
    })
    setFormError('')
    setDialog(true)
  }
  const save = (): void => {
    if (bridge === undefined) return
    setSaving(true)
    setFormError('')
    const payload = { ...form }
    const request = editing === undefined ? bridge.create(payload) : bridge.update(editing.summary.id, payload)
    void request.then(async () => {
      setDialog(false)
      setNotice(editing === undefined ? 'SKILL 已创建' : '新版本已保存')
      await bridge.sync().catch(() => undefined)
      load()
      if (editing !== undefined) openDetail(editing.summary.id)
    }).catch((reason: unknown) => {
      setFormError(reason instanceof Error ? reason.message : '保存 SKILL 失败')
    }).finally(() => { setSaving(false) })
  }
  const upload = (file: File): void => {
    if (bridge === undefined || detail === undefined) return
    setNotice('正在上传资源…')
    void file.arrayBuffer().then(async (buffer) => {
      await bridge.upload(detail.summary.id, file.name, file.type || 'application/octet-stream',
        toBase64(new Uint8Array(buffer)))
      setNotice('资源已上传')
      openDetail(detail.summary.id)
    }).catch((reason: unknown) => { setNotice(reason instanceof Error ? reason.message : '资源上传失败') })
  }
  const removeResource = (resourceId: string): void => {
    if (bridge === undefined || detail === undefined) return
    void bridge.deleteResource(detail.summary.id, resourceId).then(() => openDetail(detail.summary.id))
      .catch((reason: unknown) => { setNotice(reason instanceof Error ? reason.message : '删除资源失败') })
  }
  const review = (decision: 'APPROVE' | 'REJECT'): void => {
    if (bridge === undefined || detail === undefined) return
    void bridge.review(detail.summary.id, decision, reviewComment).then(async () => {
      setNotice(decision === 'APPROVE' ? '已通过审核' : '已驳回')
      await bridge.sync().catch(() => undefined)
      load()
      openDetail(detail.summary.id)
    }).catch((reason: unknown) => { setNotice(reason instanceof Error ? reason.message : '审核失败') })
  }
  const disable = (): void => {
    if (bridge === undefined || detail === undefined) return
    if (!window.confirm(`确定停用 SKILL“${detail.summary.displayName}”吗？`)) return
    void bridge.disable(detail.summary.id).then(async () => {
      setDetail(undefined)
      await bridge.sync().catch(() => undefined)
      load()
    }).catch((reason: unknown) => { setNotice(reason instanceof Error ? reason.message : '停用失败') })
  }
  const chooseImport = (file: File): void => {
    if (!/\.(zip|md)$/i.test(file.name)) {
      setImportError('只支持 .zip 或 .md 文件')
      return
    }
    setImportFile(file)
    setImportError('')
  }
  const runImport = (): void => {
    if (bridge === undefined || importFile === undefined) return
    setImporting(true)
    setImportError('')
    void importFile.arrayBuffer().then(async (buffer) => {
      const created = await bridge.importFile(importFile.name, toBase64(new Uint8Array(buffer)), importVisibility) as SkillSummary
      setImportOpen(false)
      setNotice(`已导入 ${created.displayName}`)
      await bridge.sync().catch(() => undefined)
      load()
      openDetail(created.id)
    }).catch((reason: unknown) => {
      setImportError(reason instanceof Error ? reason.message : '导入失败')
    }).finally(() => { setImporting(false) })
  }

  return <div className={css.root}>
    <div className={css.page}>
      <div className={css.head}>
        <div><h1>SKILL 管理</h1><p>把可复用的工作方法沉淀成 SKILL，供智能会话按需加载</p></div>
        <div className={css.createWrap}>
          <div className={css.createGroup}>
            <button className={`${css.primary} ${css.createPrimary}`} onClick={openCreate}>＋ 新建</button>
            <button className={css.primaryMore} aria-label="新建方式" aria-expanded={menuOpen} onClick={() => setMenuOpen(value => !value)}>⌄</button>
          </div>
          {menuOpen && <>
            <div className={css.menuBackdrop} onClick={() => setMenuOpen(false)} />
            <div className={css.createMenu}>
              <button onClick={() => { setMenuOpen(false); openCreate() }}>创建技能</button>
              <button onClick={() => { setMenuOpen(false); setImportFile(undefined); setImportError(''); setImportVisibility('PRIVATE'); setImportOpen(true) }}>导入技能</button>
            </div>
          </>}
        </div>
      </div>
      <div className={css.stats}>
        <div><span>全部 SKILL</span><b>{items.length}</b></div>
        <div><span>已发布</span><b>{items.filter(item => item.status === 'PUBLISHED' && item.pendingVersion === null).length}</b></div>
        <div><span>待审核</span><b>{items.filter(item => item.pendingVersion !== null).length}</b></div>
        <div><span>我的 SKILL</span><b>{items.filter(item => item.canManage).length}</b></div>
      </div>
      <div className={css.toolbar}>
        <div className={css.tabs}>
          <button className={tab === 'all' ? css.tabActive : css.tab} onClick={() => setTab('all')}>全部</button>
          <button className={tab === 'mine' ? css.tabActive : css.tab} onClick={() => setTab('mine')}>我的</button>
          <button className={tab === 'pending' ? css.tabActive : css.tab} onClick={() => setTab('pending')}>待审核</button>
        </div>
        <input className={css.search} value={query} onChange={(event) => setQuery(event.target.value)} placeholder="搜索 SKILL 名称或描述" />
      </div>
      {error !== '' && <div className={css.error}>{error}</div>}
      {notice !== '' && <div className={css.notice}>{notice}</div>}
      <div className={css.tableWrap}>
        <table><thead><tr><th>SKILL</th><th>描述</th><th>可见性</th><th>分类</th><th>状态</th><th>版本</th><th>更新时间</th><th></th></tr></thead>
          <tbody>{filtered.map(item => <tr key={item.id} onClick={() => openDetail(item.id)}>
            <td><div className={css.nameCell}><span className={css.icon}>◇</span><div><b>{item.displayName}</b><small>{item.name}</small></div></div></td>
            <td><span className={css.desc}>{item.description}</span></td>
            <td><span className={css.chip}>{item.visibility === 'PRIVATE' ? '私有' : '公开'}</span></td>
            <td>{item.category || '—'}</td>
            <td><span className={`${css.chip} ${statusClass(item)}`}>{statusLabel(item)}</span></td>
            <td>v{item.pendingVersion ?? item.currentVersion ?? 1}</td>
            <td>{formatDate(item.updatedAt)}</td>
            <td><button className={css.link} onClick={(event) => { event.stopPropagation(); openDetail(item.id) }}>查看</button></td>
          </tr>)}</tbody>
        </table>
        {loading && <div className={css.empty}>正在加载 SKILL…</div>}
        {!loading && filtered.length === 0 && <div className={css.empty}>没有匹配的 SKILL。</div>}
      </div>
    </div>

    {detail !== undefined && <div className={css.drawerMask} onClick={() => setDetail(undefined)}>
      <aside className={css.drawer} onClick={(event) => event.stopPropagation()}>
        <div className={css.drawerHead}><div className={css.drawerTitle}><span className={css.icon}>◇</span><div><h2>{detail.summary.displayName}</h2><small>{detail.summary.name} · {detail.summary.visibility === 'PRIVATE' ? '私有' : '公开'}</small></div></div><button className={css.close} onClick={() => setDetail(undefined)}>×</button></div>
        <div className={css.drawerBody}>
          <div className={css.detailChips}><span className={`${css.chip} ${statusClass(detail.summary)}`}>{statusLabel(detail.summary)}</span><span className={css.chip}>v{detail.editingVersion ?? 1}</span><span className={css.chip}>{detail.summary.category || '未分类'}</span></div>
          <p className={css.detailDesc}>{detail.summary.description}</p>
          {detail.summary.canManage && <div className={css.actions}><button className={css.secondary} onClick={openEdit}>编辑为新版本</button><button className={css.secondary} onClick={() => fileInput.current?.click()}>上传资源</button>{detail.summary.pendingVersion === null && detail.summary.status !== 'DISABLED' && <button className={css.danger} onClick={disable}>停用</button>}</div>}
          <h3>指令内容</h3><pre className={css.code}>{detail.body}</pre>
          <h3>资源文件</h3>
          {detail.resources.length === 0 ? <div className={css.muted}>暂无资源文件</div> : detail.resources.map(resource => <div className={css.resource} key={resource.id}><span>▤ {resource.fileName}</span><small>{(resource.sizeBytes / 1024).toFixed(0)} KB</small>{detail.summary.canManage && <button className={css.linkDanger} onClick={() => removeResource(resource.id)}>删除</button>}</div>)}
          <h3>版本</h3>
          {detail.versions.map(version => <div className={css.version} key={version.version}><b>v{version.version}</b><span className={css.chip}>{version.status}</span><span>{version.changeNote || '—'}</span><time>{formatDate(version.createdAt)}</time></div>)}
          {detail.summary.canReview && <div className={css.reviewBox}><h3>公开 SKILL 审核</h3><textarea value={reviewComment} onChange={(event) => setReviewComment(event.target.value)} placeholder="审核意见（驳回时必填）" /><div className={css.actions}><button className={css.secondary} onClick={() => review('REJECT')}>驳回</button><button className={css.primary} onClick={() => review('APPROVE')}>通过</button></div></div>}
        </div>
      </aside>
    </div>}

    {dialog && <div className={css.modalMask} onClick={() => setDialog(false)}>
      <div className={css.modal} onClick={(event) => event.stopPropagation()}>
        <div className={css.modalHead}><h2>{editing === undefined ? '新建 SKILL' : '编辑 SKILL'}</h2><button className={css.close} onClick={() => setDialog(false)}>×</button></div>
        <div className={css.modalBody}>
          {formError !== '' && <div className={css.error}>{formError}</div>}
          <div className={css.formGrid}>
            <label><span>名称（kebab-case）</span><input value={form.name} disabled={editing !== undefined} onChange={(event) => setForm({ ...form, name: event.target.value })} placeholder="quality-review" /></label>
            <label><span>显示名</span><input value={form.displayName} onChange={(event) => setForm({ ...form, displayName: event.target.value })} placeholder="质量评审助手" /></label>
          </div>
          <label><span>描述</span><textarea value={form.description} onChange={(event) => setForm({ ...form, description: event.target.value })} placeholder="给模型路由使用的简短描述" /></label>
          <label><span>使用场景</span><input value={form.whenToUse} onChange={(event) => setForm({ ...form, whenToUse: event.target.value })} placeholder="什么时候应该调用该 SKILL" /></label>
          <div className={css.formGrid}>
            <label><span>分类</span><input value={form.category} onChange={(event) => setForm({ ...form, category: event.target.value })} placeholder="质量 / 运维 / 办公" /></label>
            <label><span>可见范围</span><select value={form.visibility} onChange={(event) => setForm({ ...form, visibility: event.target.value as 'PRIVATE' | 'PUBLIC' })}><option value="PRIVATE">私有（仅自己）</option><option value="PUBLIC">公开（管理员审核）</option></select></label>
          </div>
          <label><span>SKILL.md 指令</span><textarea className={css.bodyInput} value={form.body} onChange={(event) => setForm({ ...form, body: event.target.value })} /></label>
          <label><span>变更说明（可选）</span><input value={form.changeNote} onChange={(event) => setForm({ ...form, changeNote: event.target.value })} placeholder="本次修改了什么" /></label>
        </div>
        <div className={css.modalFoot}><button className={css.secondary} onClick={() => setDialog(false)}>取消</button><button className={css.primary} disabled={saving} onClick={save}>{saving ? '保存中…' : '保存'}</button></div>
      </div>
    </div>}
    {importOpen && <div className={css.modalMask} onClick={() => setImportOpen(false)}>
      <div className={css.importModal} onClick={(event) => event.stopPropagation()}>
        <div className={css.modalHead}><h2>导入 SKILL</h2><button className={css.close} onClick={() => setImportOpen(false)}>×</button></div>
        <div className={css.modalBody}>
          {importError !== '' && <div className={css.error}>{importError}</div>}
          <div className={dragImport ? css.importDropActive : css.importDrop}
            onClick={() => importInput.current?.click()}
            onDragOver={(event) => { event.preventDefault(); setDragImport(true) }}
            onDragLeave={() => setDragImport(false)}
            onDrop={(event) => {
              event.preventDefault()
              setDragImport(false)
              const file = event.dataTransfer.files?.[0]
              if (file !== undefined) chooseImport(file)
            }}>
            <span className={css.importIcon}>↥</span>
            <b>拖拽 SKILL 包到这里</b>
            <small>或点击选择文件，支持 ZIP / SKILL.md</small>
          </div>
          {importFile !== undefined && <div className={css.selectedFile}>
            <span className={css.importIcon}>▤</span>
            <div><b>{importFile.name}</b><small>{(importFile.size / 1024).toFixed(0)} KB</small></div>
            <button type="button" onClick={() => setImportFile(undefined)}>移除</button>
          </div>}
          <div className={css.importFieldLabel}>导入为</div>
          <div className={css.visibilityOptions}>
            <button type="button" className={importVisibility === 'PRIVATE' ? css.visibilityActive : css.visibilityOption} onClick={() => setImportVisibility('PRIVATE')}><b>私有</b><small>仅自己可见，立即可用</small></button>
            <button type="button" className={importVisibility === 'PUBLIC' ? css.visibilityActive : css.visibilityOption} onClick={() => setImportVisibility('PUBLIC')}><b>公开</b><small>提交管理员审核</small></button>
          </div>
        </div>
        <div className={css.modalFoot}><button className={css.secondary} onClick={() => setImportOpen(false)}>取消</button><button className={css.primary} disabled={importing || importFile === undefined} onClick={runImport}>{importing ? '导入中…' : '开始导入'}</button></div>
      </div>
    </div>}
    <input ref={fileInput} type="file" hidden onChange={(event) => { const file = event.target.files?.[0]; if (file) upload(file); event.target.value = '' }} />
    <input ref={importInput} type="file" hidden accept=".zip,.md" onChange={(event) => { const file = event.target.files?.[0]; if (file) chooseImport(file); event.target.value = '' }} />
  </div>
}
