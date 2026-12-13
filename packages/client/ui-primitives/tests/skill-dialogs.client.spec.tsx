// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { SkillFormDialog, SkillImportDialog, SkillUrlDialog, type SkillFormLabels, type SkillFormValues, type SkillImportLabels, type SkillUrlLabels } from '@deepersonal/client-ui-primitives'

afterEach(cleanup)

const formLabels: SkillFormLabels = {
  title: '新建 SKILL',
  close: '关闭',
  name: '名称（kebab-case）',
  namePlaceholder: 'quality-review',
  displayName: '显示名',
  displayNamePlaceholder: '质量评审助手',
  description: '描述',
  descriptionPlaceholder: '给模型路由使用的简短描述',
  whenToUse: '使用场景',
  whenToUsePlaceholder: '什么时候应该调用该 SKILL',
  category: '分类',
  categoryPlaceholder: '质量 / 运维 / 办公',
  visibility: '可见范围',
  visibilityPrivate: '私有（仅自己）',
  visibilityPublic: '公开（管理员审核）',
  body: 'SKILL.md 指令',
  changeNote: '变更说明（可选）',
  changeNotePlaceholder: '本次修改了什么',
  cancel: '取消',
  save: '保存',
  saving: '保存中…',
}

const importLabels: SkillImportLabels = {
  title: '导入 SKILL',
  close: '关闭',
  dropTitle: '拖拽 SKILL 包到这里',
  dropHint: '或点击选择文件，支持 ZIP / SKILL.md',
  remove: '移除',
  kilobytes: 'KB',
  importedAs: '导入为',
  visibilityPrivate: '私有',
  visibilityPrivateHint: '仅自己可见，立即可用',
  visibilityPublic: '公开',
  visibilityPublicHint: '提交管理员审核',
  unsupported: '只支持 .zip 或 .md 文件',
  reviewCancel: '取消安装',
  reviewContinue: '继续安装',
  cancel: '取消',
  start: '开始导入',
  importing: '导入中…',
}

const initialValues: SkillFormValues = {
  name: 'quality-review',
  displayName: '质量评审助手',
  description: '',
  whenToUse: '',
  category: '',
  visibility: 'PRIVATE',
  body: '# 质量评审\n',
  changeNote: '',
}

/** Build a File the drop handlers and the hidden picker can both carry. */
function makeFile(name: string): File {
  return new File(['payload'], name, { type: 'application/octet-stream' })
}

