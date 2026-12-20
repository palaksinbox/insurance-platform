import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { ErrorMessage, Loading, PageHeader, StatusBadge } from '../../../shared/ui'
import { formatMoney } from '../../../shared/lib/format'
import { useAsync } from '../../../shared/lib/useAsync'
import { claimsApi } from '../api/claimsApi'
import { ClaimDetail } from '../components/ClaimDetail'
import { RiskBadge } from '../../../shared/ui/RiskMeter'
import type { Claim } from '../types'

/** Adjuster queue on the left, the selected claim on the right (/claims/:id). */
export function ClaimsPage() {
  const navigate = useNavigate()
  const { id } = useParams()
  const selectedId = id ? Number(id) : undefined
  const queue = useAsync(() => claimsApi.list(), [])
  const [claims, setClaims] = useState<Claim[]>([])

  useEffect(() => { if (queue.data) setClaims(queue.data) }, [queue.data])

  const selected = claims.find((c) => c.id === selectedId)
  const replace = (updated: Claim) => setClaims((list) => list.map((c) => (c.id === updated.id ? updated : c)))

  return (
    <>
      <PageHeader title="Claims" subtitle="Adjuster queue · every action follows the claim’s allowed transitions" />
      <ErrorMessage error={queue.error} />
      <div className="row">
        <section className="card flush" style={{ flex: '1 1 380px', minWidth: 0 }}>
          <div className="card-head"><h2>Queue</h2></div>
          {queue.loading ? <Loading /> : (
            <div className="table-wrap">
              <table className="t">
                <thead><tr><th>Claim</th><th>Status</th><th>Risk</th><th className="num">Claimed</th></tr></thead>
                <tbody>
                  {claims.map((c) => (
                    <tr key={c.id} className={`clickable${c.id === selectedId ? ' selected' : ''}`}
                        onClick={() => navigate(`/claims/${c.id}`)}>
                      <td>
                        <a href={`/claims/${c.id}`} onClick={(e) => { e.preventDefault(); navigate(`/claims/${c.id}`) }}
                           style={{ fontWeight: 500 }}>{c.claimNumber}</a>
                        <div className="label">{c.policyNumber}</div>
                      </td>
                      <td><StatusBadge status={c.status} /></td>
                      <td>{c.risk ? <RiskBadge level={c.risk.level} score={c.risk.score} /> : <span className="label">—</span>}</td>
                      <td className="num">{formatMoney(c.claimedAmount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {claims.length === 0 && <p className="empty">No claims yet. Report one from an issued policy.</p>}
            </div>
          )}
        </section>

        <div style={{ flex: '1.4 1 420px', minWidth: 0 }}>
          {selected
            ? <ClaimDetail key={selected.id} claim={selected} onChanged={replace} />
            : <div className="card"><p className="label" style={{ margin: 0 }}>Select a claim to review it.</p></div>}
        </div>
      </div>
    </>
  )
}
