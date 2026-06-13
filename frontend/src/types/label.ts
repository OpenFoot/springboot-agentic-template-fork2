export interface LabelResponse {
  id: number
  name: string
  color: string | null
  createdAt: string
}

export interface CreateLabelRequest {
  name: string
  color?: string
}
