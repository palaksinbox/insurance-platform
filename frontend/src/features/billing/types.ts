export interface Invoice {
  id: number
  policyId: number
  installmentNo: number
  amount: number
  dueDate: string
  status: 'DUE' | 'PAID'
  paidOn: string | null
}
