import { useEffect } from 'react'
import type { TaskResponse, TaskStatus } from '../types/task'
import { useUpdateTaskStatus } from '../hooks/useTasks'
import { StatusBadge } from './StatusBadge'
import { PriorityBadge } from './PriorityBadge'
import { TagBadge } from './TagBadge'

interface TaskDetailPanelProps {
  task: TaskResponse
  onClose: () => void
  onEdit: () => void
}

const ALL_STATUSES: { value: TaskStatus; label: string }[] = [
  { value: 'TODO', label: 'To Do' },
  { value: 'IN_PROGRESS', label: 'In Progress' },
  { value: 'DONE', label: 'Done' },
  { value: 'CANCELLED', label: 'Cancelled' },
]

export function TaskDetailPanel({ task, onClose, onEdit }: TaskDetailPanelProps) {
  const updateStatus = useUpdateTaskStatus()

  useEffect(() => {
    function handleKey(e: KeyboardEvent) {
      if (e.key === 'Escape') onClose()
    }
    document.addEventListener('keydown', handleKey)
    return () => document.removeEventListener('keydown', handleKey)
  }, [onClose])

  function handleStatusChange(status: TaskStatus) {
    updateStatus.mutate({ id: task.id, status })
  }

  return (
    <>
      {/* Backdrop */}
      <div
        className="fixed inset-0 z-40 bg-black/30"
        onClick={onClose}
        aria-hidden="true"
      />

      {/* Slide-in panel */}
      <aside className="fixed inset-y-0 right-0 z-50 w-full max-w-md bg-white shadow-xl flex flex-col">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
          <h2 className="text-base font-semibold text-gray-900 truncate pr-4">{task.title}</h2>
          <button
            onClick={onClose}
            className="text-gray-400 hover:text-gray-700 text-xl leading-none"
            aria-label="Close panel"
          >
            ✕
          </button>
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto px-6 py-5 flex flex-col gap-5">
          {/* Badges */}
          <div className="flex flex-wrap gap-2">
            <StatusBadge status={task.status} />
            <PriorityBadge priority={task.priority} />
          </div>

          {/* Description */}
          {task.description && (
            <div>
              <p className="text-xs font-medium text-gray-500 uppercase tracking-wide mb-1">Description</p>
              <p className="text-sm text-gray-700 whitespace-pre-wrap">{task.description}</p>
            </div>
          )}

          {/* Due date */}
          {task.dueDate && (
            <div>
              <p className="text-xs font-medium text-gray-500 uppercase tracking-wide mb-1">Due date</p>
              <p className="text-sm text-gray-700">{task.dueDate}</p>
            </div>
          )}

          {/* Tags */}
          {task.tags && task.tags.length > 0 && (
            <div>
              <p className="text-xs font-medium text-gray-500 uppercase tracking-wide mb-1">Tags</p>
              <div className="flex flex-wrap gap-1.5">
                {task.tags.map((tag) => (
                  <TagBadge key={tag} tag={tag} />
                ))}
              </div>
            </div>
          )}

          {/* Quick status change */}
          <div>
            <p className="text-xs font-medium text-gray-500 uppercase tracking-wide mb-2">Change status</p>
            <div className="flex flex-wrap gap-2">
              {ALL_STATUSES.map(({ value, label }) => (
                <button
                  key={value}
                  disabled={task.status === value || updateStatus.isPending}
                  onClick={() => handleStatusChange(value)}
                  className={`px-3 py-1.5 text-xs rounded-full border transition-colors disabled:opacity-40 disabled:cursor-not-allowed
                    ${task.status === value
                      ? 'border-blue-600 bg-blue-50 text-blue-700 font-medium'
                      : 'border-gray-300 bg-white text-gray-600 hover:border-blue-400 hover:text-blue-600'
                    }`}
                >
                  {label}
                </button>
              ))}
            </div>
            {updateStatus.isError && (
              <p className="text-xs text-red-600 mt-1">{(updateStatus.error as Error).message}</p>
            )}
          </div>

          {/* Timestamps */}
          <div className="text-xs text-gray-400 space-y-0.5 pt-2 border-t border-gray-100">
            <p>Created: {new Date(task.createdAt).toLocaleString()}</p>
            <p>Updated: {new Date(task.updatedAt).toLocaleString()}</p>
          </div>
        </div>

        {/* Footer */}
        <div className="px-6 py-4 border-t border-gray-200 flex gap-3">
          <button
            onClick={onEdit}
            className="flex-1 px-4 py-2 text-sm font-medium text-white bg-blue-600 hover:bg-blue-700 rounded-lg transition-colors"
          >
            Edit Task
          </button>
          <button
            onClick={onClose}
            className="px-4 py-2 text-sm text-gray-600 hover:text-gray-900 rounded-lg hover:bg-gray-100"
          >
            Close
          </button>
        </div>
      </aside>
    </>
  )
}
