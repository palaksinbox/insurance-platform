import { Link } from 'react-router'
import { ErrorMessage, Loading, PageHeader, StatusBadge } from '../../../shared/ui'
import { formatDate, formatMoney, formatMoneyShort } from '../../../shared/lib/format'
import { useAsync } from '../../../shared/lib/useAsync'
import { reportsApi } from '../api/reportsApi'
import { policiesApi } from '../../policies/api/policiesApi'
import { claimsApi } from '../../claims/api/claimsApi'
import { LossRatioChart } from '../components/LossRatioChart'
import { RiskBadge } from '../../../shared/ui/RiskMeter'

export function DashboardPage() {
  const dashboard = useAsync(() => reportsApi.dashboard(), [])
  const lossRatio = useAsync(() => reportsApi.lossRatio(6), [])
  const policies = useAsync(() => policiesApi.list(), [])
  const claims = useAsync(() => claimsApi.list(), [])

  const d = dashboard.data
  const awaiting = (claims.data ?? []).filter((c) => c.status === 'REPORTED')
    .sort((a, b) => (b.risk?.score ?? -1) - (a.risk?.score ?? -1)).slice(0, 5)

  return (
    <>
      <PageHeader title="Dashboard" subtitle="Portfolio overview for this month"
                  actions={<Link className="btn primary" to="/quotes/new">New quote</Link>} />

      <ErrorMessage error={dashboard.error} />
      <div className="grid-auto">
        <div className="card">
          <div className="label">Loss ratio</div>
          <div className="kpi">{d?.lossRatioPercent == null ? '—' : `${d.lossRatioPercent}%`}</div>
          <div className="label">Target under 70%</div>
        </div>
        <div className="card">
          <div className="label">Premium written</div>
          <div className="kpi">{formatMoneyShort(d?.premiumWrittenThisMonth)}</div>
          <div className="label">Cover starting this month</div>
        </div>
        <div className="card">
          <div className="label">Open claims</div>
          <div className="kpi">{d?.openClaims ?? '—'}</div>
          <div className="label">{d ? `${d.claimsAwaitingDecision} awaiting decision` : ''}</div>
        </div>
        <div className="card">
          <div className="label">Quote to bind</div>
          <div className="kpi">{d?.quoteToBindPercent == null ? '—' : `${d.quoteToBindPercent}%`}</div>
          <div className="label">Of quotes this month</div>
        </div>
      </div>

      <section className="card" aria-labelledby="lr-title">
        <div className="page-header">
          <h2 id="lr-title">Loss ratio by month</h2>
          <span className="label">Claims paid ÷ premium earned · dashed line = 70% target</span>
        </div>
        {lossRatio.loading ? <Loading /> : <LossRatioChart months={lossRatio.data ?? []} />}
        <ErrorMessage error={lossRatio.error} />
      </section>

      <div className="row">
        <section className="card flush" style={{ flex: '1 1 420px', minWidth: 0 }}>
          <div className="card-head"><h2>Recent policies</h2><Link to="/policies">View all</Link></div>
          <div className="table-wrap">
            <table className="t">
              <thead><tr><th>Policy</th><th>Holder</th><th>Status</th><th className="num">Premium</th></tr></thead>
              <tbody>
                {(policies.data ?? []).slice(0, 5).map((p) => (
                  <tr key={p.id}>
                    <td><Link to={`/policies/${p.id}`}>{p.policyNumber ?? `Draft #${p.id}`}</Link></td>
                    <td>{p.holderName}</td>
                    <td><StatusBadge status={p.status} /></td>
                    <td className="num">{formatMoney(p.annualPremium)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            {policies.data?.length === 0 && <p className="empty">No policies yet.</p>}
          </div>
        </section>

        <section className="card flush" style={{ flex: '1 1 420px', minWidth: 0 }}>
          <div className="card-head"><h2>Claims awaiting decision · riskiest first</h2><Link to="/claims">Open queue</Link></div>
          <div className="table-wrap">
            <table className="t">
              <thead><tr><th>Claim</th><th>Risk</th><th className="num">Claimed</th></tr></thead>
              <tbody>
                {awaiting.map((c) => (
                  <tr key={c.id}>
                    <td><Link to={`/claims/${c.id}`}>{c.claimNumber}</Link></td>
                    <td>{c.risk ? <RiskBadge level={c.risk.level} score={c.risk.score} /> : <span className="label">{formatDate(c.lossDate)}</span>}</td>
                    <td className="num">{formatMoney(c.claimedAmount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            {claims.data && awaiting.length === 0 && <p className="empty">Nothing waiting.</p>}
          </div>
        </section>
      </div>
    </>
  )
}
