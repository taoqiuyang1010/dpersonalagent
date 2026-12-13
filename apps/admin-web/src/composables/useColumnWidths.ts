import { reactive } from 'vue'

/** One table column the user may resize. */
export interface ResizableColumn {
  /** Stable column key used by the table and by persisted widths. */
  key: string
  /** Smallest width a drag may leave, in pixels. */
  min?: number
}

/** Column widths for one table, persisted across visits. */
export interface ColumnWidths {
  /** Current pixel width per column key. */
  widths: Record<string, number>
  /** @param key column key @returns a style binding for the header cell, or undefined while unsized */
  widthOf(key: string): { width: string } | undefined
  /** @param key column key @param event pointerdown on the handle */
  startResize(key: string, event: PointerEvent): void
  /** @param key column key @param delta pixels to add, for keyboard resizing */
  nudge(key: string, delta: number): void
  /** Forget every stored width and return to the layout defaults. */
  reset(): void
}

/** Smallest width any column keeps, so a handle can always be grabbed again. */
const FLOOR_PX = 72

/**
 * Read stored widths, ignoring a missing, unreadable, or malformed record.
 * @param storageKey localStorage key for this table
 * @returns the valid pixel widths the last visit stored
 */
function readStored(storageKey: string): Record<string, number> {
  try {
    const raw = localStorage.getItem(storageKey)
    if (raw === null) return {}
    const parsed: unknown = JSON.parse(raw)
    if (typeof parsed !== 'object' || parsed === null) return {}
    const widths: Record<string, number> = {}
    for (const [key, value] of Object.entries(parsed as Record<string, unknown>)) {
      if (typeof value === 'number' && Number.isFinite(value) && value > 0) widths[key] = value
    }
    return widths
  } catch {
    // Private browsing, a blocked store, or a corrupt record leaves the defaults.
    return {}
  }
}

/**
 * Track user-chosen column widths for one table.
 * @param storageKey localStorage key that keeps this table's widths
 * @param columns the resizable columns and their floors
 * @returns width state plus the resize handlers a table header calls
 */
export function useColumnWidths(storageKey: string, columns: readonly ResizableColumn[]): ColumnWidths {
  const floors = new Map(columns.map(column => [column.key, column.min ?? FLOOR_PX]))
  const widths = reactive<Record<string, number>>(readStored(storageKey))

  function persist(): void {
    try {
      localStorage.setItem(storageKey, JSON.stringify(widths))
    } catch {
      // A blocked or full store keeps the widths for this visit only.
    }
  }

  function apply(key: string, value: number): void {
    widths[key] = Math.max(floors.get(key) ?? FLOOR_PX, Math.round(value))
  }

  function widthOf(key: string): { width: string } | undefined {
    const width = widths[key]
    return width === undefined ? undefined : { width: `${width}px` }
  }

  function startResize(key: string, event: PointerEvent): void {
    const startX = event.clientX
    const handle = event.currentTarget as HTMLElement | null
    const startWidth = widths[key] ?? handle?.parentElement?.getBoundingClientRect().width ?? 120
    const move = (moveEvent: PointerEvent): void => { apply(key, startWidth + moveEvent.clientX - startX) }
    const finish = (): void => {
      window.removeEventListener('pointermove', move)
      window.removeEventListener('pointercancel', finish)
      window.removeEventListener('pointerup', finish)
      persist()
    }
    window.addEventListener('pointermove', move)
    window.addEventListener('pointercancel', finish)
    window.addEventListener('pointerup', finish)
  }

  function nudge(key: string, delta: number): void {
    apply(key, (widths[key] ?? 120) + delta)
    persist()
  }

  function reset(): void {
    for (const key of Object.keys(widths)) delete widths[key]
    persist()
  }

  return { widths, widthOf, startResize, nudge, reset }
}
