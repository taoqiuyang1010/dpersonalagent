/** Append-only log of client/server model-catalog traffic, for diagnosing an empty model list. */
import { appendFile, mkdir } from 'node:fs/promises'
import { join } from 'node:path'

/**
 * Append one line to the model-catalog log.
 * @param home the profile home directory
 * @param message what happened, with status codes and counts
 * @returns nothing; a write failure is reported on the console
 */
export async function logCatalog(home: string, message: string): Promise<void> {
  const directory = join(home, 'logs')
  const line = `[${new Date().toISOString()}] ${message}\n`
  try {
    await mkdir(directory, { recursive: true })
    await appendFile(join(directory, 'model-catalog.log'), line, 'utf8')
  } catch (error) {
    console.warn(`[model-catalog] log write failed: ${error instanceof Error ? error.message : String(error)}`)
  }
}
