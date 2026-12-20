import { http } from '../../../shared/api/httpClient'
import type { Dashboard, MonthlyLossRatio } from '../types'

export const reportsApi = {
  dashboard: () => http.get<Dashboard>('/reports/dashboard'),
  lossRatio: (months = 6) => http.get<MonthlyLossRatio[]>(`/reports/loss-ratio?months=${months}`),
}
