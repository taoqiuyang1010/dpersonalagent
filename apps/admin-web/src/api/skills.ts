import { api } from './client'

export interface SkillSummary {
  id: string
  name: string
  displayName: string
  description: string
  whenToUse?: string
  category?: string
  visibility: 'PRIVATE' | 'PUBLIC'
  status: string
  currentVersion: number | null
  pendingVersion: number | null
  ownerId: string
  canManage: boolean
  canReview: boolean
  updatedAt: string
}

export interface SkillVersion {
  version: number
  status: string
  changeNote?: string
  reviewComment?: string
  createdAt: string
  publishedAt?: string
}

export interface SkillResource {
  id: string
  fileName: string
  mimeType: string
  sizeBytes: number
}

export interface SkillDetail {
  summary: SkillSummary
  editingVersion: number | null
  body: string
  versions: SkillVersion[]
  resources: SkillResource[]
}

export async function listSkills(): Promise<SkillSummary[]> {
  const { data } = await api.get<SkillSummary[]>('/v1/skills', { params: { scope: 'all' } })
  return data
}

export async function getSkill(id: string): Promise<SkillDetail> {
  const { data } = await api.get<SkillDetail>(`/v1/skills/${encodeURIComponent(id)}`)
  return data
}

export async function reviewSkill(id: string, decision: 'APPROVE' | 'REJECT', comment: string): Promise<void> {
  await api.post(`/v1/skills/${encodeURIComponent(id)}/review`, { decision, comment })
}
