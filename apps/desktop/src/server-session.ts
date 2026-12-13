/** Desktop session backed by the Deepersonal server's username/password login. */

import { net, safeStorage } from 'electron'
import { existsSync, readFileSync, unlinkSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { fetchSkillSource, listSkillCandidates, parseSkillMarkdown } from './skill-source.ts'
import { zipSkillPackage } from './skill-package.ts'

/** Outcome returned to the welcome renderer without exposing server diagnostics. */
export type ServerLoginResult = { readonly ok: true } | { readonly ok: false; readonly message: string }

/** One model entry returned by the server catalog. */
export interface ServerCatalogModel {
  readonly id: string
  readonly providerName?: string
  readonly displayName: string
  readonly contextWindow: number
  readonly maxOutputTokens: number
  readonly capabilities?: readonly string[]
}

/** Cached server model catalog. */
export interface ServerCatalog {
  readonly version: string
  readonly fetchedAt: number
  readonly models: readonly ServerCatalogModel[]
}

/** Signed-in server user shown by the desktop account menu. */
export interface ServerProfile {
  readonly id: string
  readonly login: string
  readonly displayName: string
  readonly orgId?: string
}

/** One remembered username on the login screen. */
export interface LoginHistoryEntry {
  readonly id: string
  readonly login: string
  readonly displayName: string
  readonly lastLoginAt: number
}

interface StoredSession {
  readonly accessToken: string
  readonly refreshToken: string
  /** Unix epoch milliseconds at which the access token expires. */
  readonly expiresAt: number
}

interface TokenPair {
  readonly accessToken: string
  readonly refreshToken: string
  readonly tokenType?: string
  readonly expiresIn?: number
}

function isTokenPair(value: unknown): value is TokenPair {
  if (typeof value !== 'object' || value === null) return false
  const record = value as Record<string, unknown>
  return typeof record.accessToken === 'string' && record.accessToken !== ''
    && typeof record.refreshToken === 'string' && record.refreshToken !== ''
}

async function problemMessage(response: Response): Promise<string> {
  const status = String(response.status)
  const conflict = response.status === 409
    ? '同名 SKILL 已存在：请换一个名称，或先删除已有条目'
    : `服务端请求失败（${status}）`
  const detail = await responseDetail(response)
  if (conflict !== '' && response.status === 409) {
    return detail === '' ? conflict : `同名 SKILL 已存在：${detail}`
  }
  if (detail === '') return `服务端请求失败（${status}）`
  const friendly = /^[A-Za-z]/.test(detail) ? `服务端请求失败（${status}）：${detail}` : detail
  return friendly
}

/**
 * Read the most specific message a failed response carries.
 * @param response the failed response
 * @returns the JSON detail, message, title, or error field, else the trimmed body
 */
async function responseDetail(response: Response): Promise<string> {
  try {
    const text = (await response.text()).trim()
    if (text === '') return ''
    try {
      const value: unknown = JSON.parse(text)
      if (typeof value === 'object' && value !== null) {
        const record = value as Record<string, unknown>
        for (const key of ['detail', 'message', 'title', 'error']) {
          const candidate = record[key]
          if (typeof candidate === 'string' && candidate !== '' && candidate !== 'Conflict') return candidate
        }
        return JSON.stringify(record).slice(0, 300)
      }
    } catch {
      // Not JSON: report the body text itself below.
    }
    return text.slice(0, 300)
  } catch {
    return ''
  }
}

/**
 * Read the file name a download response declares.
 * @param disposition the response's `content-disposition` header
 * @returns the decoded name, or null when the header names none
 */
function downloadFileName(disposition: string | null): string | null {
  if (disposition === null) return null
  const encoded = /filename\*=(?:UTF-8'')?([^;]+)/i.exec(disposition)?.[1]
  const plain = /filename="?([^";]+)"?/i.exec(disposition)?.[1]
  const value = encoded ?? plain
  if (value === undefined) return null
  try {
    return decodeURIComponent(value.trim())
  } catch {
    return value.trim()
  }
}

