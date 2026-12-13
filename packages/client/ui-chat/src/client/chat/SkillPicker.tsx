import { useEffect, useRef, useState } from 'react'
import type { CSSProperties } from 'react'
import {
  SkillFormDialog, SkillImportDialog, SkillUrlDialog,
  type SkillFormLabels, type SkillFormValues, type SkillImportLabels, type SkillUrlLabels,
} from '@deepersonal/client-ui-primitives'

const FORM_LABELS: SkillFormLabels = {
  title: '新建 SKILL',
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

const EMPTY_FORM: SkillFormValues = {
  name: '', displayName: '', description: '', whenToUse: '', category: '',
  visibility: 'PRIVATE', body: '# 技能名称\n\n## 目标\n\n## 使用步骤\n\n## 输出格式\n', changeNote: '',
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

interface SkillSummary {
  id: string
  name: string
  displayName: string
  description: string
  visibility: 'PRIVATE' | 'PUBLIC'
  status: string
  pendingVersion: number | null
}

interface SkillApi {
  list(scope?: string): Promise<unknown>
  create(input: unknown): Promise<unknown>
  importFile(fileName: string, bytes: string, visibility: string): Promise<unknown>
  importUrl(url: string, visibility: string, path?: string): Promise<unknown>
  candidates(url: string): Promise<Array<{ path: string; name: string }>>
  inspect(fileName: string, bytes: string): Promise<unknown>
}

/** Approved skills the signed-in account may use, as the picker lists them. */
function selectable(summaries: SkillSummary[]): SkillSummary[] {
  return summaries.filter(skill => skill.status === 'PUBLISHED' && skill.pendingVersion === null)
}

/** Read the skills bridge the desktop preload exposes to the app renderer. */
function api(): SkillApi | undefined {
  return (globalThis as { deepersonalDesktop?: { skills?: SkillApi } }).deepersonalDesktop?.skills
}

/** Read a picked file as the base64 payload the import endpoint accepts. */
async function filePayload(file: File): Promise<string> {
  const buffer = new Uint8Array(await file.arrayBuffer())
  let binary = ''
  for (const byte of buffer) binary += String.fromCharCode(byte)
  return btoa(binary)
}

const pill: CSSProperties = {
  display: 'inline-flex', alignItems: 'center', gap: 6, border: '1px solid #d8e3f2',
  borderRadius: 16, padding: '5px 10px', background: '#f5f7fa', color: '#667085',
  fontSize: 12, cursor: 'pointer', whiteSpace: 'nowrap',
}

/**
 * Composer pill beside the knowledge switch. It lists approved skills the
 * account can use and opens the shared SKILL dialogs from ui-primitives, so the
 * SKILL page and this picker submit through one form.
 */
export function SkillPicker() {
  const [open, setOpen] = useState(false)
  const [creating, setCreating] = useState(false)
  const [skills, setSkills] = useState<SkillSummary[]>([])
  const [error, setError] = useState('')
  const [dialog, setDialog] = useState<'create' | 'import' | 'url' | null>(null)
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const [importError, setImportError] = useState('')
  const [importing, setImporting] = useState(false)
  const [packageReview, setPackageReview] = useState<{ title: string; summary: string; risk: string; capabilities: string[] }>()
  const [urlError, setUrlError] = useState('')
  const [urlBusy, setUrlBusy] = useState(false)
  const [urlCandidates, setUrlCandidates] = useState<Array<{ path: string; name: string }>>([])
  const host = useRef<HTMLDivElement>(null)
  const [selected, setSelected] = useState<string[]>([])

  const load = (): void => {
    const bridge = api()
    if (bridge === undefined) { setError('当前客户端不支持 SKILL'); return }
    void bridge.list().then((value) => {
      const loaded = selectable(Array.isArray(value) ? value as SkillSummary[] : [])
      setSkills(loaded)
      setError('')
      // A skill selected earlier may since have been deleted or disabled; drop
      // those ids so the pill counts only skills the account can still use.
      setSelected(current => current.filter(id => loaded.some(skill => skill.id === id)))
    }).catch((reason: unknown) => {
      setError(reason instanceof Error ? reason.message : 'SKILL 加载失败')
    })
  }

  useEffect(() => {
    load()
  }, [])

  useEffect(() => {
    if (!open) return
    load()
    const close = (event: MouseEvent): void => {
      if (host.current !== null && !host.current.contains(event.target as Node)) setOpen(false)
    }
    document.addEventListener('mousedown', close)
    return () => { document.removeEventListener('mousedown', close) }
  }, [open])

  const remember = (ids: string[]): void => {
    setSelected(ids)
  }

  const submitForm = (values: SkillFormValues): void => {
    const bridge = api()
    if (bridge === undefined) return
    setSaving(true)
    setFormError('')
    void bridge.create(values).then(() => {
      setDialog(null)
      load()
    }).catch((reason: unknown) => {
      setFormError(reason instanceof Error ? reason.message : '创建 SKILL 失败')
    }).finally(() => { setSaving(false) })
  }

  const inspectFile = (file: File): void => {
    const bridge = api()
    if (bridge === undefined) return
    setPackageReview(undefined)
    void file.arrayBuffer().then(async (buffer) => {
      const binary = String.fromCharCode(...new Uint8Array(buffer))
      const analysis = await bridge.inspect(file.name, btoa(binary)) as {
        title: string; summary: string; risk: string; capabilities: string[]
      }
      setPackageReview(analysis)
    }).catch(() => undefined)
  }

  const submitImport = (file: File, visibility: 'PRIVATE' | 'PUBLIC'): void => {
    const bridge = api()
    if (bridge === undefined) return
    setImporting(true)
    setImportError('')
    void filePayload(file).then(bytes => bridge.importFile(file.name, bytes, visibility)).then(() => {
      setDialog(null)
      load()
    }).catch((reason: unknown) => {
      setImportError(reason instanceof Error ? reason.message : '导入 SKILL 失败')
    }).finally(() => { setImporting(false) })
  }

  const submitUrl = (url: string, visibility: 'PRIVATE' | 'PUBLIC', path?: string): void => {
    const bridge = api()
    if (bridge === undefined) return
    setUrlBusy(true)
    setUrlError('')
    void (async () => {
      try {
        if (path === undefined) {
          const list = await bridge.candidates(url)
          if (list.length > 1) { setUrlCandidates(list); return }
        }
        await bridge.importUrl(url, visibility, path)
        setDialog(null)
        setUrlCandidates([])
        load()
      } catch (reason) {
        setUrlError(reason instanceof Error ? reason.message : '拉取失败')
      } finally {
        setUrlBusy(false)
      }
    })()
  }

  return <div ref={host} style={{ position: 'relative', display: 'inline-flex' }}>
    <button type="button" aria-expanded={open} onClick={() => setOpen(value => !value)} style={pill}>
      <span style={{ width: 8, height: 8, borderRadius: '50%', background: selected.length > 0 ? '#1677ff' : '#98a2b3' }} />
      SKILL{selected.length > 0 ? ` ${selected.length}` : ''}
    </button>
    {open && <div style={{
      position: 'absolute', bottom: 'calc(100% + 8px)', left: 0, zIndex: 20, width: 340,
      background: '#fff', border: '1px solid #e6ebf2', borderRadius: 10, boxShadow: '0 12px 32px rgba(16,24,40,.12)',
      padding: 6, maxHeight: 380, overflow: 'auto',
    }}>
      <button type="button" onClick={() => setCreating(value => !value)} style={{
        display: 'flex', alignItems: 'center', justifyContent: 'space-between', width: '100%',
        border: 0, background: 'transparent', padding: '8px 10px', borderRadius: 8,
        color: '#175cd3', fontSize: 13, cursor: 'pointer',
      }}>新建SKILL<span aria-hidden="true">{creating ? '▴' : '▾'}</span></button>
      {creating && <div style={{ display: 'flex', gap: 8, padding: '2px 8px 8px' }}>
        <button type="button" onClick={() => { setOpen(false); setCreating(false); setDialog('create') }} style={{ ...pill, background: '#eef6ff', color: '#175cd3' }}>创建技能</button>
        <button type="button" onClick={() => { setOpen(false); setCreating(false); setImportError(''); setDialog('import') }} style={pill}>导入技能</button>
        <button type="button" onClick={() => { setOpen(false); setCreating(false); setUrlError(''); setUrlCandidates([]); setDialog('url') }} style={pill}>远程链接</button>
      </div>}
      <div style={{ borderTop: '1px solid #f1f4f8', margin: '2px 0 4px' }} />
      {error !== '' && <div style={{ padding: '8px 10px', color: '#b42318', fontSize: 12 }}>{error}</div>}
      {error === '' && skills.length === 0 && <div style={{ padding: 10, color: '#98a2b3', fontSize: 12 }}>暂无可用的 SKILL</div>}
      {skills.map(skill => <button
        key={skill.id}
        type="button"
        onClick={() => remember(selected.includes(skill.id) ? selected.filter(id => id !== skill.id) : [...selected, skill.id])}
        style={{
          display: 'flex', alignItems: 'center', gap: 8, width: '100%', textAlign: 'left',
          border: 0, background: 'transparent', padding: '8px 10px', borderRadius: 8,
          color: '#1f2937', fontSize: 13, cursor: 'pointer',
        }}
      >
        <span aria-hidden="true" style={{ color: selected.includes(skill.id) ? '#1677ff' : '#cbd5e1' }}>✓</span>
        <span style={{ display: 'flex', flexDirection: 'column', minWidth: 0 }}>
          <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{skill.displayName}</span>
          <span style={{ color: '#98a2b3', fontSize: 11, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{skill.description || skill.name}</span>
        </span>
      </button>)}
    </div>}
    {dialog === 'create' && <SkillFormDialog
      open
      labels={FORM_LABELS}
      initial={EMPTY_FORM}
      error={formError}
      submitting={saving}
      onSubmit={submitForm}
      onClose={() => setDialog(null)}
    />}
    {dialog === 'import' && <SkillImportDialog
      open
      labels={IMPORT_LABELS}
      error={importError}
      submitting={importing}
      review={packageReview}
      onReview={inspectFile}
      onSubmit={submitImport}
      onEdit={() => { setImportError(''); setPackageReview(undefined) }}
      onClose={() => { setDialog(null); setImportError(''); setPackageReview(undefined) }}
    />}
    {dialog === 'url' && <SkillUrlDialog
      open
      labels={URL_LABELS}
      error={urlError}
      submitting={urlBusy}
      candidates={urlCandidates}
      onSubmit={submitUrl}
      onEdit={() => { setUrlError(''); setUrlCandidates([]) }}
      onClose={() => { setDialog(null); setUrlError(''); setUrlCandidates([]) }}
    />}
  </div>
}
