import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from '../api/labels'
import type { CreateLabelRequest } from '../types/label'

export function useLabels() {
  return useQuery({
    queryKey: ['labels'],
    queryFn: api.getLabels,
  })
}

export function useTaskLabels(taskId: number) {
  return useQuery({
    queryKey: ['tasks', taskId, 'labels'],
    queryFn: () => api.getTaskLabels(taskId),
    enabled: taskId > 0,
  })
}

export function useCreateLabel() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (body: CreateLabelRequest) => api.createLabel(body),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['labels'] })
    },
  })
}

export function useAttachLabel() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: ({ taskId, labelId }: { taskId: number; labelId: number }) =>
      api.attachLabel(taskId, labelId),
    onSuccess: (_data, variables) => {
      qc.invalidateQueries({ queryKey: ['tasks', variables.taskId, 'labels'] })
      qc.invalidateQueries({ queryKey: ['tasks'] })
    },
  })
}

export function useDetachLabel() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: ({ taskId, labelId }: { taskId: number; labelId: number }) =>
      api.detachLabel(taskId, labelId),
    onSuccess: (_data, variables) => {
      qc.invalidateQueries({ queryKey: ['tasks', variables.taskId, 'labels'] })
      qc.invalidateQueries({ queryKey: ['tasks'] })
    },
  })
}
