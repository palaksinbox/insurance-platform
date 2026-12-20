import { http } from '../../../shared/api/httpClient'
import type { Claim, ReportClaim } from '../types'

export const claimsApi = {
  list: () => http.get<Claim[]>('/claims'),
  awaitingDecision: () => http.get<Claim[]>('/claims/awaiting-decision'),
  get: (id: number) => http.get<Claim>(`/claims/${id}`),
  forPolicy: (policyId: number) => http.get<Claim[]>(`/policies/${policyId}/claims`),
  report: (body: ReportClaim) => http.post<Claim>('/claims', body),
  approve: (id: number, amount: number) => http.post<Claim>(`/claims/${id}/approve`, { amount }),
  deny: (id: number) => http.post<Claim>(`/claims/${id}/deny`),
  pay: (id: number) => http.post<Claim>(`/claims/${id}/pay`),
  close: (id: number) => http.post<Claim>(`/claims/${id}/close`),
}