/**
 * Own the signed-in server session for the desktop shell.
 *
 * The refresh token is encrypted with the OS credential store when available.
 * Access tokens stay in memory and are never exposed to the welcome renderer.
 */
export class DesktopServerSession {
  private session: StoredSession | undefined
  private readonly file: string
  private readonly catalogFile: string
  private readonly profileFile: string
  private readonly historyFile: string
  private readonly baseUrl: string
  private profileCache: ServerProfile | undefined

  constructor(userData: string, environment: NodeJS.ProcessEnv = process.env) {
    this.file = join(userData, 'server-session.bin')
    this.catalogFile = join(userData, 'server-model-cache.json')
    this.profileFile = join(userData, 'server-profile.json')
    this.historyFile = join(userData, 'login-history.json')
    this.baseUrl = (environment.DEEPERSONAL_SERVER_URL ?? 'http://127.0.0.1:8080').replace(/\/+$/u, '')
    this.session = this.read()
  }

  /** @returns the cached profile without requiring a live access token. */
  cachedProfile(): ServerProfile | undefined {
    if (this.profileCache !== undefined) return this.profileCache
    if (!existsSync(this.profileFile)) return undefined
    try {
      const value: unknown = JSON.parse(readFileSync(this.profileFile, 'utf8'))
      if (typeof value !== 'object' || value === null) return undefined
      const record = value as Record<string, unknown>
      if (typeof record.id !== 'string' || typeof record.login !== 'string' || typeof record.displayName !== 'string') return undefined
      const profile: ServerProfile = { id: record.id, login: record.login, displayName: record.displayName }
      this.profileCache = profile
      return profile
    } catch {
      return undefined
    }
  }

  /** @returns remembered accounts, newest first. */
  history(): LoginHistoryEntry[] {
    if (!existsSync(this.historyFile)) return []
    try {
      const value: unknown = JSON.parse(readFileSync(this.historyFile, 'utf8'))
      if (!Array.isArray(value)) return []
      return value.filter((entry): entry is LoginHistoryEntry => {
        if (typeof entry !== 'object' || entry === null) return false
        const row = entry as Record<string, unknown>
        return typeof row.id === 'string' && typeof row.login === 'string'
          && typeof row.displayName === 'string' && typeof row.lastLoginAt === 'number'
      }).slice(0, 8)
    } catch {
      return []
    }
  }

  /** Remember a successful account without storing its password. */
  remember(profile: ServerProfile): void {
    const entry: LoginHistoryEntry = {
      id: profile.id,
      login: profile.login,
      displayName: profile.displayName,
      lastLoginAt: Date.now(),
    }
    const next = [entry, ...this.history().filter(item => item.id !== profile.id)].slice(0, 8)
    try { writeFileSync(this.historyFile, `${JSON.stringify(next)}\n`) } catch { /* history is best effort */ }
  }

  /** @returns the configured server origin without a trailing slash. */
  get serverUrl(): string {
    return this.baseUrl
  }

  /** @returns the current access token, or undefined when signed out. */
  accessToken(): string | undefined {
    return this.session?.accessToken
  }

  /**
   * Call the authenticated knowledge API.
   * @param method HTTP method
   * @param path absolute API path beginning with `/`
   * @param body optional JSON body
   * @returns decoded JSON or undefined for an empty response
   */
  async knowledgeJson(method: string, path: string, body?: unknown): Promise<unknown> {
    if (!(await this.ensureAccess()) || this.session === undefined) throw new Error('未登录')
    const response = await fetch(`${this.baseUrl}${path}`, {
      method,
      headers: {
        authorization: `Bearer ${this.session.accessToken}`,
        ...(body === undefined ? {} : { 'content-type': 'application/json' }),
      },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    })
    if (!response.ok) {
      const message = await problemMessage(response)
      console.warn(`[knowledge-json] ${method} ${path} -> ${response.status} ${message}`)
      throw new Error(message)
    }
    if (response.status === 204) return undefined
    const text = (await response.text()).trim()
    if (text === '') return undefined
    return JSON.parse(text)
  }

