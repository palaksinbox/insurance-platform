import { Link, useNavigate } from 'react-router'
import { ErrorMessage, Loading, PageHeader, StatusBadge } from '../../../shared/ui'
import { formatDate, formatMoney } from '../../../shared/lib/format'
import { useAsync } from '../../../shared/lib/useAsync'
import { policiesApi } from '../api/policiesApi'

export function PolicyListPage() {
  const navigate = useNavigate()
  const policies = useAsync(() => policiesApi.list(), [])

  return (
    <>
      <PageHeader title="Policies" subtitle="The 100 most recent, newest first"
                  actions={<Link className="btn primary" to="/quotes/new">New quote</Link>} />
      <ErrorMessage error={policies.error} />
      <section className="card flush">
        {policies.loading ? <Loading /> : (
          <div className="table-wrap">
            <table className="t">
              <thead>
                <tr><th>Policy</th><th>Holder</th><th>Status</th><th>Cover starts</th><th className="num">Annual premium</th></tr>
              </thead>
              <tbody>
                {(policies.data ?? []).map((p) => (
                  <tr key={p.id} className="clickable" onClick={() => navigate(`/policies/${p.id}`)}>
                    <td><Link to={`/policies/${p.id}`}>{p.policyNumber ?? `Draft #${p.id}`}</Link></td>
                    <td>{p.holderName}</td>
                    <td><StatusBadge status={p.status} /></td>
                    <td>{formatDate(p.coverStart)}</td>
                    <td className="num">{formatMoney(p.annualPremium)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            {policies.data?.length === 0 && <p className="empty">No policies yet. Start with a new quote.</p>}
          </div>
        )}
      </section>
    </>
  )
}
