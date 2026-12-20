import { useEffect, useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router'
import { ErrorMessage, Loading, PageHeader, Stat, StatusBadge } from '../../../shared/ui'
import { formatDate, formatLastCoveredDay, formatMoney, titleCase } from '../../../shared/lib/format'
import { useAsync } from '../../../shared/lib/useAsync'
import { ApiError } from '../../../shared/api/httpClient'
import { policiesApi } from '../api/policiesApi'
import { LifecycleTracker } from '../components/LifecycleTracker'
import { PolicyActions } from '../components/PolicyActions'
import { PremiumBreakdownCard } from '../components/PremiumBreakdownCard'
import { InvoicesTable } from '../../billing/components/InvoicesTable'
import { claimsApi } from '../../claims/api/claimsApi'
import type { Policy } from '../types'

type Tab = 'invoices' | 'claims'

export function PolicyDetailPage() {
  const id = Number(useParams().id)
  const loaded = useAsync(() => policiesApi.get(id), [id])
  const [policy, setPolicy] = useState<Policy>()
  const [actionError, setActionError] = useState<Error>()
  const [tab, setTab] = useState<Tab>('invoices')

  useEffect(() => { if (loaded.data) setPolicy(loaded.data) }, [loaded.data])

  if (loaded.error) return <ErrorMessage error={loaded.error} />
  if (!policy) return <Loading />

  const onChanged = (updated: Policy) => { setPolicy(updated); setActionError(undefined) }
  const cover = policy.coverStart ? `${formatDate(policy.coverStart)} – ${formatLastCoveredDay(policy.coverEnd)}` : 'Not started'

  return (
    <>
      <div>
        <div className="label"><Link to="/policies">Policies</Link> / {policy.policyNumber ?? `Draft #${policy.id}`}</div>
        <PageHeader
          title={<span>{policy.policyNumber ?? `Draft #${policy.id}`} · {policy.holderName} <StatusBadge status={policy.status} /></span>}
        />
      </div>

      <section className="card" style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
        <LifecycleTracker status={policy.status} />
        <PolicyActions policy={policy} onChanged={onChanged} onError={setActionError} />
        <ErrorMessage error={actionError} />
      </section>

      <div className="grid-auto">
        <Stat label="Cover period" value={policy.cancellationDate ? `${formatDate(policy.coverStart)} – ${formatLastCoveredDay(policy.cancellationDate)} (cancelled)` : cover} />
        <Stat label="Coverage limit" value={`${formatMoney(policy.coverageLimit)} per claim`} />
        <Stat label="Annual premium" value={`${formatMoney(policy.premium?.annualPremium)} · ${titleCase(policy.paymentPlan)}`} />
        <Stat label="Risk details" value={`Age ${policy.driverAge} · ${policy.vehicleYear} car · ${policy.accidentsLast3Years} accident(s)`} />
      </div>

      <div className="row">
        <section className="card flush" style={{ flex: '2 1 480px', minWidth: 0 }}>
          <div className="tabs" role="tablist" aria-label="Policy sections">
            <button role="tab" aria-selected={tab === 'invoices'} onClick={() => setTab('invoices')}>Invoices</button>
            <button role="tab" aria-selected={tab === 'claims'} onClick={() => setTab('claims')}>Claims</button>
          </div>
          {tab === 'invoices'
            ? <InvoicesTable key={policy.status} policyId={policy.id} annualPremium={policy.premium?.annualPremium ?? null} />
            : <PolicyClaims policyId={policy.id} />}
        </section>

        <div style={{ flex: '1 1 300px', minWidth: 0, display: 'flex', flexDirection: 'column', gap: 16 }}>
          {policy.premium && (
            <PremiumBreakdownCard premium={policy.premium} driverAge={policy.driverAge}
                                  vehicleYear={policy.vehicleYear} accidents={policy.accidentsLast3Years}
                                  paymentPlan={policy.paymentPlan} />
          )}
          <RenameHolder policy={policy} onChanged={onChanged} />
        </div>
      </div>
    </>
  )
}

function PolicyClaims({ policyId }: { policyId: number }) {
  const claims = useAsync(() => claimsApi.forPolicy(policyId), [policyId])
  if (claims.loading) return <Loading what="Loading claims" />
  if (!claims.data?.length) return <p className="empty">No claims on this policy.</p>
  return (
    <div className="table-wrap">
      <table className="t">
        <thead><tr><th>Claim</th><th>Loss date</th><th>Status</th><th className="num">Claimed</th></tr></thead>
        <tbody>
          {claims.data.map((c) => (
            <tr key={c.id}>
              <td><Link to={`/claims/${c.id}`}>{c.claimNumber}</Link></td>
              <td>{formatDate(c.lossDate)}</td>
              <td><StatusBadge status={c.status} /></td>
              <td className="num">{formatMoney(c.claimedAmount)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

/** Edits send the version they were loaded at; a stale copy is rejected (optimistic locking). */
function RenameHolder({ policy, onChanged }: { policy: Policy; onChanged: (p: Policy) => void }) {
  const [name, setName] = useState(policy.holderName)
  const [message, setMessage] = useState<string>()
  const editable = policy.status !== 'CANCELLED' && policy.status !== 'EXPIRED'

  useEffect(() => setName(policy.holderName), [policy.holderName])

  if (!editable) return null

  async function save(e: FormEvent) {
    e.preventDefault()
    if (!name.trim()) { setMessage('Enter a name.'); return }
    try {
      onChanged(await policiesApi.rename(policy.id, name.trim(), policy.version))
      setMessage('Saved.')
    } catch (err) {
      setMessage(err instanceof ApiError && err.status === 409
        ? 'Someone else changed this policy. Reload the page and try again.'
        : (err as Error).message)
    }
  }

  return (
    <form className="card" onSubmit={save} style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <h2>Policyholder</h2>
      <label className="field">Name
        <input value={name} onChange={(e) => { setName(e.target.value); setMessage(undefined) }} />
      </label>
      <div className="row" style={{ alignItems: 'center' }}>
        <button className="btn small" type="submit" disabled={name.trim() === policy.holderName}>Save name</button>
        <span className="label" aria-live="polite">{message}</span>
      </div>
    </form>
  )
}
