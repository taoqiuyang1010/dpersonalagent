import { api } from './client'

export interface DepartmentNode {
  id: string
  parentId: string | null
  name: string
  code: string | null
  sortOrder: number
  status: 'ACTIVE' | 'DISABLED'
  memberCount: number
  children: DepartmentNode[]
}

export interface DepartmentInput {
  name: string
  parentId: string | null
  code?: string
  sortOrder: number
  status: 'ACTIVE' | 'DISABLED'
}

export async function fetchDepartments(): Promise<DepartmentNode[]> {
  const { data } = await api.get<DepartmentNode[]>('/admin/v1/departments')
  return data
}

export async function createDepartment(input: DepartmentInput): Promise<DepartmentNode> {
  const { data } = await api.post<DepartmentNode>('/admin/v1/departments', input)
  return data
}

export async function updateDepartment(id: string, input: DepartmentInput): Promise<DepartmentNode> {
  const { data } = await api.put<DepartmentNode>(`/admin/v1/departments/${id}`, input)
  return data
}

export async function deleteDepartment(id: string): Promise<void> {
  await api.delete(`/admin/v1/departments/${id}`)
}
