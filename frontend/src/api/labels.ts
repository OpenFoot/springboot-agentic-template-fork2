import type { CreateLabelRequest, LabelResponse } from '../types/label'

const BASE = '/api'

async function handleResponse<T>(res: Response): Promise<T> {
  if (!res.ok) {
    const text = await res.text()
    throw new Error(text || `HTTP ${res.status}`)
  }
  return res.json() as Promise<T>
}

export async function getLabels(): Promise<LabelResponse[]> {
  const res = await fetch(`${BASE}/labels`)
  return handleResponse<LabelResponse[]>(res)
}

export async function createLabel(body: CreateLabelRequest): Promise<LabelResponse> {
  const res = await fetch(`${BASE}/labels`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  return handleResponse<LabelResponse>(res)
}

export async function getTaskLabels(taskId: number): Promise<LabelResponse[]> {
  const res = await fetch(`${BASE}/tasks/${taskId}/labels`)
  return handleResponse<LabelResponse[]>(res)
}

export async function attachLabel(taskId: number, labelId: number): Promise<void> {
  const res = await fetch(`${BASE}/tasks/${taskId}/labels/${labelId}`, {
    method: 'POST',
  })
  if (!res.ok) {
    const text = await res.text()
    throw new Error(text || `HTTP ${res.status}`)
  }
}

export async function detachLabel(taskId: number, labelId: number): Promise<void> {
  const res = await fetch(`${BASE}/tasks/${taskId}/labels/${labelId}`, {
    method: 'DELETE',
  })
  if (!res.ok) {
    const text = await res.text()
    throw new Error(text || `HTTP ${res.status}`)
  }
}
