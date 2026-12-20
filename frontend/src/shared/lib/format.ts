const rupees = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 })
const rupeesWhole = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 })

/** ₹22,500 or ₹1,875.50; amounts arrive from the API as numbers with 2 decimals. */
export function formatMoney(amount: number | null | undefined): string {
  if (amount === null || amount === undefined) return '—'
  return Number.isInteger(amount) ? rupeesWhole.format(amount) : rupees.format(amount)
}

/** Compact lakh/crore style for dashboards: ₹18.4L */
export function formatMoneyShort(amount: number | null | undefined): string {
  if (amount === null || amount === undefined) return '—'
  if (amount >= 1_00_00_000) return `₹${(amount / 1_00_00_000).toFixed(1)}Cr`
  if (amount >= 1_00_000) return `₹${(amount / 1_00_000).toFixed(1)}L`
  return formatMoney(amount)
}

const dateFmt = new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', year: 'numeric' })

/** "2026-12-01" -> "01 Dec 2026". Dates are calendar dates, so no timezone shifting. */
export function formatDate(iso: string | null | undefined): string {
  if (!iso) return '—'
  const [y, m, d] = iso.split('-').map(Number)
  return dateFmt.format(new Date(y, m - 1, d))
}

export function monthLabel(iso: string): string {
  const [y, m] = iso.split('-').map(Number)
  return new Intl.DateTimeFormat('en-GB', { month: 'short' }).format(new Date(y, m - 1, 1))
}

/** Today as "YYYY-MM-DD" in the user's local calendar. */
export function todayIso(): string {
  const now = new Date()
  const mm = String(now.getMonth() + 1).padStart(2, '0')
  const dd = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${mm}-${dd}`
}

export function titleCase(status: string): string {
  return status.charAt(0) + status.slice(1).toLowerCase()
}

/** Cover end dates are exclusive ("until"); people expect the last day they are covered. */
export function formatLastCoveredDay(exclusiveEnd: string | null | undefined): string {
  if (!exclusiveEnd) return '—'
  const [y, m, d] = exclusiveEnd.split('-').map(Number)
  return dateFmt.format(new Date(y, m - 1, d - 1))
}
