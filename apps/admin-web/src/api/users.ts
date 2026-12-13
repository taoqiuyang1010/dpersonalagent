import { api } from './client'

export interface UserSummary {
  id: string
  orgId: string
  departmentId: string | null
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
  description: string | null
  builtIn: boolean
  userCount: number
}

export interface CreateRoleInput {
  code: string
  name: string
  description?: string
}

export interface UpdateRoleInput {
  name: string
  description?: string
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
  departmentId?: string
}

export interface CreateUserInput {
  login: string
  displayName: string
  password: string
  departmentId: string
  roleCodes: string[]
}

export interface UpdateUserInput {
  displayName: string
  departmentId: string
  status: string
}

export async function fetchUsers(params: UserQuery): Promise<PagedUsers> {
  const { data } = await api.get<PagedUsers>('/admin/v1/users', {
    params: {
      page: params.page,
      size: params.size,
      query: params.query || undefined,
      status: params.status || undefined,
      departmentId: params.departmentId || undefined,
    },
  })
  return data
}

export async function fetchRoles(): Promise<RoleSummary[]> {
  const { data } = await api.get<RoleSummary[]>('/admin/v1/roles')
  return data
}

export async function createRole(input: CreateRoleInput): Promise<RoleSummary> {
  const { data } = await api.post<RoleSummary>('/admin/v1/roles', input)
  return data
}

export async function updateRole(id: string, input: UpdateRoleInput): Promise<RoleSummary> {
  const { data } = await api.put<RoleSummary>(`/admin/v1/roles/${id}`, input)
  return data
}

export async function deleteRole(id: string): Promise<void> {
  await api.delete(`/admin/v1/roles/${id}`)
}

export async function createUser(input: CreateUserInput): Promise<UserSummary> {
  const { data } = await api.post<UserSummary>('/admin/v1/users', input)
  return data
}

export async function updateUser(id: string, input: UpdateUserInput): Promise<UserSummary> {
  const { data } = await api.put<UserSummary>(`/admin/v1/users/${id}`, input)
  return data
}

export async function deleteUser(id: string): Promise<void> {
  await api.delete(`/admin/v1/users/${id}`)
}

export async function restoreUser(id: string): Promise<UserSummary> {
  const { data } = await api.post<UserSummary>(`/admin/v1/users/${id}/restore`)
  return data
}

export async function updateUserStatus(id: string, status: string): Promise<UserSummary> {
  const { data } = await api.patch<UserSummary>(`/admin/v1/users/${id}/status`, { status })
  return data
}

/**
 * Sets a new password for one user.
 * @param id user id
 * @param password the replacement password, at least 8 characters
 * @returns the updated user
 */
export async function resetUserPassword(id: string, password: string): Promise<UserSummary> {
  const { data } = await api.post<UserSummary>(`/admin/v1/users/${id}/password`, { password })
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
