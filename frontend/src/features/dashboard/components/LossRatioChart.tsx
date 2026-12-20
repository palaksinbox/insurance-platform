import { monthLabel } from '../../../shared/lib/format'
import type { MonthlyLossRatio } from '../types'

const TARGET = 70
const SCALE_MAX = 100 // bars are drawn on a 0–100% scale; anything above is capped visually

/** Bar per month, dashed line at the 70% target, red bar when a month is over target. */
export function LossRatioChart({ months }: { months: MonthlyLossRatio[] }) {
  if (months.length === 0) return <p className="empty">No data yet.</p>
  const last = months.length - 1

  return (
    <div>
      <div className="chart" role="img"
           aria-label={`Loss ratio by month: ${months.map((m) => `${monthLabel(m.month)} ${m.lossRatioPercent ?? 'no data'}%`).join(', ')}`}>
        <div className="target" style={{ bottom: `${TARGET}%` }} aria-hidden="true" />
        {months.map((m, i) => {
          const pct = m.lossRatioPercent ?? 0
          const cls = pct > TARGET ? 'bar over' : i === last ? 'bar current' : 'bar'
          return (
            <div className="bar-slot" key={m.month}>
              <div className={cls} style={{ height: `${Math.min(pct, SCALE_MAX)}%` }} />
            </div>
          )
        })}
      </div>
      <div className="chart-labels">
        {months.map((m) => (
          <span key={m.month}>
            {monthLabel(m.month)}
            <strong>{m.lossRatioPercent === null ? '—' : `${m.lossRatioPercent}%`}</strong>
          </span>
        ))}
      </div>
    </div>
  )
}
