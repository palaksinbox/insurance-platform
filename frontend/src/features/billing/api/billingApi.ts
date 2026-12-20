import { http } from '../../../shared/api/httpClient'
import type { Invoice } from '../types'

export const billingApi = {
  forPolicy: (policyId: number) => http.get<Invoice[]>(`/policies/${policyId}/invoices`),
  pay: (invoiceId: number) => http.post<Invoice>(`/invoices/${invoiceId}/pay`),
}
