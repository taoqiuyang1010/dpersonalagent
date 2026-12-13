import { api } from './client'

export interface ProviderSummary {
  id: string
  orgId: string
  kind: string
  name: string
  baseUrl: string
  enabled: boolean
  hasApiKey: boolean
  createdAt: string
}

export interface ModelSummary {
  id: string
  providerId: string
  upstreamName: string
  displayName: string
  contextWindow: number
  maxOutputTokens: number
  capabilities: string[]
  enabled: boolean
  createdAt: string
}

export interface CreateProviderInput {
  name: string
  kind: string
  baseUrl: string
  apiKey: string
  enabled: boolean
}

export interface UpdateProviderInput {
  name: string
  kind: string
  baseUrl: string
  apiKey?: string
  enabled: boolean
}

export interface ConnectionTestResult {
  ok: boolean
  message: string
  latencyMs: number
}

export interface CreateModelInput {
  upstreamName: string
  displayName: string
  contextWindow: number
  maxOutputTokens: number
  capabilities: string[]
}

/** One catalog entry as access-rule editing lists it. */
export interface OrgModelSummary {
  id: string
  providerId: string
  providerName: string
  displayName: string
  enabled: boolean
}

/**
 * Lists every model of the administrator's organization, disabled ones included.
 * @returns models ordered by provider then display name
 */
export async function fetchOrgModels(): Promise<OrgModelSummary[]> {
  const { data } = await api.get<OrgModelSummary[]>('/admin/v1/models')
  return data
}

export async function fetchProviders(): Promise<ProviderSummary[]> {
  const { data } = await api.get<ProviderSummary[]>('/admin/v1/providers')
  return data
}

export async function createProvider(input: CreateProviderInput): Promise<ProviderSummary> {
  const { data } = await api.post<ProviderSummary>('/admin/v1/providers', input)
  return data
}

export async function updateProviderStatus(id: string, enabled: boolean): Promise<ProviderSummary> {
  const { data } = await api.patch<ProviderSummary>(`/admin/v1/providers/${id}/status`, { enabled })
  return data
}

export async function updateProvider(
  id: string,
  input: UpdateProviderInput,
): Promise<ProviderSummary> {
  const { data } = await api.put<ProviderSummary>(`/admin/v1/providers/${id}`, input)
  return data
}

export async function testProvider(id: string): Promise<ConnectionTestResult> {
  const { data } = await api.post<ConnectionTestResult>(`/admin/v1/providers/${id}/test`)
  return data
}

export async function fetchModels(providerId: string): Promise<ModelSummary[]> {
  const { data } = await api.get<ModelSummary[]>(`/admin/v1/providers/${providerId}/models`)
  return data
}

export async function createModel(
  providerId: string,
  input: CreateModelInput,
): Promise<ModelSummary> {
  const { data } = await api.post<ModelSummary>(
    `/admin/v1/providers/${providerId}/models`,
    input,
  )
  return data
}

export async function updateModelStatus(id: string, enabled: boolean): Promise<ModelSummary> {
  const { data } = await api.patch<ModelSummary>(`/admin/v1/models/${id}/status`, { enabled })
  return data
}

export async function updateModel(id: string, input: CreateModelInput): Promise<ModelSummary> {
  const { data } = await api.put<ModelSummary>(`/admin/v1/models/${id}`, input)
  return data
}

export async function deleteModel(id: string): Promise<void> {
  await api.delete(`/admin/v1/models/${id}`)
}
