import { api } from './client'

export interface RagSettings {
  threshold: number
  embeddingModel: string
  embeddingDimensions: number
  embeddingEnabled: boolean
}

export interface ReindexProgress {
  running: boolean
  processed: number
  total: number
  embedded: number
  error: string
}

export async function fetchRagSettings(): Promise<RagSettings> {
  const { data } = await api.get<RagSettings>('/admin/v1/knowledge/rag-settings')
  return data
}

export async function updateRagSettings(threshold: number): Promise<RagSettings> {
  const { data } = await api.put<RagSettings>('/admin/v1/knowledge/rag-settings', { threshold })
  return data
}

export async function updateEmbeddingSettings(
  embeddingModel: string,
  embeddingDimensions: number,
  embeddingEnabled: boolean,
): Promise<RagSettings> {
  const { data } = await api.put<RagSettings>('/admin/v1/knowledge/rag-settings', {
    embeddingModel,
    embeddingDimensions,
    embeddingEnabled,
  })
  return data
}

export async function startKnowledgeReindex(): Promise<ReindexProgress> {
  const { data } = await api.post<ReindexProgress>('/admin/v1/knowledge/reindex')
  return data
}

export async function fetchKnowledgeReindex(): Promise<ReindexProgress> {
  const { data } = await api.get<ReindexProgress>('/admin/v1/knowledge/reindex')
  return data
}
