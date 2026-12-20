import { http } from '../../../shared/api/httpClient'
import type { Policy, PolicySummary, SubmitPolicy } from '../types'

export const policiesApi = {
  list: () => http.get<PolicySummary[]>('/policies'),
  get: (id: number) => http.get<Policy>(`/policies/${id}`),
  submit: (body: SubmitPolicy) => http.post<Policy>('/policies', body),
  quote: (id: number) => http.post<Policy>(`/policies/${id}/quote`),
  bind: (id: number) => http.post<Policy>(`/policies/${id}/bind`),
  issue: (id: number, effectiveDate: string) => http.post<Policy>(`/policies/${id}/issue`, { effectiveDate }),
  cancel: (id: number, cancellationDate: string) => http.post<Policy>(`/policies/${id}/cancel`, { cancellationDate }),
  rename: (id: number, holderName: string, version: number) =>
    http.patch<Policy>(`/policies/${id}/holder`, { holderName, version }),
}