  /**
   * Download one knowledge document's original file.
   * @param baseId knowledge base id
   * @param documentId document id
   * @returns file bytes with the server-reported media type and file name
   */
  async knowledgeDownload(baseId: string, documentId: string): Promise<{ bytes: Uint8Array; contentType: string; fileName: string | null }> {
    if (!(await this.ensureAccess()) || this.session === undefined) throw new Error('未登录')
    const response = await fetch(`${this.baseUrl}/api/v1/knowledge/bases/${encodeURIComponent(baseId)}/documents/${encodeURIComponent(documentId)}/download`, {
      headers: { authorization: `Bearer ${this.session.accessToken}` },
    })
    if (!response.ok) throw new Error(await problemMessage(response))
    return {
      bytes: new Uint8Array(await response.arrayBuffer()),
      contentType: response.headers.get('content-type') ?? 'application/octet-stream',
      fileName: downloadFileName(response.headers.get('content-disposition')),
    }
  }

  /**
   * Upload one document to a knowledge base.
   * @param baseId knowledge base id
   * @param fileName original file name
   * @param mimeType file MIME type
   * @param bytes file bytes
   * @returns decoded JSON document
   */
  async knowledgeUpload(baseId: string, fileName: string, mimeType: string, bytes: Uint8Array): Promise<unknown> {
    if (!(await this.ensureAccess()) || this.session === undefined) throw new Error('未登录')
    const form = new FormData()
    const copy = new Uint8Array(bytes.byteLength)
    copy.set(bytes)
    form.append('file', new Blob([copy.buffer as ArrayBuffer], { type: mimeType || 'application/octet-stream' }), fileName)
    const response = await fetch(`${this.baseUrl}/api/v1/knowledge/bases/${encodeURIComponent(baseId)}/documents`, {
      method: 'POST',
      headers: { authorization: `Bearer ${this.session.accessToken}` },
      body: form,
    })
    if (!response.ok) throw new Error(await problemMessage(response))
    return response.json()
  }

  /**
   * Uploads one SKILL resource through the signed-in server session.
   *
   * @param skillId SKILL id
   * @param fileName resource file name
   * @param mimeType resource media type
   * @param bytes resource bytes
   * @returns the stored resource metadata
   */
  async skillUpload(skillId: string, fileName: string, mimeType: string, bytes: Uint8Array): Promise<unknown> {
    if (!(await this.ensureAccess()) || this.session === undefined) throw new Error('未登录')
    const form = new FormData()
    const copy = new Uint8Array(bytes.byteLength)
    copy.set(bytes)
    form.append('file', new Blob([copy.buffer as ArrayBuffer], { type: mimeType || 'application/octet-stream' }), fileName)
    const response = await fetch(`${this.baseUrl}/api/v1/skills/${encodeURIComponent(skillId)}/resources`, {
      method: 'POST',
      headers: { authorization: `Bearer ${this.session.accessToken}` },
      body: form,
    })
    if (!response.ok) throw new Error(await problemMessage(response))
    return response.json()
  }

  /**
   * Imports a ZIP or SKILL.md through the signed-in server session.
   *
   * @param fileName source file name
   * @param bytes source bytes
   * @param visibility PRIVATE or PUBLIC
   * @returns the created SKILL summary
   */
  async skillImport(fileName: string, bytes: Uint8Array, visibility: string): Promise<unknown> {
    if (!(await this.ensureAccess()) || this.session === undefined) throw new Error('未登录')
    const form = new FormData()
    const copy = new Uint8Array(bytes.byteLength)
    copy.set(bytes)
    form.append('file', new Blob([copy.buffer as ArrayBuffer], { type: 'application/octet-stream' }), fileName)
    const response = await net.fetch(`${this.baseUrl}/api/v1/skills/import?visibility=${encodeURIComponent(visibility)}`, {
      method: 'POST',
      headers: { authorization: `Bearer ${this.session.accessToken}` },
      body: form,
    })
    if (!response.ok) {
      const message = await problemMessage(response)
      console.warn(`[skill-import] POST /api/v1/skills/import file=${fileName} size=${bytes.byteLength} -> ${response.status} ${message} headers=${JSON.stringify(Object.fromEntries(response.headers))}`)
      throw new Error(message)
    }
    return response.json()
  }

