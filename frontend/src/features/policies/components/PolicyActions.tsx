import { useState } from 'react'
import { Link } from 'react-router'
import { todayIso } from '../../../shared/lib/format'
import { policiesApi } from '../api/policiesApi'
import type { Policy } from '../types'

interface Props {
  policy: Policy
  onChanged: (updated: Policy) => void
  onError: (e: Error) => void
}

/**
 * Only the actions the backend's state machine allows are shown (policy.allowedActions),
 * so the UI can never offer an invalid step.
 */
export function PolicyActions({ policy, onChanged, onError }: Props) {
  const [busy, setBusy] = useState(false)
  const [effectiveDate, setEffectiveDate] = useState(todayIso())
  const [cancelDate, setCancelDate] = useState(todayIso())
  const can = (a: Policy['allowedActions'][number]) => policy.allowedActions.includes(a)

  async function run(action: () => Promise<Policy>) {
    setBusy(true)
    try {
      onChanged(await action())
    } catch (e) {
      onError(e as Error)
    } finally {
      setBusy(false)
    }
  }

  const coverEverStarted = policy.coverStart !== null

  return (
    <div className="row" style={{ alignItems: 'flex-end' }}>
      {can('QUOTE') && (
        <button className="btn" disabled={busy} onClick={() => run(() => policiesApi.quote(policy.id))}>Re-quote</button>
      )}
      {can('BIND') && (
        <button className="btn primary" disabled={busy} onClick={() => run(() => policiesApi.bind(policy.id))}>Bind</button>
      )}
      {can('ISSUE') && (
        <>
          <label className="field">Cover starts
            <input type="date" value={effectiveDate} onChange={(e) => setEffectiveDate(e.target.value)} />
          </label>
          <button className="btn primary" disabled={busy || !effectiveDate}
                  onClick={() => run(() => policiesApi.issue(policy.id, effectiveDate))}>Issue policy</button>
        </>
      )}
      {coverEverStarted && (
        <Link className="btn primary" to={`/claims/new?policyId=${policy.id}`}>Report a claim</Link>
      )}
      {can('CANCEL') && (
        <>
          <label className="field">Cancel from
            <input type="date" value={cancelDate} onChange={(e) => setCancelDate(e.target.value)} />
          </label>
          <button className="btn danger" disabled={busy || !cancelDate}
                  onClick={() => {
                    if (window.confirm(`Cancel ${policy.policyNumber ?? 'this policy'} from ${cancelDate}? Losses before that date stay covered.`)) {
                      run(() => policiesApi.cancel(policy.id, cancelDate))
                    }
                  }}>Cancel policy</button>
        </>
      )}
    </div>
  )
}
