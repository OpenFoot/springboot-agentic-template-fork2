import { useState } from 'react'
import { useLabels, useCreateLabel } from '../hooks/useLabels'
import { LabelBadge } from '../components/LabelBadge'
import type { LabelResponse } from '../types/label'

function SkeletonRow() {
  return (
    <div className="flex items-center gap-3 animate-pulse py-3 border-b border-gray-100">
      <div className="h-5 w-16 bg-gray-200 rounded-full" />
      <div className="h-4 w-32 bg-gray-100 rounded" />
    </div>
  )
}

function LabelRow({ label }: { label: LabelResponse }) {
  return (
    <div className="flex items-center justify-between py-3 border-b border-gray-100 last:border-0">
      <LabelBadge label={label} />
      <div className="flex items-center gap-4 text-xs text-gray-400">
        {label.color && (
          <span className="font-mono">{label.color}</span>
        )}
        <span>{new Date(label.createdAt).toLocaleDateString()}</span>
      </div>
    </div>
  )
}

export function LabelsPage() {
  const { data: labels, isLoading, isError, error, refetch } = useLabels()
  const createLabel = useCreateLabel()

  const [name, setName] = useState('')
  const [color, setColor] = useState('#6366f1')
  const [formError, setFormError] = useState('')
  const [showForm, setShowForm] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setFormError('')
    if (!name.trim()) {
      setFormError('Label name is required.')
      return
    }
    try {
      await createLabel.mutateAsync({ name: name.trim(), color })
      setName('')
      setColor('#6366f1')
      setShowForm(false)
    } catch (err) {
      setFormError((err as Error).message)
    }
  }

  return (
    <div className="min-h-screen bg-gray-50">
      <header className="bg-white border-b border-gray-200 sticky top-0 z-10">
        <div className="max-w-3xl mx-auto px-4 sm:px-6 py-4 flex items-center justify-between">
          <h1 className="text-xl font-bold text-gray-900">Labels</h1>
          <button
            onClick={() => setShowForm((v) => !v)}
            className="px-4 py-2 text-sm font-medium text-white bg-blue-600 hover:bg-blue-700 rounded-lg transition-colors"
          >
            {showForm ? 'Cancel' : '+ New Label'}
          </button>
        </div>
      </header>

      <main className="max-w-3xl mx-auto px-4 sm:px-6 py-6 space-y-6">
        {/* Create form */}
        {showForm && (
          <div className="bg-white rounded-xl border border-gray-200 shadow-sm p-5">
            <h2 className="text-sm font-semibold text-gray-800 mb-4">Create Label</h2>
            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label className="block text-xs text-gray-600 mb-1" htmlFor="lp-name">
                  Name <span className="text-red-500">*</span>
                </label>
                <input
                  id="lp-name"
                  type="text"
                  maxLength={50}
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="e.g. Bug, Feature, Design..."
                  className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
              </div>
              <div>
                <label className="block text-xs text-gray-600 mb-1" htmlFor="lp-color">
                  Color
                </label>
                <div className="flex items-center gap-3">
                  <input
                    id="lp-color"
                    type="color"
                    value={color}
                    onChange={(e) => setColor(e.target.value)}
                    className="h-8 w-12 rounded border border-gray-300 cursor-pointer"
                  />
                  <span className="text-xs text-gray-500 font-mono">{color}</span>
                  {name && (
                    <LabelBadge label={{ id: 0, name, color, createdAt: '' }} />
                  )}
                </div>
              </div>
              {formError && (
                <p className="text-xs text-red-600">{formError}</p>
              )}
              <div className="flex gap-3">
                <button
                  type="submit"
                  disabled={createLabel.isPending}
                  className="px-4 py-2 text-sm font-medium text-white bg-blue-600 hover:bg-blue-700 rounded-lg transition-colors disabled:opacity-50"
                >
                  {createLabel.isPending ? 'Creating...' : 'Create'}
                </button>
                <button
                  type="button"
                  onClick={() => { setShowForm(false); setFormError('') }}
                  className="px-4 py-2 text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 rounded-lg transition-colors"
                >
                  Cancel
                </button>
              </div>
            </form>
          </div>
        )}

        {/* Labels list */}
        <div className="bg-white rounded-xl border border-gray-200 shadow-sm">
          {isLoading && (
            <div className="px-5 py-2">
              <SkeletonRow />
              <SkeletonRow />
              <SkeletonRow />
            </div>
          )}

          {isError && (
            <div className="flex flex-col items-center justify-center py-16 gap-3">
              <p className="text-red-600 font-medium text-sm">Failed to load labels</p>
              <p className="text-gray-400 text-xs">{(error as Error).message}</p>
              <button
                onClick={() => void refetch()}
                className="px-4 py-2 text-sm font-medium text-white bg-blue-600 hover:bg-blue-700 rounded-lg"
              >
                Retry
              </button>
            </div>
          )}

          {!isLoading && !isError && labels && labels.length === 0 && (
            <div className="flex flex-col items-center justify-center py-16 gap-3 text-center">
              <p className="text-gray-700 font-medium">No labels yet</p>
              <p className="text-gray-400 text-sm">Create your first label to organise tasks.</p>
            </div>
          )}

          {!isLoading && !isError && labels && labels.length > 0 && (
            <div className="px-5">
              {labels.map((label) => (
                <LabelRow key={label.id} label={label} />
              ))}
            </div>
          )}
        </div>
      </main>
    </div>
  )
}