describe('SkillFormDialog', () => {
  it('renders the localized fields with the initial values', () => {
    render(<SkillFormDialog open labels={formLabels} initial={initialValues} onSubmit={vi.fn()} onClose={vi.fn()} />)
    expect(screen.getByLabelText('名称（kebab-case）')).toHaveProperty('value', 'quality-review')
    expect(screen.getByLabelText('显示名')).toHaveProperty('value', '质量评审助手')
    expect(screen.getByLabelText('SKILL.md 指令')).toHaveProperty('value', '# 质量评审\n')
    expect(screen.getByRole('button', { name: '保存' })).toHaveProperty('disabled', false)
  })

  it('keeps save disabled until the name and display name are usable', () => {
    render(<SkillFormDialog open labels={formLabels} initial={{ ...initialValues, name: '', displayName: '' }} onSubmit={vi.fn()} onClose={vi.fn()} />)
    fireEvent.change(screen.getByLabelText('名称（kebab-case）'), { target: { value: 'Bad Name' } })
    fireEvent.change(screen.getByLabelText('显示名'), { target: { value: '助手' } })
    expect(screen.getByRole('button', { name: '保存' })).toHaveProperty('disabled', true)

    fireEvent.change(screen.getByLabelText('名称（kebab-case）'), { target: { value: 'quality-review' } })
    expect(screen.getByRole('button', { name: '保存' })).toHaveProperty('disabled', false)
  })

  it('submits the edited values', () => {
    const onSubmit = vi.fn()
    render(<SkillFormDialog open labels={formLabels} initial={initialValues} onSubmit={onSubmit} onClose={vi.fn()} />)
    fireEvent.change(screen.getByLabelText('描述'), { target: { value: '评审改动' } })
    fireEvent.change(screen.getByLabelText('可见范围'), { target: { value: 'PUBLIC' } })
    fireEvent.change(screen.getByLabelText('变更说明（可选）'), { target: { value: '首版' } })
    fireEvent.click(screen.getByRole('button', { name: '保存' }))
    expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({
      name: 'quality-review', description: '评审改动', visibility: 'PUBLIC', changeNote: '首版',
    }))
  })

  it('locks the name while editing an existing SKILL', () => {
    render(<SkillFormDialog open labels={formLabels} initial={initialValues} lockName onSubmit={vi.fn()} onClose={vi.fn()} />)
    expect(screen.getByLabelText('名称（kebab-case）')).toHaveProperty('disabled', true)
  })

  it('reports a running save and a previous error', () => {
    render(<SkillFormDialog open labels={formLabels} initial={initialValues} error="名称已被占用" submitting onSubmit={vi.fn()} onClose={vi.fn()} />)
    expect(screen.getByRole('alert')).toHaveProperty('textContent', '名称已被占用')
    expect(screen.getByRole('button', { name: '保存中…' })).toHaveProperty('disabled', true)
  })

  it('renders nothing while closed', () => {
    const { container } = render(<SkillFormDialog open={false} labels={formLabels} initial={initialValues} onSubmit={vi.fn()} onClose={vi.fn()} />)
    expect(container.innerHTML).toBe('')
  })
})

describe('SkillImportDialog', () => {
  it('starts disabled and enables once a supported file is picked', () => {
    const onSubmit = vi.fn()
    render(<SkillImportDialog open labels={importLabels} onSubmit={onSubmit} onClose={vi.fn()} />)
    expect(screen.getByRole('button', { name: '开始导入' })).toHaveProperty('disabled', true)

    fireEvent.change(document.querySelector('input[type="file"]') as HTMLInputElement, { target: { files: [makeFile('pack.zip')] } })
    expect(screen.getByText('pack.zip')).toBeTruthy()
    expect(screen.getByRole('button', { name: '开始导入' })).toHaveProperty('disabled', false)

    fireEvent.click(screen.getByRole('button', { name: '开始导入' }))
    expect(onSubmit).toHaveBeenCalledWith(expect.any(File), 'PRIVATE')
  })

  it('rejects an unsupported file and keeps the import disabled', () => {
    render(<SkillImportDialog open labels={importLabels} onSubmit={vi.fn()} onClose={vi.fn()} />)
    fireEvent.change(document.querySelector('input[type="file"]') as HTMLInputElement, { target: { files: [makeFile('notes.txt')] } })
    expect(screen.getByRole('alert')).toHaveProperty('textContent', '只支持 .zip 或 .md 文件')
    expect(screen.getByRole('button', { name: '开始导入' })).toHaveProperty('disabled', true)
  })

  it('accepts a dragged package and reports its size', () => {
    const onSubmit = vi.fn()
    render(<SkillImportDialog open labels={importLabels} onSubmit={onSubmit} onClose={vi.fn()} />)
    const drop = screen.getByText('拖拽 SKILL 包到这里').closest('button') as HTMLButtonElement
    fireEvent.dragOver(drop)
    fireEvent.drop(drop, { dataTransfer: { files: [makeFile('dragged.md')] } })
    expect(screen.getByText('dragged.md')).toBeTruthy()
    expect(screen.getByText('0 KB')).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: '开始导入' }))
    expect(onSubmit).toHaveBeenCalledWith(expect.any(File), 'PRIVATE')
  })

  it('ignores a drop that carries no file', () => {
    render(<SkillImportDialog open labels={importLabels} onSubmit={vi.fn()} onClose={vi.fn()} />)
    const drop = screen.getByText('拖拽 SKILL 包到这里').closest('button') as HTMLButtonElement
    fireEvent.dragLeave(drop)
    fireEvent.drop(drop, { dataTransfer: { files: [] } })
    expect(screen.getByRole('button', { name: '开始导入' })).toHaveProperty('disabled', true)
  })

  it('clears the chosen file', () => {
    render(<SkillImportDialog open labels={importLabels} onSubmit={vi.fn()} onClose={vi.fn()} />)
    fireEvent.change(document.querySelector('input[type="file"]') as HTMLInputElement, { target: { files: [makeFile('pack.zip')] } })
    fireEvent.click(screen.getByRole('button', { name: '移除' }))
    expect(screen.queryByText('pack.zip')).toBeNull()
    expect(screen.getByRole('button', { name: '开始导入' })).toHaveProperty('disabled', true)
  })

  it('imports as public when the operator chooses that option', () => {
    const onSubmit = vi.fn()
    render(<SkillImportDialog open labels={importLabels} onSubmit={onSubmit} onClose={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: /公开/ }))
    fireEvent.change(document.querySelector('input[type="file"]') as HTMLInputElement, { target: { files: [makeFile('pack.md')] } })
    fireEvent.click(screen.getByRole('button', { name: '开始导入' }))
    expect(onSubmit).toHaveBeenCalledWith(expect.any(File), 'PUBLIC')
  })

  it('reports a running import and a previous error', () => {
    render(<SkillImportDialog open labels={importLabels} error="导入失败" submitting onSubmit={vi.fn()} onClose={vi.fn()} />)
    expect(screen.getByRole('alert')).toHaveProperty('textContent', '导入失败')
    expect(screen.getByRole('button', { name: '导入中…' })).toHaveProperty('disabled', true)
  })

  it('closes from the cancel action', () => {
    const onClose = vi.fn()
    render(<SkillImportDialog open labels={importLabels} onSubmit={vi.fn()} onClose={onClose} />)
    fireEvent.click(screen.getByRole('button', { name: '取消' }))
    expect(onClose).toHaveBeenCalled()
  })
})