  /**
   * Pulls a public SKILL URL and imports what it serves.
   * The multipart import endpoint rejects chunked uploads behind some
   * gateways, so a markdown SKILL falls back to the JSON create endpoint.
   *
   * @param url public raw `SKILL.md` or package URL
   * @param visibility PRIVATE or PUBLIC
   * @returns the created SKILL summary
   */
  async skillImportUrl(url: string, visibility: string, path?: string): Promise<unknown> {
    const source = await fetchSkillSource(url, undefined, path)
    const markdown = /\.md$/i.test(source.fileName)
    // The import endpoint accepts archives only, and reads `SKILL.md` at the
    // archive root, so a fetched SKILL.md is packaged that way before upload.
    const upload = markdown
      ? { fileName: `${source.fileName.replace(/\.md$/i, '')}.zip`, bytes: zipSkillPackage('', 'SKILL.md', source.bytes) }
      : { fileName: source.fileName, bytes: source.bytes }
    try {
      const created = await this.skillImport(upload.fileName, upload.bytes, visibility)
      console.warn(`[skill-import] import ok file=${upload.fileName} size=${upload.bytes.byteLength}`)
      return created
    } catch (importError) {
      const importMessage = importError instanceof Error ? importError.message : String(importError)
      console.warn(`[skill-import] import failed file=${upload.fileName} message=${importMessage}`)
      if (!markdown) throw importError
      try {
        const created = await this.createFromMarkdown(source.bytes, visibility)
        console.warn('[skill-import] create ok')
        return created
      } catch (createError) {
        const createMessage = createError instanceof Error ? createError.message : String(createError)
        console.warn(`[skill-import] create failed message=${createMessage}`)
        throw new Error(`导入接口：${importMessage}；创建接口：${createMessage}`)
      }
    }
  }

  /**
   * Lists the SKILLs a repository URL offers so the operator can choose one.
   *
   * @param url public repository or directory URL
   * @returns the candidate paths with their identifying directory names
   */
  async skillCandidates(url: string): Promise<Array<{ path: string; name: string }>> {
    return listSkillCandidates(url)
  }

  /**
   * Create a SKILL from markdown through the JSON endpoint the SKILL page uses.
   *
   * @param bytes the markdown file bytes
   * @param visibility PRIVATE or PUBLIC
   * @returns the created SKILL summary
   */
  private async createFromMarkdown(bytes: Uint8Array, visibility: string): Promise<unknown> {
    const parsed = parseSkillMarkdown(new TextDecoder().decode(bytes))
    const name = parsed.name ?? 'skill'
    if (!/^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(name)) {
      throw new Error(`SKILL 名称不合法：${name}（需要 kebab-case）`)
    }
    return this.knowledgeJson('POST', '/api/v1/skills', {
      name,
      displayName: parsed.displayName ?? name,
      description: parsed.description ?? '',
      whenToUse: parsed.whenToUse ?? '',
      category: parsed.category ?? '',
      visibility,
      body: parsed.body,
      changeNote: '从链接导入',
    })
  }

  /**
   * Reads the model catalog the signed-in user may use.
   * @returns the models the server advertises for this account
   */
  async modelCatalog(): Promise<Array<{ id: string; displayName: string; contextWindow: number; maxOutputTokens: number }>> {
    const value = await this.knowledgeJson('GET', '/api/v1/client/model-catalog')
    const models = (value as { models?: unknown }).models
    if (!Array.isArray(models)) return []
    return models.filter((entry): entry is Record<string, unknown> => typeof entry === 'object' && entry !== null)
      .map(entry => ({
        id: String(entry.id ?? ''),
        displayName: String(entry.displayName ?? entry.id ?? ''),
        contextWindow: Number(entry.contextWindow ?? 0),
        maxOutputTokens: Number(entry.maxOutputTokens ?? 0),
      }))
      .filter(model => model.id !== '')
  }

