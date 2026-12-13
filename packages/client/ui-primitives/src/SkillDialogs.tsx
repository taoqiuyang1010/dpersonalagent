import { useRef, useState } from 'react'
import { Button } from './Button.tsx'
import { Modal } from './Modal.tsx'
import css from './SkillDialogs.module.css'

/** Editable SKILL fields the create and edit forms submit. */
export interface SkillFormValues {
  name: string
  displayName: string
  description: string
  whenToUse: string
  category: string
  visibility: 'PRIVATE' | 'PUBLIC'
  body: string
  changeNote: string
}

/** Localized copy for {@link SkillFormDialog}. */
export interface SkillFormLabels {
  title: string
  close: string
  name: string
  namePlaceholder: string
  displayName: string
  displayNamePlaceholder: string
  description: string
  descriptionPlaceholder: string
  whenToUse: string
  whenToUsePlaceholder: string
  category: string
  categoryPlaceholder: string
  visibility: string
  visibilityPrivate: string
  visibilityPublic: string
  body: string
  changeNote: string
  changeNotePlaceholder: string
  cancel: string
  save: string
  saving: string
}

/** Localized copy for {@link SkillImportDialog}. */
export interface SkillImportLabels {
  title: string
  close: string
  dropTitle: string
  dropHint: string
  remove: string
  kilobytes: string
  importedAs: string
  visibilityPrivate: string
  visibilityPrivateHint: string
  visibilityPublic: string
  visibilityPublicHint: string
  unsupported: string
  reviewCancel: string
  reviewContinue: string
  cancel: string
  start: string
  importing: string
}

/** Localized copy for {@link SkillUrlDialog}. */
export interface SkillUrlLabels {
  title: string
  close: string
  url: string
  urlPlaceholder: string
  hint: string
  choose: string
  importedAs: string
  visibilityPrivate: string
  visibilityPrivateHint: string
  visibilityPublic: string
  visibilityPublicHint: string
  unsupported: string
  cancel: string
  start: string
  importing: string
}

/** A SKILL name is kebab-case so it can serve as the on-disk directory name. */
const NAME_PATTERN = /^[a-z][a-z0-9-]{1,63}$/

/** Whether the pasted address is an absolute http(s) URL. */
function isPublicUrl(value: string): boolean {
  try {
    const url = new URL(value.trim())
    return url.protocol === 'http:' || url.protocol === 'https:'
  } catch {
    return false
  }
}

/**
 * Render the SKILL create/edit form as a modal.
 * The dialog is presentational: the caller owns the bridge call, so the SKILL
 * page and the composer picker submit through their own request paths.
 * @param props.open whether the dialog shows; mount it per opening so `initial` applies.
 * @param props.labels localized copy for the dialog and its fields.
 * @param props.initial field values to start from.
 * @param props.lockName disables the name field while editing an existing SKILL.
 * @param props.error message reported by the previous submit, if any.
 * @param props.submitting disables both actions while the request runs.
 * @param props.onSubmit receives the edited values when the operator saves.
 * @param props.onClose closes the dialog without saving.
 * @returns the portaled dialog, or null while closed.
 */
export function SkillFormDialog({ open, labels, initial, lockName = false, error = '', submitting = false, onSubmit, onClose }: {
  open: boolean
  labels: SkillFormLabels
  initial: SkillFormValues
  lockName?: boolean
  error?: string
  submitting?: boolean
  onSubmit: (values: SkillFormValues) => void
  onClose: () => void
}) {
  const [values, setValues] = useState<SkillFormValues>(initial)
  const update = (patch: Partial<SkillFormValues>): void => { setValues(current => ({ ...current, ...patch })) }
  const ready = NAME_PATTERN.test(values.name.trim()) && values.displayName.trim() !== ''

  return <Modal
    open={open}
    onClose={onClose}
    title={labels.title}
    closeLabel={labels.close}
    footer={<>
      <Button variant="outline" onClick={onClose}>{labels.cancel}</Button>
      <Button variant="primary" disabled={!ready || submitting} onClick={() => onSubmit(values)}>{submitting ? labels.saving : labels.save}</Button>
    </>}
  >
    <div className={css.form}>
      {error !== '' && <p className={css.error} role="alert">{error}</p>}
      <div className={css.row}>
        <label className={css.field}><span>{labels.name}</span>
          <input className={css.control} value={values.name} disabled={lockName} placeholder={labels.namePlaceholder} onChange={event => update({ name: event.target.value })} />
        </label>
        <label className={css.field}><span>{labels.displayName}</span>
          <input className={css.control} value={values.displayName} placeholder={labels.displayNamePlaceholder} onChange={event => update({ displayName: event.target.value })} />
        </label>
      </div>
      <label className={css.field}><span>{labels.description}</span>
        <textarea className={`${css.control} ${css.textarea}`} value={values.description} placeholder={labels.descriptionPlaceholder} onChange={event => update({ description: event.target.value })} />
      </label>
      <label className={css.field}><span>{labels.whenToUse}</span>
        <input className={css.control} value={values.whenToUse} placeholder={labels.whenToUsePlaceholder} onChange={event => update({ whenToUse: event.target.value })} />
      </label>
      <div className={css.row}>
        <label className={css.field}><span>{labels.category}</span>
          <input className={css.control} value={values.category} placeholder={labels.categoryPlaceholder} onChange={event => update({ category: event.target.value })} />
        </label>
        <label className={css.field}><span>{labels.visibility}</span>
          <select className={css.control} value={values.visibility} onChange={event => update({ visibility: event.target.value === 'PUBLIC' ? 'PUBLIC' : 'PRIVATE' })}>
            <option value="PRIVATE">{labels.visibilityPrivate}</option>
            <option value="PUBLIC">{labels.visibilityPublic}</option>
          </select>
        </label>
      </div>
      <label className={css.field}><span>{labels.body}</span>
        <textarea className={`${css.control} ${css.bodyArea}`} value={values.body} onChange={event => update({ body: event.target.value })} />
      </label>
      <label className={css.field}><span>{labels.changeNote}</span>
        <input className={css.control} value={values.changeNote} placeholder={labels.changeNotePlaceholder} onChange={event => update({ changeNote: event.target.value })} />
      </label>
    </div>
  </Modal>
}

