/** Desktop session backed by the Deepersonal server's username/password login. */

import { safeStorage } from 'electron'
import { existsSync, readFileSync, unlinkSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

/** Outcome returned to the welcome renderer without exposing server diagnostics. */
export type ServerLoginResult = { readonly ok: true } | { readonly ok: false; readonly message: string }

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

/**
 * Own the signed-in server session for the desktop shell.
 *
 * The refresh token is encrypted with the OS credential store when available.
 * Access tokens stay in memory and are never exposed to the welcome renderer.
 */
export class DesktopServerSession {
  private session: StoredSession | undefined
  private readonly file: string
  private readonly baseUrl: string

  constructor(userData: string, environment: NodeJS.ProcessEnv = process.env) {
    this.file = join(userData, 'server-session.bin')
    this.baseUrl = (environment.DEEPERSONAL_SERVER_URL ?? 'http://127.0.0.1:8080').replace(/\/+$/u, '')
    this.session = this.read()
  }

  /** @returns true when a non-expired access token is available. */
  hasSession(): boolean {
    return this.session !== undefined && this.session.expiresAt > Date.now() + 5_000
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
}
