import { useEffect, useMemo, useRef, useState } from 'react'
import {
  IconChevronDownOutlineRegular, IconPlusOutlineRegular,
  SkillFormDialog, SkillImportDialog, SkillUrlDialog,
  type SkillFormLabels, type SkillFormValues, type SkillImportLabels, type SkillUrlLabels,
} from '@deepersonal/client-ui-primitives'
import css from './SkillPage.module.css'
import { EMPTY_SKILL_FORM, skillBridge, toBase64, type SkillDetail, type SkillSummary } from './skillModel.ts'

const FORM_LABELS: Omit<SkillFormLabels, 'title'> = {
  close: '关闭', name: '名称（kebab-case）', namePlaceholder: 'quality-review',
  displayName: '显示名', displayNamePlaceholder: '质量评审助手',
  description: '描述', descriptionPlaceholder: '给模型路由使用的简短描述',
  whenToUse: '使用场景', whenToUsePlaceholder: '什么时候应该调用该 SKILL',
  category: '分类', categoryPlaceholder: '质量 / 运维 / 办公',
  visibility: '可见范围', visibilityPrivate: '私有（仅自己）', visibilityPublic: '公开（管理员审核）',
  body: 'SKILL.md 指令', changeNote: '变更说明（可选）', changeNotePlaceholder: '本次修改了什么',
  cancel: '取消', save: '保存', saving: '保存中…',
}

const IMPORT_LABELS: SkillImportLabels = {
  title: '导入 SKILL', close: '关闭',
  dropTitle: '拖拽 SKILL 包到这里', dropHint: '或点击选择文件，支持 ZIP / SKILL.md',
  remove: '移除', kilobytes: 'KB', importedAs: '导入为',
  visibilityPrivate: '私有', visibilityPrivateHint: '仅自己可见，立即可用',
  visibilityPublic: '公开', visibilityPublicHint: '提交管理员审核',
  unsupported: '只支持 .zip 或 .md 文件',
  reviewCancel: '取消安装', reviewContinue: '继续安装',
  cancel: '取消', start: '开始导入', importing: '导入中…',
}

