/**
 * Enterprise token lifecycle: log in with the launcher's credentials, publish
 * the access token through the credential seam, and rotate it before expiry.
 *
 * The Java gateway accepts the token as a Bearer key on the pi-ai route whose
 * `apiKeyEnv` names the same credential reference. Refreshing writes the next
 * token into that reference, so the next model request sees it without a
 * restart.
 */
export const name = 'enterprise-auth'
export const inject = ['credentials']

const DEFAULT_SERVER = 'http://localhost:8080'
const RETRY_MS = 30_000

/**
 * Start the token lifecycle.
 * @param ctx - Cordis context with the credentials service.
 * @param config - server URL, login, password environment name, and token reference.
 */
export function apply(ctx, config = {}) {
  const serverUrl = String(
    config.serverUrl ?? process.env.DEEPERSONAL_ENTERPRISE_SERVER_URL ?? DEFAULT_SERVER,
  ).replace(/\/+$/, '')
  const login = config.login ?? process.env.DEEPERSONAL_ENTERPRISE_LOGIN
  const passwordEnv = config.passwordEnv ?? 'DEEPERSONAL_ENTERPRISE_PASSWORD'
  const tokenRef = config.tokenRef ?? 'DEEPERSONAL_ENTERPRISE_TOKEN'
  const deviceName = config.deviceName ?? 'deepersonal-enterprise'
  const password = process.env[passwordEnv]

  if (!login || !password) {
    ctx.logger?.warn?.(
      `[enterprise-auth] ${passwordEnv} or the login is missing; model calls will report MISSING_CREDENTIAL`,
    )
    return
  }

  let timer
  let stopped = false
  let refreshToken

  /**
   * Send one JSON request to the Java auth API.
   * @param path - absolute API path.
   * @param body - JSON request body.
   * @returns parsed token pair.
   */
  async function request(path, body) {
    const response = await fetch(`${serverUrl}${path}`, {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify(body),
    })
    if (!response.ok) {
      throw new Error(`${path} returned HTTP ${response.status}`)
    }
    return response.json()
  }

  /**
   * Publish one token pair and schedule its next rotation.
   * @param pair - access and refresh tokens.
   */
  async function accept(pair) {
    if (stopped) return
    refreshToken = pair.refreshToken
    await ctx.credentials.set(tokenRef, pair.accessToken)
    const expiresIn = Number(pair.expiresIn) || 900
    const delay = Math.max(30_000, (expiresIn - 60) * 1000)
    clearTimeout(timer)
    timer = setTimeout(() => void rotate(), delay)
  }

  /** Rotate the current refresh token; retry after a transient failure. */
  async function rotate() {
    if (stopped) return
    try {
      if (!refreshToken) throw new Error('no refresh token is available')
      const pair = await request('/api/v1/auth/refresh', { refreshToken })
      await accept(pair)
    } catch (error) {
      ctx.logger?.warn?.(`[enterprise-auth] token refresh failed: ${safeMessage(error)}`)
      if (!stopped) {
        clearTimeout(timer)
        timer = setTimeout(() => void rotate(), RETRY_MS)
      }
    }
  }

  /** Log in once and begin the rotation cycle. */
  async function start() {
    try {
      const pair = await request('/api/v1/auth/login', { login, password, deviceName })
      await accept(pair)
    } catch (error) {
      ctx.logger?.warn?.(`[enterprise-auth] login failed: ${safeMessage(error)}`)
      if (!stopped) {
        clearTimeout(timer)
        timer = setTimeout(() => void start(), RETRY_MS)
      }
    }
  }

  ctx.effect(() => {
    void start()
    return () => {
      stopped = true
      clearTimeout(timer)
      void ctx.credentials.unset(tokenRef).catch(() => undefined)
    }
  }, 'enterprise-auth: token lifecycle')
}

/**
 * Keep diagnostics free of secrets.
 * @param error - caught failure.
 * @returns a short message.
 */
function safeMessage(error) {
  return error instanceof Error ? error.message : 'unknown failure'
}
