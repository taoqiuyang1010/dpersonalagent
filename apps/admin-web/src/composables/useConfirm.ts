import { reactive } from 'vue'

/** Copy and intent for one confirmation dialog. */
export interface ConfirmOptions {
  title: string
  message: string
  confirmLabel?: string
  tone?: 'danger' | 'default'
}

/** Shared state read by the single mounted `ConfirmDialog`. */
export interface ConfirmState {
  open: boolean
  title: string
  message: string
  confirmLabel: string
  tone: 'danger' | 'default'
  resolve: ((value: boolean) => void) | null
}

const state = reactive<ConfirmState>({
  open: false,
  title: '',
  message: '',
  confirmLabel: '确认',
  tone: 'danger',
  resolve: null,
})

export const confirmState: ConfirmState = state

/**
 * Ask the user to confirm a destructive action.
 * @param options - Dialog title, message, and button wording.
 * @returns `true` when the user confirms, `false` when cancelled or dismissed.
 */
export function askConfirm(options: ConfirmOptions): Promise<boolean> {
  state.resolve?.(false)
  state.title = options.title
  state.message = options.message
  state.confirmLabel = options.confirmLabel ?? '确认'
  state.tone = options.tone ?? 'danger'
  state.open = true
  return new Promise<boolean>((resolve) => {
    state.resolve = resolve
  })
}

/**
 * Close the dialog and settle the pending request exactly once.
 * @param value - The user's answer.
 */
export function settleConfirm(value: boolean): void {
  if (state.resolve === null) return
  const resolve = state.resolve
  state.resolve = null
  state.open = false
  resolve(value)
}
