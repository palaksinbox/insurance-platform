import type { ReactNode } from 'react'
import { titleCase } from '../lib/format'

/** Status names map to a colour family once, here, for every module. */
const TONE: Record<string, 'ok' | 'info' | 'warn' | 'danger' | 'neutral'> = {
  ISSUED: 'ok', PAID: 'ok', CLOSED: 'neutral',
  QUOTED: 'info', REPORTED: 'info', BOUND: 'info',
  DUE: 'warn', APPROVED: 'warn',
  CANCELLED: 'danger',
  DRAFT: 'neutral', DENIED: 'neutral', EXPIRED: 'neutral',
}

export function StatusBadge({ status }: { status: string }) {
  return <span className={`badge ${TONE[status] ?? 'neutral'}`}>{titleCase(status)}</span>
}

export function PageHeader({ title, subtitle, actions }: { title: ReactNode; subtitle?: ReactNode; actions?: ReactNode }) {
  return (
    <div className="page-header">
      <div>
        <h1>{title}</h1>
        {subtitle && <p className="subtitle">{subtitle}</p>}
      </div>
      {actions && <div className="row">{actions}</div>}
    </div>
  )
}

export function ErrorMessage({ error }: { error: Error | undefined }) {
  if (!error) return null
  return <div className="error" role="alert">{error.message}</div>
}

export function Loading({ what = 'Loading' }: { what?: string }) {
  return <p className="empty" aria-live="polite">{what}…</p>
}

export function Stat({ label, value }: { label: string; value: ReactNode }) {
  return (
    <div className="card">
      <div className="label">{label}</div>
      <div className="value">{value}</div>
    </div>
  )
}
