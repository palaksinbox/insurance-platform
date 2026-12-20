import type { ReactNode } from 'react'
import { formatMoney } from '../../../shared/lib/format'
import { RiskMeter } from '../../../shared/ui/RiskMeter'
import type { PaymentPlan, Premium } from '../types'

interface Props {
  premium: Premium
  driverAge: number
  vehicleYear: number
  accidents: number
  paymentPlan: PaymentPlan
  children?: ReactNode
}

/** The price and why: base rate × each factor, exactly as the backend calculated it. */
export function PremiumBreakdownCard({ premium, driverAge, vehicleYear, accidents, paymentPlan, children }: Props) {
  const monthly = Math.floor((premium.annualPremium / 12) * 100) / 100
  return (
    <aside className="card" aria-label="Premium breakdown" style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
      <h2>Premium breakdown</h2>
      <dl style={{ margin: 0, display: 'grid', gridTemplateColumns: '1fr auto', rowGap: 10 }}>
        <dt className="label">Base rate</dt><dd style={{ margin: 0 }}>{formatMoney(premium.baseRate)}</dd>
        <dt className="label">Driver age {driverAge}</dt><dd style={{ margin: 0 }}>× {premium.driverFactor.toFixed(2)}</dd>
        <dt className="label">Vehicle from {vehicleYear}</dt><dd style={{ margin: 0 }}>× {premium.vehicleFactor.toFixed(2)}</dd>
        <dt className="label">{accidents} accident(s) in 3 years</dt><dd style={{ margin: 0 }}>× {premium.accidentFactor.toFixed(2)}</dd>
      </dl>
      <div style={{ borderTop: '1px solid var(--border)', paddingTop: 16 }}>
        <div className="label" style={{ marginBottom: 8 }}>Pricing risk</div>
        <RiskMeter score={premium.riskScore} level={premium.riskLevel} bands={[10, 40]}
                   caption={`All factors combined: × ${premium.combinedFactor.toFixed(2)} on the base rate`} />
      </div>
      <div style={{ borderTop: '1px solid var(--border)', paddingTop: 16 }}>
        <div className="label">Annual premium</div>
        <div className="kpi">{formatMoney(premium.annualPremium)}</div>
        <div className="label">
          {paymentPlan === 'MONTHLY' ? `12 monthly invoices of about ${formatMoney(monthly)}` : 'One invoice, paid upfront'}
        </div>
      </div>
      {children}
    </aside>
  )
}
