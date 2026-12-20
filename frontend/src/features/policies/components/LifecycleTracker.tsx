import { titleCase } from '../../../shared/lib/format'
import type { PolicyStatus } from '../types'

const MAIN_PATH: PolicyStatus[] = ['DRAFT', 'QUOTED', 'BOUND', 'ISSUED']

/** Shows where the policy is on its main path; cancelled/expired are shown as the final step. */
export function LifecycleTracker({ status }: { status: PolicyStatus }) {
  const ended = status === 'CANCELLED' || status === 'EXPIRED'
  const steps: PolicyStatus[] = ended ? [...MAIN_PATH, status] : MAIN_PATH
  const currentIndex = steps.indexOf(status)

  return (
    <ol className="tracker" aria-label="Policy lifecycle">
      {steps.map((step, i) => {
        const done = i < currentIndex
        const current = i === currentIndex
        return (
          <li key={step} aria-current={current ? 'step' : undefined}>
            {i > 0 && <span className={`line${i <= currentIndex ? ' done' : ''}`} aria-hidden="true" />}
            <span className={`dot${done ? ' done' : current ? ' current' : ''}`} aria-hidden="true">
              {done ? '✓' : i + 1}
            </span>
            <span style={{ fontWeight: current ? 600 : 400 }}>{titleCase(step)}</span>
          </li>
        )
      })}
    </ol>
  )
}
