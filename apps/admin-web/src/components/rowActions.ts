/** One row-level action; `tone` picks the destructive or affirmative button color. */
export interface RowAction {
  key: string
  label: string
  tone?: 'default' | 'danger' | 'ok'
  disabled?: boolean
}