const URL_LABELS: SkillUrlLabels = {
  title: '从链接导入 SKILL', close: '关闭',
  url: 'SKILL 地址', urlPlaceholder: 'https://raw.githubusercontent.com/acme/skills/main/SKILL.md',
  choose: '选择要导入的 SKILL',
  hint: '支持 raw SKILL.md 或 ZIP 包地址；GitHub 仓库页会自动指向根目录的 SKILL.md。',
  importedAs: '导入为',
  visibilityPrivate: '私有', visibilityPrivateHint: '仅自己可见，立即可用',
  visibilityPublic: '公开', visibilityPublicHint: '提交管理员审核',
  unsupported: '请输入 http 或 https 链接',
  cancel: '取消', start: '拉取并导入', importing: '拉取中…',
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
  const [reviewComment, setReviewComment] = useState('')
  const [notice, setNotice] = useState('')
  const [menuOpen, setMenuOpen] = useState(false)
  const [importOpen, setImportOpen] = useState(false)
  const [urlOpen, setUrlOpen] = useState(false)
  const [urlError, setUrlError] = useState('')
  const [urlBusy, setUrlBusy] = useState(false)
  const [urlCandidates, setUrlCandidates] = useState<Array<{ path: string; name: string }>>([])
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const [importError, setImportError] = useState('')
  const [importing, setImporting] = useState(false)
  const [packageReview, setPackageReview] = useState<{ title: string; summary: string; risk: string; capabilities: string[] }>()
  const fileInput = useRef<HTMLInputElement>(null)
  const bridge = skillBridge()

  const load = async (): Promise<SkillSummary[]> => {
    if (bridge === undefined) { setError('当前客户端不支持 SKILL 管理'); setLoading(false); return [] }
    setLoading(true)
    setError('')
    let loaded: SkillSummary[] = []
    await bridge.list('all').then((value) => {
      loaded = Array.isArray(value) ? value as SkillSummary[] : []
      setItems(loaded)
    }).catch((reason: unknown) => {
      setError(reason instanceof Error ? reason.message : 'SKILL 加载失败')
    }).finally(() => { setLoading(false) })
    return loaded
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
  const openCreate = (): void => { setEditing(undefined); setDialog(true) }
  const openEdit = (): void => {
    if (detail === undefined) return
    setEditing(detail)
    setDialog(true)
  }
  const submitForm = (values: SkillFormValues): void => {
    if (bridge === undefined) return
    setSaving(true)
    setFormError('')
    const request = editing === undefined ? bridge.create(values) : bridge.update(editing.summary.id, values)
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
  const removeSkill = (skill: SkillSummary): void => {
    if (bridge === undefined) return
    if (!window.confirm(`确定删除 SKILL“${skill.displayName}”吗？删除后不可恢复。`)) return
    void bridge.remove(skill.id).then(async () => {
      const remaining = await load()
      setNotice(remaining.some(entry => entry.id === skill.id) ? '删除未生效：请确认你是否有删除该 SKILL 的权限' : 'SKILL 已删除')
      await bridge.sync().catch(() => undefined)
    }).catch((reason: unknown) => { setNotice(reason instanceof Error ? reason.message : '删除失败') })
  }
  const remove = (): void => {
    if (bridge === undefined || detail === undefined) return
    const target = detail.summary
    if (!window.confirm(`确定删除 SKILL“${target.displayName}”吗？删除后不可恢复。`)) return
    void bridge.remove(target.id).then(async () => {
      const remaining = await load()
      if (remaining.some(entry => entry.id === target.id)) {
        setNotice('删除未生效：请确认你是否有删除该 SKILL 的权限')
        return
      }
      setDetail(undefined)
      setNotice('SKILL 已删除')
      await bridge.sync().catch(() => undefined)
    }).catch((reason: unknown) => { setNotice(reason instanceof Error ? reason.message : '删除失败') })
  }

  const inspectFile = (file: File): void => {
    if (bridge === undefined) return
    setPackageReview(undefined)
    void file.arrayBuffer().then(async (buffer) => {
      const analysis = await bridge.inspect(file.name, toBase64(new Uint8Array(buffer))) as {
        title: string; summary: string; risk: string; capabilities: string[]
      }
      setPackageReview(analysis)
    }).catch(() => undefined)
  }

  const submitImport = (file: File, visibility: 'PRIVATE' | 'PUBLIC'): void => {
    if (bridge === undefined) return
    setImporting(true)
    setImportError('')
    void file.arrayBuffer().then(async (buffer) => {
      const created = await bridge.importFile(file.name, toBase64(new Uint8Array(buffer)), visibility) as SkillSummary
      setImportOpen(false)
      setNotice(`已导入 ${created.displayName}`)
      await bridge.sync().catch(() => undefined)
      load()
      openDetail(created.id)
    }).catch((reason: unknown) => {
      setImportError(reason instanceof Error ? reason.message : '导入失败')
    }).finally(() => { setImporting(false) })
  }

  const submitUrl = (url: string, visibility: 'PRIVATE' | 'PUBLIC', path?: string): void => {
    if (bridge === undefined) return
    setUrlBusy(true)
    setUrlError('')
    void (async () => {
      try {
        if (path === undefined) {
          const list = await bridge.candidates(url)
          if (list.length > 1) { setUrlCandidates(list); return }
        }
        const created = await bridge.importUrl(url, visibility, path) as SkillSummary
        setUrlOpen(false)
        setUrlCandidates([])
        setNotice(`已导入 ${created.displayName}`)
        await bridge.sync().catch(() => undefined)
        load()
        openDetail(created.id)
      } catch (reason) {
        setUrlError(reason instanceof Error ? reason.message : '拉取失败')
      } finally {
        setUrlBusy(false)
      }
    })()
  }

  return <div className={css.root}>
    {detail === undefined ? <div className={css.page}>
      <div className={css.head}>
        <div><h1>SKILL 管理</h1><p>把可复用的工作方法沉淀成 SKILL，供智能会话按需加载</p></div>
        <div className={css.createWrap}>
          <div className={css.createGroup}>
            <button className={`${css.primary} ${css.createPrimary}`} onClick={openCreate}><IconPlusOutlineRegular size={13} /><span>新建</span></button>
            <button className={css.primaryMore} aria-label="新建方式" aria-expanded={menuOpen} onClick={() => setMenuOpen(value => !value)}><IconChevronDownOutlineRegular size={12} /></button>
          </div>
          {menuOpen && <>
            <div className={css.menuBackdrop} onClick={() => setMenuOpen(false)} />
            <div className={css.createMenu}>
              <button onClick={() => { setMenuOpen(false); openCreate() }}>创建技能</button>
              <button onClick={() => { setMenuOpen(false); setImportError(''); setImportOpen(true) }}>导入技能</button>
              <button onClick={() => { setMenuOpen(false); setUrlError(''); setUrlCandidates([]); setUrlOpen(true) }}>远程链接</button>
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
            <td><button className={css.link} onClick={(event) => { event.stopPropagation(); openDetail(item.id) }}>查看</button>{item.canManage && <button className={css.linkDanger} onClick={(event) => { event.stopPropagation(); removeSkill(item) }}>删除</button>}</td>
          </tr>)}</tbody>
        </table>
        {loading && <div className={css.empty}>正在加载 SKILL…</div>}
        {!loading && filtered.length === 0 && <div className={css.empty}>没有匹配的 SKILL。</div>}
      </div>
    </div> : <>
      <div className={css.topbar}>
        <button type="button" className={css.back} onClick={() => setDetail(undefined)}>‹ 返回SKILL管理</button>
      </div>
      <div className={css.page}>
        <div className={css.head}>
          <div><h1>{detail.summary.displayName}</h1><p>{detail.summary.name} · {detail.summary.visibility === 'PRIVATE' ? '私有' : '公开'}</p></div>
        </div>
        <div className={css.detailBody}>
          <div className={css.detailChips}><span className={`${css.chip} ${statusClass(detail.summary)}`}>{statusLabel(detail.summary)}</span><span className={css.chip}>v{detail.editingVersion ?? 1}</span><span className={css.chip}>{detail.summary.category || '未分类'}</span></div>
          <p className={css.detailDesc}>{detail.summary.description}</p>
          {detail.summary.canManage && <div className={css.actions}><button className={css.secondary} onClick={openEdit}>编辑为新版本</button><button className={css.secondary} onClick={() => fileInput.current?.click()}>上传资源</button>{detail.summary.pendingVersion === null && detail.summary.status !== 'DISABLED' && <button className={css.secondary} onClick={disable}>停用</button>}<button className={css.danger} onClick={remove}>删除</button></div>}
          <h3>指令内容</h3><pre className={css.code}>{detail.body}</pre>
          <h3>资源文件</h3>
          {detail.resources.length === 0 ? <div className={css.muted}>暂无资源文件</div> : detail.resources.map(resource => <div className={css.resource} key={resource.id}><span>▤ {resource.fileName}</span><small>{(resource.sizeBytes / 1024).toFixed(0)} KB</small>{detail.summary.canManage && <button className={css.linkDanger} onClick={() => removeResource(resource.id)}>删除</button>}</div>)}
          <h3>版本</h3>
          {detail.versions.map(version => <div className={css.version} key={version.version}><b>v{version.version}</b><span className={css.chip}>{version.status}</span><span>{version.changeNote || '—'}</span><time>{formatDate(version.createdAt)}</time></div>)}
          {detail.summary.canReview && <div className={css.reviewBox}><h3>公开 SKILL 审核</h3><textarea value={reviewComment} onChange={(event) => setReviewComment(event.target.value)} placeholder="审核意见（驳回时必填）" /><div className={css.actions}><button className={css.secondary} onClick={() => review('REJECT')}>驳回</button><button className={css.primary} onClick={() => review('APPROVE')}>通过</button></div></div>}
        </div>
      </div>
    </>}

    {dialog && <SkillFormDialog
      open
      labels={{ ...FORM_LABELS, title: editing === undefined ? '新建 SKILL' : '编辑 SKILL' }}
      initial={editing === undefined ? EMPTY_SKILL_FORM : {
        name: editing.summary.name,
        displayName: editing.summary.displayName,
        description: editing.summary.description,
        whenToUse: editing.summary.whenToUse ?? '',
        category: editing.summary.category ?? '',
        visibility: editing.summary.visibility,
        body: editing.body,
        changeNote: '',
      }}
      lockName={editing !== undefined}
      error={formError}
      submitting={saving}
      onSubmit={submitForm}
      onClose={() => setDialog(false)}
    />}
    {importOpen && <SkillImportDialog
      open
      labels={IMPORT_LABELS}
      error={importError}
      submitting={importing}
      review={packageReview}
      onReview={inspectFile}
      onSubmit={submitImport}
      onEdit={() => { setImportError(''); setPackageReview(undefined) }}
      onClose={() => { setImportOpen(false); setImportError(''); setPackageReview(undefined) }}
    />}
    {urlOpen && <SkillUrlDialog
      open
      labels={URL_LABELS}
      error={urlError}
      submitting={urlBusy}
      candidates={urlCandidates}
      onSubmit={submitUrl}
      onEdit={() => { setUrlError(''); setUrlCandidates([]) }}
      onClose={() => { setUrlOpen(false); setUrlError(''); setUrlCandidates([]) }}
    />}
    <input ref={fileInput} type="file" hidden onChange={(event) => { const file = event.target.files?.[0]; if (file) upload(file); event.target.value = '' }} />
  </div>
}