/**
 * Render the SKILL package import form as a modal.
 * The dialog owns file selection and visibility; the caller performs the upload.
 * @param props.open whether the dialog shows.
 * @param props.labels localized copy for the dialog and its choices.
 * @param props.error message reported by the previous import, if any.
 * @param props.submitting disables both actions while the upload runs.
 * @param props.review the pre-import capability review, shown above the file row.
 * @param props.onReview reports a chosen file so the caller can inspect it.
 * @param props.onSubmit receives the chosen file and visibility.
 * @param props.onClose closes the dialog without importing.
 * @returns the portaled dialog, or null while closed.
 */
export function SkillImportDialog({ open, labels, error = '', submitting = false, review, onReview, onSubmit, onEdit, onClose }: {
  open: boolean
  labels: SkillImportLabels
  error?: string
  submitting?: boolean
  review?: { title: string; summary: string; risk: string; capabilities: string[] } | undefined
  onReview?: ((file: File) => void) | undefined
  onSubmit: (file: File, visibility: 'PRIVATE' | 'PUBLIC') => void
  onEdit?: () => void
  onClose: () => void
}) {
  const [file, setFile] = useState<File>()
  const [visibility, setVisibility] = useState<'PRIVATE' | 'PUBLIC'>('PRIVATE')
  const [rejected, setRejected] = useState('')
  const [drag, setDrag] = useState(false)
  const picker = useRef<HTMLInputElement>(null)

  const choose = (picked: File): void => {
    onEdit?.()
    if (!/\.(zip|md)$/i.test(picked.name)) {
      setRejected(labels.unsupported)
      return
    }
    setRejected('')
    setFile(picked)
    onReview?.(picked)
  }
  const message = rejected !== '' ? rejected : error

  return <Modal
    open={open}
    onClose={onClose}
    title={labels.title}
    closeLabel={labels.close}
    footer={<>
      <Button variant="outline" onClick={onClose}>{review === undefined ? labels.cancel : labels.reviewCancel}</Button>
      <Button variant="primary" disabled={file === undefined || submitting} onClick={() => { if (file !== undefined) onSubmit(file, visibility) }}>{submitting ? labels.importing : (review === undefined ? labels.start : labels.reviewContinue)}</Button>
    </>}
  >
    <div className={css.form}>
      {message !== '' && <p className={css.error} role="alert">{message}</p>}
      <button
        type="button"
        className={drag ? `${css.drop} ${css.dropActive}` : css.drop}
        onClick={() => picker.current?.click()}
        onDragOver={(event) => { event.preventDefault(); setDrag(true) }}
        onDragLeave={() => setDrag(false)}
        onDrop={(event) => {
          event.preventDefault()
          setDrag(false)
          const dropped = event.dataTransfer.files?.[0]
          if (dropped !== undefined) choose(dropped)
        }}
      >
        <b>{labels.dropTitle}</b>
        <small>{labels.dropHint}</small>
      </button>
      {file !== undefined && <div className={css.selected}>
        <b>{file.name}</b>
        <small>{Math.round(file.size / 1024)} {labels.kilobytes}</small>
        <button type="button" onClick={() => { onEdit?.(); setFile(undefined) }}>{labels.remove}</button>
      </div>}
      {review !== undefined && <div className={css.review}>
        <div className={css.reviewHead}><b>{review.risk}</b><span>{review.title}</span></div>
        <p className={css.reviewSummary}>{review.summary}</p>
        <div className={css.reviewChips}>
          {review.capabilities.map(capability => <span key={capability} className={css.reviewChip}>{capability}</span>)}
        </div>
      </div>}
      <div className={css.field}><span>{labels.importedAs}</span>
        <div className={css.visibility}>
          <button type="button" className={visibility === 'PRIVATE' ? css.optionActive : css.option} onClick={() => setVisibility('PRIVATE')}>
            <b>{labels.visibilityPrivate}</b><small>{labels.visibilityPrivateHint}</small>
          </button>
          <button type="button" className={visibility === 'PUBLIC' ? css.optionActive : css.option} onClick={() => setVisibility('PUBLIC')}>
            <b>{labels.visibilityPublic}</b><small>{labels.visibilityPublicHint}</small>
          </button>
        </div>
      </div>
      <input ref={picker} type="file" hidden accept=".zip,.md" onChange={(event) => {
        const picked = event.target.files?.[0]
        if (picked !== undefined) choose(picked)
        event.target.value = ''
      }} />
    </div>
  </Modal>
}

