import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { ErrorMessage, PageHeader } from '../../../shared/ui'
import { formatDate, formatLastCoveredDay, todayIso } from '../../../shared/lib/format'
import { useAsync } from '../../../shared/lib/useAsync'
import { policiesApi } from '../../policies/api/policiesApi'
import { claimsApi } from '../api/claimsApi'

/** First notice of loss. The backend decides cover based on the loss date. */
export function ReportClaimPage() {
  const navigate = useNavigate()
  const policyId = Number(useSearchParams()[0].get('policyId'))
  const policy = useAsync(() => policiesApi.get(policyId), [policyId])

  const [lossDate, setLossDate] = useState(todayIso())
  const [description, setDescription] = useState('')
  const [amount, setAmount] = useState('')
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [apiError, setApiError] = useState<Error>()
  const [busy, setBusy] = useState(false)

  if (!policyId) return <p>Open a policy and choose “Report a claim”. <Link to="/policies">Go to policies</Link></p>

  async function submit(e: FormEvent) {
    e.preventDefault()
    const found: Record<string, string> = {}
    if (!lossDate) found.lossDate = 'Enter the date of the loss.'
    else if (lossDate > todayIso()) found.lossDate = 'The loss date cannot be in the future.'
    if (!description.trim()) found.description = 'Describe what happened.'
    if (!(Number(amount) > 0)) found.amount = 'Enter an amount above zero.'
    setErrors(found)
    if (Object.keys(found).length) return

    setBusy(true)
    setApiError(undefined)
    try {
      const claim = await claimsApi.report({ policyId, lossDate, description: description.trim(), claimedAmount: Number(amount) })
      navigate(`/claims/${claim.id}`)
    } catch (err) {
      setApiError(err as Error)
      setBusy(false)
    }
  }

  const p = policy.data
  return (
    <>
      <PageHeader title="Report a claim"
                  subtitle={p ? `${p.policyNumber ?? 'Policy'} · ${p.holderName} · cover ${formatDate(p.coverStart)} – ${formatLastCoveredDay(p.cancellationDate ?? p.coverEnd)}` : ' '} />
      <ErrorMessage error={policy.error} />
      <form className="card" onSubmit={submit} noValidate style={{ maxWidth: 640, display: 'flex', flexDirection: 'column', gap: 16 }}>
        <label className="field">Date of loss
          <input type="date" value={lossDate} max={todayIso()} onChange={(e) => setLossDate(e.target.value)}
                 aria-invalid={!!errors.lossDate} aria-describedby="loss-error" />
          <span id="loss-error" className="inline-error">{errors.lossDate}</span>
        </label>
        <label className="field">What happened
          <input value={description} maxLength={500} onChange={(e) => setDescription(e.target.value)}
                 aria-invalid={!!errors.description} aria-describedby="desc-error" />
          <span id="desc-error" className="inline-error">{errors.description}</span>
        </label>
        <label className="field">Amount claimed (₹)
          <input type="number" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)}
                 aria-invalid={!!errors.amount} aria-describedby="amount-error" />
          <span id="amount-error" className="inline-error">{errors.amount}</span>
        </label>
        <ErrorMessage error={apiError} />
        <div className="row">
          <button className="btn primary" type="submit" disabled={busy}>{busy ? 'Submitting…' : 'Submit claim'}</button>
          <Link className="btn" to={`/policies/${policyId}`}>Cancel</Link>
        </div>
      </form>
    </>
  )
}
