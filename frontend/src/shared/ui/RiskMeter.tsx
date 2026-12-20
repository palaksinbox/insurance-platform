export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH'

const LABEL: Record<RiskLevel, string> = { LOW: 'Low risk', MEDIUM: 'Medium risk', HIGH: 'High risk' }
const TONE: Record<RiskLevel, string> = { LOW: 'ok', MEDIUM: 'warn', HIGH: 'danger' }

interface Props {
  score: number
  level: RiskLevel
  /** where MEDIUM and HIGH start on the 0–100 scale, e.g. [30, 60] */
  bands: [number, number]
  caption?: string
}

/**
 * A 0–100 bar split into low / medium / high zones with a marker at the score.
 * Colour is never the only signal: the level is also written out, and the meter is announced to screen readers.
 */
export function RiskMeter({ score, level, bands, caption }: Props) {
  const [medium, high] = bands
  const clamped = Math.max(0, Math.min(100, score))
  return (
    <div className="risk">
      <div className="risk-head">
        <RiskBadge level={level} />
        <span className="risk-score">{clamped}<span className="label"> / 100</span></span>
      </div>
      <div className="risk-track" role="meter" aria-valuemin={0} aria-valuemax={100} aria-valuenow={clamped}
           aria-valuetext={`${LABEL[level]}, ${clamped} out of 100`}>
        <span className="zone low" style={{ width: `${medium}%` }} />
        <span className="zone medium" style={{ width: `${high - medium}%` }} />
        <span className="zone high" style={{ width: `${100 - high}%` }} />
        <span className={`risk-marker ${TONE[level]}`} style={{ left: `${clamped}%` }} aria-hidden="true" />
      </div>
      <div className="risk-scale" aria-hidden="true">
        <span style={{ width: `${medium}%` }}>Low</span>
        <span style={{ width: `${high - medium}%` }}>Medium</span>
        <span style={{ width: `${100 - high}%` }}>High</span>
      </div>
      {caption && <p className="label" style={{ margin: 0 }}>{caption}</p>}
    </div>
  )
}

export function RiskBadge({ level, score }: { level: RiskLevel; score?: number }) {
  return (
    <span className={`badge ${TONE[level]}`}>
      {LABEL[level]}{score !== undefined ? ` · ${score}` : ''}
    </span>
  )
}
