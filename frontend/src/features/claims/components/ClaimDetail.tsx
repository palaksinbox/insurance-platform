import { useState } from 'react'
import { Link } from 'react-router'
import { ErrorMessage, StatusBadge } from '../../../shared/ui'
import { RiskMeter } from '../../../shared/ui/RiskMeter'
import { formatDate, formatMoney } from '../../../shared/lib/format'
import { claimsApi } from '../api/claimsApi'
import type { Claim } from '../types'

interface Props {
  claim: Claim
  onChanged: (c: Claim) => void
}

/** Adjuster view of one claim. Buttons come from claim.allowedActions (the backend state machine). */
export function ClaimDetail({ claim, onChanged }: Props) {
  const [amount, setAmount] = useState(String(claim.claimedAmount))
  const [inputError, setInputError] = useState<string>()
  const [error, setError] = useState<Error>()
  const [busy, setBusy] = useState(false)
  const can = (a: Claim['allowedActions'][number]) => claim.allowedActions.includes(a)

  async function run(action: () => Promise<Claim>) {
    setBusy(true)
    setError(undefined)
    try {
      onChanged(await action())
    } catch (e) {
      setError(e as Error)
    } finally {
      setBusy(false)
    }
  }

  function approve() {
    const value = Number(amount)
    if (!amount.trim() || !Number.isFinite(value) || value <= 0) {
      setInputError('Enter an amount above zero.')
      return
    }
    if (value > claim.claimedAmount) {
      setInputError(`Cannot approve more than the ${formatMoney(claim.claimedAmount)} claimed.`)
      return
    }
    run(() => claimsApi.approve(claim.id, value)) // the coverage limit is checked by the backend
  }

  return (
    <section className="card" aria-label={`Claim ${claim.claimNumber}`}
             style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
      <div className="page-header" style={{ alignItems: 'flex-start' }}>
        <div>
          <h2 style={{ fontSize: 20 }}>{claim.claimNumber}</h2>
          <p className="subtitle">
            {claim.description} · <Link to={`/policies/${claim.policyId}`}>{claim.policyNumber ?? `Policy #${claim.policyId}`}</Link>
          </p>
        </div>
        <StatusBadge status={claim.status} />
      </div>

      <div className="grid-auto" style={{ gridTemplateColumns: 'repeat(auto-fit, minmax(140px, 1fr))' }}>
        <div><div className="label">Loss date</div><div style={{ fontWeight: 500, marginTop: 4 }}>{formatDate(claim.lossDate)}</div></div>
        <div><div className="label">Reported</div><div style={{ fontWeight: 500, marginTop: 4 }}>{formatDate(claim.reportedOn)}</div></div>
        <div><div className="label">Claimed</div><div style={{ fontWeight: 500, marginTop: 4 }}>{formatMoney(claim.claimedAmount)}</div></div>
        <div><div className="label">Approved</div><div style={{ fontWeight: 500, marginTop: 4 }}>{formatMoney(claim.approvedAmount)}</div></div>
      </div>

      <section aria-labelledby={`risk-${claim.id}`} style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
        <h3 id={`risk-${claim.id}`} style={{ margin: 0, fontSize: 15, fontWeight: 600 }}>Risk assessment at intake</h3>
        {claim.risk ? (
          <>
            <RiskMeter score={claim.risk.score} level={claim.risk.level} bands={[30, 60]} />
            {claim.risk.reasons.length > 0 ? (
              <ul className="reasons">
                {claim.risk.reasons.map((r) => (
                  <li key={r.label}><span>{r.label}</span><span className="pts">+{r.points}</span></li>
                ))}
              </ul>
            ) : <p className="label" style={{ margin: 0 }}>No red flags found.</p>}
            {claim.risk.fastTrackEligible && (
              <span className="chip-fast">✓ Fast-track eligible: low risk and {formatMoney(10_000)} or less</span>
            )}
            <p className="label" style={{ margin: 0 }}>Advisory only. The adjuster still makes the decision.</p>
          </>
        ) : <p className="label" style={{ margin: 0 }}>Not assessed (claim created before risk scoring).</p>}
      </section>

      <div className="check-box">
        <strong>Coverage check passed when reported</strong>
        <span>✓ Policy was in force on the loss date</span>
        <span>✓ Loss date is not in the future</span>
      </div>

      {can('APPROVE') && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
          <label className="field" style={{ maxWidth: 260 }}>Amount to approve (₹)
            <input type="number" inputMode="decimal" value={amount} aria-describedby="amount-error"
                   aria-invalid={!!inputError}
                   onChange={(e) => { setAmount(e.target.value); setInputError(undefined) }} />
          </label>
          <span id="amount-error" className="inline-error">{inputError}</span>
        </div>
      )}

      <div className="row">
        {can('APPROVE') && <button className="btn primary" disabled={busy} onClick={approve}>Approve</button>}
        {can('DENY') && <button className="btn danger" disabled={busy} onClick={() => run(() => claimsApi.deny(claim.id))}>Deny</button>}
        {can('PAY') && <button className="btn primary" disabled={busy} onClick={() => run(() => claimsApi.pay(claim.id))}>Pay {formatMoney(claim.approvedAmount)}</button>}
        {can('CLOSE') && <button className="btn" disabled={busy} onClick={() => run(() => claimsApi.close(claim.id))}>Close claim</button>}
        {claim.allowedActions.length === 0 && <span className="label">Closed. No further actions.</span>}
      </div>
      <ErrorMessage error={error} />

      <p className="label" style={{ margin: 0, borderTop: '1px solid var(--border-soft)', paddingTop: 16 }}>
        Flow: Reported → Approved → Paid → Closed, or Reported → Denied → Closed. Denied claims are never paid.
      </p>
    </section>
  )
}
