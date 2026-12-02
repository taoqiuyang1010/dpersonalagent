import { api } from './client'

export interface RagSettings {
  threshold: number
}

export async function fetchRagSettings(): Promise<RagSettings> {
  const { data } = await api.get<RagSettings>('/admin/v1/knowledge/rag-settings')
  return data
}

export async function updateRagSettings(threshold: number): Promise<RagSettings> {
  const { data } = await api.put<RagSettings>('/admin/v1/knowledge/rag-settings', { threshold })
  return data
}
