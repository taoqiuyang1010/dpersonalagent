import { api } from './client'
import type { AdminTokenResponse, AdminUser } from './types'

export async function login(loginName: string, password: string): Promise<AdminTokenResponse> {
  const { data } = await api.post<AdminTokenResponse>('/admin/auth/login', {
    login: loginName,
    password,
  })
  return data
}

export async function fetchSession(): Promise<AdminUser> {
  const { data } = await api.get<AdminUser>('/admin/auth/session')
  return data
}

export async function logout(): Promise<void> {
  await api.post('/admin/auth/logout')
}
