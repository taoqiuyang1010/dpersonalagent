import { api } from './client'

export interface WorkbenchSummary {
  documents: number
  documentsDelta: number | null
  questions: number
  questionsDelta: number | null
  feedbackCount: number
  usefulRate: number | null
}

export interface WorkbenchTrendPoint {
  weekStart: string
  questions: number
  feedback: number
  misses: number
}

export interface WorkbenchDepartment {
  name: string
  questions: number
  users: number
}

export interface WorkbenchQuestion {
  text: string
  count: number
}

export interface WorkbenchView {
  summary: WorkbenchSummary
  trend: WorkbenchTrendPoint[]
  departments: WorkbenchDepartment[]
  questions: WorkbenchQuestion[]
}

export async function fetchWorkbench(from: string, to: string): Promise<WorkbenchView> {
  const { data } = await api.get<WorkbenchView>('/admin/v1/workbench', { params: { from, to } })
  return data
}
