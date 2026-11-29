import { api } from './client'

export interface UserSummary {
  id: string
  orgId: string
  login: string
  displayName: string
  status: string
  createdAt: string
}

export interface RoleSummary {
  id: string
  orgId: string
  code: string
  name: string
}

export interface PagedUsers {
  items: UserSummary[]
  total: number
  page: number
  size: number
}

export interface UserQuery {
  page: number
  size: number
  query?: string
  status?: string
}

export interface CreateUserInput {
  login: string
  displayName: string
  password: string
  roleCodes: string[]
}

export async function fetchUsers(params: UserQuery): Promise<PagedUsers> {
  const { data } = await api.get<PagedUsers>('/admin/v1/users', {
    params: {
      page: params.page,
      size: params.size,
      query: params.query || undefined,
      status: params.status || undefined,
    },
  })
  return data
}

export async function fetchRoles(): Promise<RoleSummary[]> {
  const { data } = await api.get<RoleSummary[]>('/admin/v1/roles')
  return data
}

export async function createUser(input: CreateUserInput): Promise<UserSummary> {
  const { data } = await api.post<UserSummary>('/admin/v1/users', input)
  return data
}

export async function updateUserStatus(id: string, status: string): Promise<UserSummary> {
  const { data } = await api.patch<UserSummary>(`/admin/v1/users/${id}/status`, { status })
  return data
}

export async function fetchUserRoles(id: string): Promise<string[]> {
  const { data } = await api.get<string[]>(`/admin/v1/users/${id}/roles`)
  return data
}

export async function updateUserRoles(id: string, roleCodes: string[]): Promise<string[]> {
  const { data } = await api.put<string[]>(`/admin/v1/users/${id}/roles`, { roleCodes })
  return data
}
