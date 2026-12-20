import type { RiskLevel } from '../../shared/ui/RiskMeter'

export type ClaimStatus = 'REPORTED' | 'APPROVED' | 'DENIED' | 'PAID' | 'CLOSED'
export type ClaimAction = 'APPROVE' | 'DENY' | 'PAY' | 'CLOSE'

export interface ClaimRisk {
  score: number
  level: RiskLevel
  reasons: { label: string; points: number }[]
  fastTrackEligible: boolean
}

export interface Claim {
  id: number
  claimNumber: string
  policyId: number
  policyNumber: string | null
  lossDate: string
  reportedOn: string
  description: string
  claimedAmount: number
  approvedAmount: number | null
  status: ClaimStatus
  risk: ClaimRisk | null
  allowedActions: ClaimAction[]
}

export interface ReportClaim {
  policyId: number
  lossDate: string
  description: string
  claimedAmount: number
}
