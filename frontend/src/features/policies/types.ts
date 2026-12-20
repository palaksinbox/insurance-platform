import type { RiskLevel } from '../../shared/ui/RiskMeter'

export type PolicyStatus = 'DRAFT' | 'QUOTED' | 'BOUND' | 'ISSUED' | 'CANCELLED' | 'EXPIRED'
export type PolicyAction = 'QUOTE' | 'BIND' | 'ISSUE' | 'CANCEL'
export type PaymentPlan = 'MONTHLY' | 'ANNUAL'

export interface Premium {
  baseRate: number
  driverFactor: number
  vehicleFactor: number
  accidentFactor: number
  annualPremium: number
  combinedFactor: number
  riskScore: number
  riskLevel: RiskLevel
}

export interface Policy {
  id: number
  version: number
  policyNumber: string | null
  holderName: string
  product: string
  status: PolicyStatus
  paymentPlan: PaymentPlan
  driverAge: number
  vehicleYear: number
  accidentsLast3Years: number
  coverageLimit: number
  premium: Premium | null
  coverStart: string | null
  coverEnd: string | null
  cancellationDate: string | null
  allowedActions: PolicyAction[]
}

export interface PolicySummary {
  id: number
  policyNumber: string | null
  holderName: string
  status: PolicyStatus
  annualPremium: number | null
  coverStart: string | null
}

export interface SubmitPolicy {
  holderName: string
  driverAge: number
  vehicleYear: number
  accidentsLast3Years: number
  coverageLimit: number
  paymentPlan: PaymentPlan
}