const urlLabels: SkillUrlLabels = {
  title: '从链接导入 SKILL',
  close: '关闭',
  url: 'SKILL 地址',
  urlPlaceholder: 'https://raw.githubusercontent.com/acme/skills/main/SKILL.md',
  hint: '支持 raw SKILL.md 或 ZIP 包地址；GitHub 仓库页会自动指向根目录的 SKILL.md。',
  choose: '选择要导入的 SKILL',
  importedAs: '导入为',
  visibilityPrivate: '私有',
  visibilityPrivateHint: '仅自己可见，立即可用',
  visibilityPublic: '公开',
  visibilityPublicHint: '提交管理员审核',
  unsupported: '请输入 http 或 https 链接',
  cancel: '取消',
  start: '拉取并导入',
  importing: '拉取中…',
}

describe('SkillUrlDialog', () => {
  it('keeps the import disabled until an http address is typed', () => {
    const onSubmit = vi.fn()
    render(<SkillUrlDialog open labels={urlLabels} onSubmit={onSubmit} onClose={vi.fn()} />)
    expect(screen.getByRole('button', { name: '拉取并导入' })).toHaveProperty('disabled', true)

    fireEvent.change(screen.getByLabelText('SKILL 地址'), { target: { value: 'not a url' } })
    expect(screen.getByRole('alert')).toHaveProperty('textContent', '请输入 http 或 https 链接')
    expect(screen.getByRole('button', { name: '拉取并导入' })).toHaveProperty('disabled', true)

    fireEvent.change(screen.getByLabelText('SKILL 地址'), { target: { value: 'https://raw.githubusercontent.com/acme/skills/main/SKILL.md' } })
    expect(screen.queryByRole('alert')).toBeNull()
    expect(screen.getByRole('button', { name: '拉取并导入' })).toHaveProperty('disabled', false)
  })

  it('submits the pasted address with the chosen visibility', () => {
    const onSubmit = vi.fn()
    render(<SkillUrlDialog open labels={urlLabels} onSubmit={onSubmit} onClose={vi.fn()} />)
    fireEvent.change(screen.getByLabelText('SKILL 地址'), { target: { value: ' https://github.com/acme/skills ' } })
    fireEvent.click(screen.getByRole('button', { name: /公开/ }))
    fireEvent.click(screen.getByRole('button', { name: '拉取并导入' }))
    expect(onSubmit).toHaveBeenCalledWith('https://github.com/acme/skills', 'PUBLIC', undefined)
  })

  it('rejects a non-http scheme', () => {
    render(<SkillUrlDialog open labels={urlLabels} onSubmit={vi.fn()} onClose={vi.fn()} />)
    fireEvent.change(screen.getByLabelText('SKILL 地址'), { target: { value: 'file:///tmp/SKILL.md' } })
    expect(screen.getByRole('alert')).toHaveProperty('textContent', '请输入 http 或 https 链接')
  })

  it('reports a running fetch and a previous error', () => {
    render(<SkillUrlDialog open labels={urlLabels} error="拉取失败：HTTP 404" submitting onSubmit={vi.fn()} onClose={vi.fn()} />)
    expect(screen.getByRole('alert')).toHaveProperty('textContent', '拉取失败：HTTP 404')
    expect(screen.getByRole('button', { name: '拉取中…' })).toHaveProperty('disabled', true)
  })


  it('imports the candidate the operator picked, only after confirming', () => {
    const onSubmit = vi.fn()
    render(<SkillUrlDialog
      open
      labels={urlLabels}
      candidates={[{ path: 'skills/docx/SKILL.md', name: 'docx' }, { path: 'skills/pdf/SKILL.md', name: 'pdf' }]}
      onSubmit={onSubmit}
      onClose={vi.fn()}
    />)
    fireEvent.change(screen.getByLabelText('SKILL 地址'), { target: { value: 'https://github.com/acme/skills' } })
    expect(screen.getByRole('button', { name: '拉取并导入' })).toHaveProperty('disabled', true)

    fireEvent.click(screen.getByRole('button', { name: /docx/ }))
    expect(onSubmit).not.toHaveBeenCalled()
    expect(screen.getByRole('button', { name: '拉取并导入' })).toHaveProperty('disabled', false)

    fireEvent.click(screen.getByRole('button', { name: '拉取并导入' }))
    expect(onSubmit).toHaveBeenCalledWith('https://github.com/acme/skills', 'PRIVATE', 'skills/docx/SKILL.md')
  })

  it('drops the selection when the address changes', () => {
    const onSubmit = vi.fn()
    render(<SkillUrlDialog
      open
      labels={urlLabels}
      candidates={[{ path: 'skills/docx/SKILL.md', name: 'docx' }]}
      onSubmit={onSubmit}
      onClose={vi.fn()}
    />)
    fireEvent.change(screen.getByLabelText('SKILL 地址'), { target: { value: 'https://github.com/acme/skills' } })
    fireEvent.click(screen.getByRole('button', { name: /docx/ }))
    fireEvent.change(screen.getByLabelText('SKILL 地址'), { target: { value: 'https://github.com/other/skills' } })
    expect(screen.getByRole('button', { name: '拉取并导入' })).toHaveProperty('disabled', true)
  })
  it('reports every edit so a stale failure can be dismissed', () => {
    const onEdit = vi.fn()
    render(<SkillUrlDialog open labels={urlLabels} error="拉取失败：HTTP 404" onEdit={onEdit} onSubmit={vi.fn()} onClose={vi.fn()} />)
    fireEvent.change(screen.getByLabelText('SKILL 地址'), { target: { value: 'https://' } })
    expect(onEdit).toHaveBeenCalled()
  })
})
