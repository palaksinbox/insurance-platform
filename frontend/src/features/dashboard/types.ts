export interface Dashboard {
  lossRatioPercent: number | null
  premiumWrittenThisMonth: number
  openClaims: number
  claimsAwaitingDecision: number
  quoteToBindPercent: number | null
}

export interface MonthlyLossRatio {
  month: string
  claimsPaid: number
  premiumEarned: number
  lossRatioPercent: number | null
}
