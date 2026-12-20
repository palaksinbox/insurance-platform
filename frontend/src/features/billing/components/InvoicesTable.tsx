import { useState } from 'react'
import { ErrorMessage, Loading, StatusBadge } from '../../../shared/ui'
import { formatDate, formatMoney } from '../../../shared/lib/format'
import { useAsync } from '../../../shared/lib/useAsync'
import { billingApi } from '../api/billingApi'

/** A policy's installments with a running check that they add up to the premium. */
export function InvoicesTable({ policyId, annualPremium }: { policyId: number; annualPremium: number | null }) {
  const invoices = useAsync(() => billingApi.forPolicy(policyId), [policyId])
  const [payError, setPayError] = useState<Error>()
  const [paying, setPaying] = useState<number>()

  if (invoices.loading && !invoices.data) return <Loading what="Loading invoices" />
  const list = invoices.data ?? []
  if (list.length === 0) return <p className="empty">Invoices are created when the policy is issued.</p>

  // add in paise to avoid floating-point drift in the display check
  const totalPaise = list.reduce((sum, i) => sum + Math.round(i.amount * 100), 0)
  const matches = annualPremium !== null && totalPaise === Math.round(annualPremium * 100)
  const paid = list.filter((i) => i.status === 'PAID').length
  const nextDue = list.find((i) => i.status === 'DUE')

  async function pay(id: number) {
    setPaying(id)
    setPayError(undefined)
    try {
      await billingApi.pay(id)
      invoices.reload()
    } catch (e) {
      setPayError(e as Error)
    } finally {
      setPaying(undefined)
    }
  }

  return (
    <>
      <ErrorMessage error={invoices.error ?? payError} />
      <div className="table-wrap">
        <table className="t">
          <thead>
            <tr><th>#</th><th>Due date</th><th>Status</th><th className="num">Amount</th><th className="num">Action</th></tr>
          </thead>
          <tbody>
            {list.map((i) => (
              <tr key={i.id}>
                <td>{i.installmentNo}</td>
                <td>{formatDate(i.dueDate)}</td>
                <td><StatusBadge status={i.status} /></td>
                <td className="num">{formatMoney(i.amount)}</td>
                <td className="num">
                  {i.id === nextDue?.id
                    ? <button className="btn small" disabled={paying !== undefined} onClick={() => pay(i.id)}>
                        {paying === i.id ? 'Paying…' : 'Pay'}
                      </button>
                    : i.status === 'PAID' ? <span className="label">Paid {formatDate(i.paidOn)}</span> : '—'}
                </td>
              </tr>
            ))}
          </tbody>
          <tfoot>
            <tr>
              <th scope="row" style={{ textAlign: 'left' }}>Total</th>
              <td>{list.length} invoices</td>
              <td>{paid} paid</td>
              <td className="num">{formatMoney(totalPaise / 100)}</td>
              <td className="num" style={{ color: matches ? 'var(--ok-ink)' : 'var(--danger-ink)', fontWeight: 400 }}>
                {matches ? '= premium' : '≠ premium'}
              </td>
            </tr>
          </tfoot>
        </table>
      </div>
    </>
  )
}
