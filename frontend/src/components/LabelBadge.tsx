import type { LabelResponse } from '../types/label'

interface LabelBadgeProps {
  label: LabelResponse
  onRemove?: () => void
}

function getContrastColor(hex: string): string {
  const r = parseInt(hex.slice(1, 3), 16)
  const g = parseInt(hex.slice(3, 5), 16)
  const b = parseInt(hex.slice(5, 7), 16)
  const luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255
  return luminance > 0.5 ? '#1f2937' : '#ffffff'
}

export function LabelBadge({ label, onRemove }: LabelBadgeProps) {
  const bg = label.color ?? '#6b7280'
  const textColor = getContrastColor(bg)

  return (
    <span
      className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs font-medium"
      style={{ backgroundColor: bg, color: textColor }}
    >
      {label.name}
      {onRemove && (
        <button
          onClick={onRemove}
          className="ml-0.5 hover:opacity-70 transition-opacity leading-none"
          aria-label={`Remove label ${label.name}`}
        >
          &times;
        </button>
      )}
    </span>
  )
}