  /**
   * Send one request and report its status and raw body without interpreting it.
   * @param method HTTP method
   * @param path API path below the server origin
   * @returns the status code and response text
   */
  async knowledgeRaw(method: string, path: string): Promise<{ status: number; text: string }> {
    if (!(await this.ensureAccess()) || this.session === undefined) throw new Error('未登录')
    const response = await net.fetch(`${this.baseUrl}${path}`, {
      method,
      headers: { authorization: `Bearer ${this.session.accessToken}` },
    })
    return { status: response.status, text: (await response.text()).slice(0, 300) }
  }

  /**
   * Read the signed-in user's display profile.
   * @returns profile data, or undefined without a valid session.
   */
  async profile(): Promise<ServerProfile | undefined> {
    if (!(await this.ensureAccess()) || this.session === undefined) return undefined
    if (this.profileCache !== undefined) return this.profileCache
    try {
      const response = await fetch(`${this.baseUrl}/api/v1/client/me`, {
        headers: { authorization: `Bearer ${this.session.accessToken}` },
      })
      if (!response.ok) return undefined
      const value: unknown = await response.json()
      if (typeof value !== 'object' || value === null) return undefined
      const record = value as Record<string, unknown>
      if (typeof record.id !== 'string' || typeof record.login !== 'string' || typeof record.displayName !== 'string') return undefined
      const profile: ServerProfile = {
        id: record.id,
        login: record.login,
        displayName: record.displayName,
        ...(typeof record.orgId === 'string' ? { orgId: record.orgId } : {}),
      }
      this.profileCache = profile
      try { writeFileSync(this.profileFile, `${JSON.stringify(profile)}\n`) } catch { /* cache is best effort */ }
      return profile
    } catch {
      return undefined
    }
  }

  /**
   * Read the server catalog, using the local cache for five minutes.
   * A 304 reuses the cached models and refreshes its fetch time.
   * @returns the cached or freshly fetched catalog, or undefined without a session.
   */
  async fetchCatalog(): Promise<ServerCatalog | undefined> {
    if (!(await this.ensureAccess()) || this.session === undefined) return undefined
    const cached = this.readCatalog()
    const load = async (): Promise<ServerCatalog | undefined> => {
      const response = await fetch(`${this.baseUrl}/api/v1/client/model-catalog`, {
        headers: {
          authorization: `Bearer ${this.session!.accessToken}`,
          ...(cached === undefined ? {} : { 'if-none-match': `"${cached.version}"` }),
        },
      })
      if (response.status === 304 && cached !== undefined) {
        const next = { ...cached, fetchedAt: Date.now() }
        this.writeCatalog(next)
        return next
      }
      if (!response.ok) return undefined
      const payload: unknown = await response.json()
      if (typeof payload !== 'object' || payload === null) return undefined
      const record = payload as Record<string, unknown>
      if (typeof record.version !== 'string' || !Array.isArray(record.models)) return undefined
      const models = record.models.filter((model): model is ServerCatalogModel => {
        if (typeof model !== 'object' || model === null) return false
        const row = model as Record<string, unknown>
        return typeof row.id === 'string' && row.id !== ''
          && typeof row.displayName === 'string'
          && typeof row.contextWindow === 'number'
          && typeof row.maxOutputTokens === 'number'
      })
      const next: ServerCatalog = { version: record.version, fetchedAt: Date.now(), models }
      this.writeCatalog(next)
      return next
    }
    const first = await load().catch(() => undefined)
    if (first !== undefined) return first
    if (cached !== undefined) return cached
    return undefined
  }

  private readCatalog(): ServerCatalog | undefined {
    if (!existsSync(this.catalogFile)) return undefined
    try {
      const parsed: unknown = JSON.parse(readFileSync(this.catalogFile, 'utf8'))
      if (typeof parsed !== 'object' || parsed === null) return undefined
      const record = parsed as Record<string, unknown>
      if (typeof record.version !== 'string' || typeof record.fetchedAt !== 'number' || !Array.isArray(record.models)) return undefined
      return { version: record.version, fetchedAt: record.fetchedAt, models: record.models as ServerCatalogModel[] }
    } catch {
      return undefined
    }
  }

  private writeCatalog(catalog: ServerCatalog): void {
    try { writeFileSync(this.catalogFile, `${JSON.stringify(catalog, undefined, 2)}\n`) } catch { /* cache is best effort */ }
  }

