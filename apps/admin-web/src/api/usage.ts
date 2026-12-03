import { api } from './client'

export interface UsageSummary {
  userId: string
  login: string
  displayName: string
  modelId: string
  modelDisplayName: string
  promptTokens: number
  completionTokens: number
  totalTokens: number
  requestCount: number
  updatedAt: string
}

export interface UsageQuery {
  query?: string
  modelId?: string
  limit?: number
  from?: string
  to?: string
}

export async function fetchUsage(params: UsageQuery = {}): Promise<UsageSummary[]> {
  const { data } = await api.get<UsageSummary[]>('/admin/v1/usage', {
    params: {
      query: params.query || undefined,
      modelId: params.modelId || undefined,
      from: params.from || undefined,
      to: params.to || undefined,
      limit: params.limit ?? 500,
    },
  })
  return data
}
