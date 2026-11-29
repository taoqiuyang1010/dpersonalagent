import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios'
import type { AdminTokenResponse } from './types'

let accessToken: string | null = null
let refreshPromise: Promise<string> | null = null

export function setAccessToken(token: string | null): void {
  accessToken = token
}

export const api = axios.create({
  baseURL: '/api',
  withCredentials: true,
})

api.interceptors.request.use((config) => {
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`
  }
  return config
})

async function refreshAccessToken(): Promise<string> {
  const { data } = await axios.post<AdminTokenResponse>(
    '/api/admin/auth/refresh',
    {},
    { withCredentials: true },
  )
  setAccessToken(data.accessToken)
  return data.accessToken
}

api.interceptors.response.use(undefined, async (error: AxiosError) => {
  const config = error.config as
    | (InternalAxiosRequestConfig & { __retry?: boolean })
    | undefined
  const isAuthCall = config?.url?.includes('/admin/auth/login') || config?.url?.includes('/admin/auth/refresh')
  if (error.response?.status === 401 && config && !config.__retry && !isAuthCall) {
    config.__retry = true
    try {
      refreshPromise ??= refreshAccessToken().finally(() => {
        refreshPromise = null
      })
      await refreshPromise
      return await api(config)
    } catch {
      setAccessToken(null)
    }
  }
  return Promise.reject(error)
})
