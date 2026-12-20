import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { ErrorMessage, PageHeader } from '../../../shared/ui'
import { policiesApi } from '../../policies/api/policiesApi'
import { PremiumBreakdownCard } from '../../policies/components/PremiumBreakdownCard'
import type { PaymentPlan, Policy } from '../../policies/types'

const LIMITS = [200_000, 300_000, 500_000]
const THIS_YEAR = new Date().getFullYear()

interface Form {
  holderName: string
  driverAge: string
  vehicleYear: string
  accidentsLast3Years: string
  coverageLimit: number
  paymentPlan: PaymentPlan
}

const EMPTY: Form = {
  holderName: '', driverAge: '', vehicleYear: String(THIS_YEAR - 2), accidentsLast3Years: '0',
  coverageLimit: 300_000, paymentPlan: 'MONTHLY',
}

/** Checks the form before anything is sent; returns a message per invalid field. */
function validate(f: Form): Partial<Record<keyof Form, string>> {
  const errors: Partial<Record<keyof Form, string>> = {}
  const age = Number(f.driverAge)
  const year = Number(f.vehicleYear)
  const accidents = Number(f.accidentsLast3Years)
  if (!f.holderName.trim()) errors.holderName = 'Enter the policyholder’s name.'
  if (!Number.isInteger(age) || age < 18 || age > 100) errors.driverAge = 'Age must be between 18 and 100.'
  if (!Number.isInteger(year) || year < 1980 || year > THIS_YEAR + 1) errors.vehicleYear = `Year must be 1980–${THIS_YEAR + 1}.`
  if (!Number.isInteger(accidents) || accidents < 0 || accidents > 20) errors.accidentsLast3Years = 'Enter 0–20.'
  return errors
}

export function NewQuotePage() {
  const navigate = useNavigate()
  const [form, setForm] = useState<Form>(EMPTY)
  const [errors, setErrors] = useState<Partial<Record<keyof Form, string>>>({})
  const [quote, setQuote] = useState<Policy>()
  const [busy, setBusy] = useState(false)
  const [apiError, setApiError] = useState<Error>()

  const set = <K extends keyof Form>(key: K, value: Form[K]) => {
    setForm((f) => ({ ...f, [key]: value }))
    setErrors((e) => ({ ...e, [key]: undefined }))
    setQuote(undefined) // details changed: the old price no longer applies
  }

  async function getPrice(e: FormEvent) {
    e.preventDefault()
    const found = validate(form)
    setErrors(found)
    if (Object.keys(found).length > 0) return

    setBusy(true)
    setApiError(undefined)
    try {
      const draft = await policiesApi.submit({
        holderName: form.holderName.trim(),
        driverAge: Number(form.driverAge),
        vehicleYear: Number(form.vehicleYear),
        accidentsLast3Years: Number(form.accidentsLast3Years),
        coverageLimit: form.coverageLimit,
        paymentPlan: form.paymentPlan,
      })
      setQuote(await policiesApi.quote(draft.id))
    } catch (err) {
      setApiError(err as Error)
    } finally {
      setBusy(false)
    }
  }

  async function bind() {
    if (!quote) return
    setBusy(true)
    try {
      const bound = await policiesApi.bind(quote.id)
      navigate(`/policies/${bound.id}`)
    } catch (err) {
      setApiError(err as Error)
      setBusy(false)
    }
  }

  const fieldError = (key: keyof Form) =>
    errors[key] ? <span className="inline-error" id={`${key}-error`}>{errors[key]}</span> : null

  return (
    <>
      <PageHeader title="New auto quote"
                  subtitle="Enter the driver and vehicle, get a price with its breakdown, then bind it." />

      <div className="row">
        <form className="card" onSubmit={getPrice} noValidate
              style={{ flex: '2 1 420px', minWidth: 0, display: 'flex', flexDirection: 'column', gap: 24 }}>
          <fieldset style={{ border: 0, margin: 0, padding: 0 }} className="form-grid">
            <legend><h2 style={{ marginBottom: 16 }}>Driver</h2></legend>
            <label className="field">Policyholder name
              <input value={form.holderName} onChange={(e) => set('holderName', e.target.value)}
                     aria-invalid={!!errors.holderName} aria-describedby="holderName-error" />
              {fieldError('holderName')}
            </label>
            <label className="field">Driver age
              <input type="number" inputMode="numeric" value={form.driverAge}
                     onChange={(e) => set('driverAge', e.target.value)}
                     aria-invalid={!!errors.driverAge} aria-describedby="driverAge-error" />
              {fieldError('driverAge')}
            </label>
            <label className="field">Accidents in last 3 years
              <input type="number" inputMode="numeric" value={form.accidentsLast3Years}
                     onChange={(e) => set('accidentsLast3Years', e.target.value)}
                     aria-invalid={!!errors.accidentsLast3Years} aria-describedby="accidentsLast3Years-error" />
              {fieldError('accidentsLast3Years')}
            </label>
          </fieldset>

          <fieldset style={{ border: 0, margin: 0, padding: 0 }} className="form-grid">
            <legend><h2 style={{ marginBottom: 16 }}>Vehicle and cover</h2></legend>
            <label className="field">Vehicle year
              <input type="number" inputMode="numeric" value={form.vehicleYear}
                     onChange={(e) => set('vehicleYear', e.target.value)}
                     aria-invalid={!!errors.vehicleYear} aria-describedby="vehicleYear-error" />
              {fieldError('vehicleYear')}
            </label>
            <label className="field">Coverage limit
              <select value={form.coverageLimit} onChange={(e) => set('coverageLimit', Number(e.target.value))}>
                {LIMITS.map((l) => <option key={l} value={l}>₹{l.toLocaleString('en-IN')}</option>)}
              </select>
            </label>
            <div className="field">Payment plan
              <div className="segmented">
                {(['MONTHLY', 'ANNUAL'] as const).map((plan) => (
                  <button key={plan} type="button" className="btn" aria-pressed={form.paymentPlan === plan}
                          onClick={() => set('paymentPlan', plan)}>
                    {plan === 'MONTHLY' ? 'Monthly' : 'Annual'}
                  </button>
                ))}
              </div>
            </div>
          </fieldset>

          <ErrorMessage error={apiError} />
          <div><button className="btn primary" type="submit" disabled={busy}>{busy ? 'Pricing…' : 'Get price'}</button></div>
        </form>

        <div style={{ flex: '1 1 300px', minWidth: 0 }}>
          {quote?.premium ? (
            <PremiumBreakdownCard premium={quote.premium} driverAge={quote.driverAge}
                                  vehicleYear={quote.vehicleYear} accidents={quote.accidentsLast3Years}
                                  paymentPlan={quote.paymentPlan}>
              <button className="btn primary" onClick={bind} disabled={busy}>Accept and bind</button>
            </PremiumBreakdownCard>
          ) : (
            <div className="card"><p className="label" style={{ margin: 0 }}>The price and how it was calculated appear here.</p></div>
          )}
        </div>
      </div>
    </>
  )
}
