/** Types and bridge access shared by the SKILL page, its dialogs, and the composer picker. */

/** One SKILL as the list and picker receive it. */
export interface SkillSummary {
  id: string
  name: string
  displayName: string
  description: string
  whenToUse?: string
  category?: string
  visibility: 'PRIVATE' | 'PUBLIC'
  status: string
  currentVersion: number | null
  pendingVersion: number | null
  ownerId: string
  canManage: boolean
  canReview: boolean
  updatedAt: string
}

/** One SKILL version row. */
export interface SkillVersion { version: number; status: string; changeNote?: string; reviewComment?: string; createdAt: string; publishedAt?: string }

/** One resource file attached to a SKILL. */
export interface SkillResource { id: string; fileName: string; mimeType: string; sizeBytes: number }

/** One SKILL with its body, versions, and resources. */
export interface SkillDetail { summary: SkillSummary; editingVersion: number | null; body: string; versions: SkillVersion[]; resources: SkillResource[] }

/** Bridge the desktop preload exposes for SKILL management. */
export interface SkillApi {
  list(scope?: string): Promise<unknown>
  detail(id: string): Promise<unknown>
  create(input: unknown): Promise<unknown>
  update(id: string, input: unknown): Promise<unknown>
  disable(id: string): Promise<void>
  remove(id: string): Promise<void>
  upload(id: string, fileName: string, mimeType: string, bytes: string): Promise<unknown>
  importFile(fileName: string, bytes: string, visibility: string): Promise<unknown>
  importUrl(url: string, visibility: string, path?: string): Promise<unknown>
  candidates(url: string): Promise<Array<{ path: string; name: string }>>
  inspect(fileName: string, bytes: string): Promise<unknown>
  deleteResource(id: string, resourceId: string): Promise<void>
  review(id: string, decision: string, comment: string): Promise<unknown>
  sync(): Promise<unknown>
}

/** Editable SKILL fields the create and edit dialogs submit. */
export interface SkillFormState {
  name: string
  displayName: string
  description: string
  whenToUse: string
  category: string
  visibility: 'PRIVATE' | 'PUBLIC'
  body: string
  changeNote: string
}

/** A blank SKILL body, used by the create dialog and by page-level resets. */
export const EMPTY_SKILL_FORM: SkillFormState = {
  name: '', displayName: '', description: '', whenToUse: '', category: '',
  visibility: 'PRIVATE', body: '# 技能名称\n\n## 目标\n\n## 使用步骤\n\n## 输出格式\n', changeNote: '',
}

/** Read the SKILL bridge from the desktop preload. */
export function skillBridge(): SkillApi | undefined {
  return (globalThis as { deepersonalDesktop?: { skills?: SkillApi } }).deepersonalDesktop?.skills
}

/**
 * Encode bytes the way the import and upload channels expect them.
 * @param bytes raw file bytes
 * @returns the base64 payload the bridge decodes
 */
export function toBase64(bytes: Uint8Array): string {
  let binary = ''
  for (const byte of bytes) binary += String.fromCharCode(byte)
  return btoa(binary)
}

/**
 * Turn a picked file into the base64 payload the import endpoint accepts.
 * @param file the picked SKILL package
 * @returns the base64 payload
 */
export async function filePayload(file: File): Promise<string> {
  return toBase64(new Uint8Array(await file.arrayBuffer()))
}