/**
 * Render the SKILL remote-URL import form as a modal.
 * The platform fetches and parses the address; the dialog only collects it.
 * @param props.open whether the dialog shows.
 * @param props.labels localized copy for the dialog and its choices.
 * @param props.error message reported by the previous import, if any.
 * @param props.submitting disables both actions while the fetch runs.
 * @param props.candidates the SKILLs the address offers; the operator picks one before importing.
 * @param props.onSubmit receives the pasted URL, visibility, and the chosen path.
 * @param props.onClose closes the dialog without importing.
 * @returns the portaled dialog, or null while closed.
 */
export function SkillUrlDialog({ open, labels, error = '', submitting = false, candidates = [], onSubmit, onEdit, onClose }: {
  open: boolean
  labels: SkillUrlLabels
  error?: string
  submitting?: boolean
  candidates?: Array<{ path: string; name: string }>
  onSubmit: (url: string, visibility: 'PRIVATE' | 'PUBLIC', path?: string) => void
  onEdit?: () => void
  onClose: () => void
}) {
  const [url, setUrl] = useState('')
  const [visibility, setVisibility] = useState<'PRIVATE' | 'PUBLIC'>('PRIVATE')
  const [picked, setPicked] = useState<string>()
  const valid = isPublicUrl(url)
  const needsPick = candidates.length > 0 && picked === undefined

  return <Modal
    open={open}
    onClose={onClose}
    title={labels.title}
    closeLabel={labels.close}
    footer={<>
      <Button variant="outline" onClick={onClose}>{labels.cancel}</Button>
      <Button variant="primary" disabled={!valid || submitting || needsPick} onClick={() => onSubmit(url.trim(), visibility, picked)}>{submitting ? labels.importing : labels.start}</Button>
    </>}
  >
    <div className={css.form}>
      {error !== '' && <p className={css.error} role="alert">{error}</p>}
      {!valid && url.trim() !== '' && <p className={css.error} role="alert">{labels.unsupported}</p>}
      <label className={css.field}><span>{labels.url}</span>
        <input className={css.control} value={url} placeholder={labels.urlPlaceholder} onChange={event => { setUrl(event.target.value); setPicked(undefined); onEdit?.() }} />
      </label>
      <p className={css.hint}>{labels.hint}</p>
      {candidates.length > 0 && <div className={css.field}><span>{labels.choose}</span>
        <div className={css.candidates}>
          {candidates.map(candidate => <button
            key={candidate.path}
            type="button"
            aria-pressed={picked === candidate.path}
            className={picked === candidate.path ? css.optionActive : css.option}
            disabled={submitting}
            onClick={() => setPicked(candidate.path)}
          ><b>{candidate.name}</b><small>{candidate.path}</small></button>)}
        </div>
      </div>}
      <div className={css.field}><span>{labels.importedAs}</span>
        <div className={css.visibility}>
          <button type="button" className={visibility === 'PRIVATE' ? css.optionActive : css.option} onClick={() => setVisibility('PRIVATE')}>
            <b>{labels.visibilityPrivate}</b><small>{labels.visibilityPrivateHint}</small>
          </button>
          <button type="button" className={visibility === 'PUBLIC' ? css.optionActive : css.option} onClick={() => setVisibility('PUBLIC')}>
            <b>{labels.visibilityPublic}</b><small>{labels.visibilityPublicHint}</small>
          </button>
        </div>
      </div>
    </div>
  </Modal>
}
