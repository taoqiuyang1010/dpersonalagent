/** One column of a table header that the user may resize. */
export interface HeadColumn {
  /** Stable key; also the key a stored width is saved under. */
  key: string
  /** Header text; an empty label marks the trailing action column. */
  label: string
  /** Extra header class, such as `num` or `hide-sm`. */
  class?: string
  /** Smallest width a drag may leave, in pixels. */
  min?: number
}