  /** @returns true when a non-expired access token is available with refresh headroom. */
  hasSession(): boolean {
    return this.session !== undefined && this.session.expiresAt > Date.now() + 5 * 60_000
  }

  /**
   * Ensure a usable access token, refreshing an expired one when possible.
   * @returns true when the session can be used.
   */
  async ensureAccess(): Promise<boolean> {
    if (this.hasSession()) return true
    if (this.session === undefined) return false
    try {
      const response = await fetch(`${this.baseUrl}/api/v1/auth/refresh`, {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ refreshToken: this.session.refreshToken }),
      })
      if (!response.ok) { this.clear(); return false }
      const pair: unknown = await response.json()
      if (!isTokenPair(pair)) { this.clear(); return false }
      this.store(pair)
      return true
    } catch {
      return false
    }
  }

  /**
   * Authenticate with the server and persist the issued token pair.
   * @param login - account login name.
   * @param password - account password.
   * @returns a safe success or failure result for the welcome form.
   */
  async login(login: string, password: string): Promise<ServerLoginResult> {
    try {
      const response = await fetch(`${this.baseUrl}/api/v1/auth/login`, {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ login, password, deviceName: 'desktop' }),
      })
      if (response.status === 401) return { ok: false, message: '用户名或密码错误' }
      if (!response.ok) return { ok: false, message: `服务端登录失败（${String(response.status)}）` }
      const pair: unknown = await response.json()
      if (!isTokenPair(pair)) return { ok: false, message: '服务端返回的登录凭证无效' }
      this.store(pair)
      try { unlinkSync(this.catalogFile) } catch { /* no previous cache */ }
      this.profileCache = undefined
      try { unlinkSync(this.profileFile) } catch { /* no previous profile */ }
      await this.profile()
      return { ok: true }
    } catch {
      return { ok: false, message: '无法连接登录服务，请确认后端已启动' }
    }
  }

  /** Revoke the refresh token when possible and clear local state. */
  async logout(): Promise<void> {
    const current = this.session
    this.clear()
    if (current === undefined) return
    try {
      await fetch(`${this.baseUrl}/api/v1/auth/logout`, {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ refreshToken: current.refreshToken }),
      })
    } catch {
      // Local sign-out must succeed even when the server is unreachable.
    }
  }

  private store(pair: TokenPair): void {
    const expiresAt = Date.now() + (typeof pair.expiresIn === 'number' && pair.expiresIn > 0 ? pair.expiresIn : 900) * 1000
    this.session = { accessToken: pair.accessToken, refreshToken: pair.refreshToken, expiresAt }
    try {
      const value = JSON.stringify(this.session)
      const bytes = safeStorage.isEncryptionAvailable() ? safeStorage.encryptString(value) : Buffer.from(value, 'utf8')
      writeFileSync(this.file, bytes)
    } catch {
      // A session that cannot be persisted still works for this process.
    }
  }

  private read(): StoredSession | undefined {
    if (!existsSync(this.file)) return undefined
    try {
      const bytes = readFileSync(this.file)
      const value = safeStorage.isEncryptionAvailable() ? safeStorage.decryptString(bytes) : bytes.toString('utf8')
      const parsed: unknown = JSON.parse(value)
      if (typeof parsed !== 'object' || parsed === null) return undefined
      const record = parsed as Record<string, unknown>
      if (typeof record.accessToken !== 'string' || typeof record.refreshToken !== 'string' || typeof record.expiresAt !== 'number') return undefined
      return { accessToken: record.accessToken, refreshToken: record.refreshToken, expiresAt: record.expiresAt }
    } catch {
      return undefined
    }
  }

  private clear(): void {
    this.session = undefined
    try { unlinkSync(this.file) } catch { /* already absent */ }
  }

  /** Remove the cached model catalog when the current user signs out. */
  clearCatalog(): void {
    try { unlinkSync(this.catalogFile) } catch { /* already absent */ }
    try { unlinkSync(this.profileFile) } catch { /* already absent */ }
    this.profileCache = undefined
  }
}
