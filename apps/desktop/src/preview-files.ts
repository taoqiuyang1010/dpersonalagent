/** Temp-directory housekeeping for document previews opened in the platform viewer. */
import { readdir, rm, stat } from 'node:fs/promises'
import { join } from 'node:path'

/** Prefix every preview temp file shares with the main process that creates it. */
export const PREVIEW_FILE_PREFIX = 'deepersonal-preview-'

/** How long a preview file may stay behind before a later launch removes it. */
const PREVIEW_LIFETIME_MS = 24 * 60 * 60 * 1000

/**
 * Remove one preview file once it has outlived its window.
 * @param path absolute file path
 * @param now current time in milliseconds
 * @returns whether the file was removed
 */
async function removeIfStale(path: string, now: number): Promise<boolean> {
  const info = await stat(path)
  if (!info.isFile() || now - info.mtimeMs < PREVIEW_LIFETIME_MS) return false
  await rm(path, { force: true })
  return true
}

/**
 * Remove preview files earlier launches left in the temp directory.
 * @param directory directory to scan, normally `tmpdir()`
 * @param now current time in milliseconds
 * @returns the number of files removed
 */
export async function prunePreviewFiles(directory: string, now: number): Promise<number> {
  let entries: string[]
  try {
    entries = await readdir(directory)
  } catch {
    // A missing or unreadable temp directory holds nothing to prune.
    return 0
  }
  let removed = 0
  for (const entry of entries) {
    if (!entry.startsWith(PREVIEW_FILE_PREFIX)) continue
    try {
      if (await removeIfStale(join(directory, entry), now)) removed += 1
    } catch {
      // A viewer that still owns its file keeps it; a later launch retries.
    }
  }
  return removed
}

/**
 * Build the temp path a preview writes before the platform viewer opens it.
 * @param directory directory to write into, normally `tmpdir()`
 * @param token token unique to this preview
 * @param name sanitized document name
 * @returns absolute preview path
 */
export function previewFilePath(directory: string, token: string, name: string): string {
  return join(directory, `${PREVIEW_FILE_PREFIX}${token}-${name}`)
}

/**
 * Reduce a document name to a single path segment a save dialog or temp path accepts.
 * @param value the requested file name
 * @returns the name without directory separators or reserved characters
 */
export function safePreviewName(value: string): string {
  const name = value.replace(/[\\/:*?"<>|]/gu, '_').replace(/^\.+/u, '').trim()
  return name === '' ? 'document' : name
}
