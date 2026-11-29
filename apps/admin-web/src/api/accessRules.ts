import { api } from './client'

export interface AccessRule {
  id: string
  orgId: string
  modelId: string
  subjectType: 'USER' | 'ROLE'
  subjectId: string
  tokenQuota: number | null
  enabled: boolean
  createdAt: string
}

export interface CreateAccessRuleInput {
  modelId: string
  subjectType: 'USER' | 'ROLE'
  subjectId: string
  tokenQuota: number | null
}

export async function fetchAccessRules(modelId?: string): Promise<AccessRule[]> {
  const { data } = await api.get<AccessRule[]>('/admin/v1/access-rules', {
    params: { modelId: modelId || undefined },
  })
  return data
}

export async function createAccessRule(input: CreateAccessRuleInput): Promise<AccessRule> {
  const { data } = await api.post<AccessRule>('/admin/v1/access-rules', input)
  return data
}

export async function deleteAccessRule(id: string): Promise<void> {
  await api.delete(`/admin/v1/access-rules/${id}`)
}
