# API contracts (`/api/v1`)

JSON in and out. Money is a number with 2 decimals; dates are `YYYY-MM-DD`.
Errors are RFC 7807 problem details: `{ "title": "...", "detail": "...", "status": 409 }`.

| Status | Meaning |
|--------|---------|
| 400 | Invalid input (validation) |
| 404 | Not found |
| 409 | Not allowed now: invalid status change, or edited by someone else |
| 422 | Rejected by policy rules: not covered, or over a limit |

## Policies

| Method | Path | Body | Returns |
|--------|------|------|---------|
| POST | `/policies` | `{holderName, driverAge, vehicleYear, accidentsLast3Years, coverageLimit, paymentPlan: "MONTHLY"\|"ANNUAL"}` | Policy (DRAFT), 201 |
| GET | `/policies` | | PolicySummary[] (newest 100) |
| GET | `/policies/{id}` | | Policy |
| POST | `/policies/{id}/quote` | | Policy (QUOTED, with `premium`) |
| POST | `/policies/{id}/bind` | | Policy (BOUND) |
| POST | `/policies/{id}/issue` | `{effectiveDate}` | Policy (ISSUED) |
| POST | `/policies/{id}/cancel` | `{cancellationDate}` | Policy (CANCELLED) |
| PATCH | `/policies/{id}/holder` | `{holderName, version}` | Policy; 409 if `version` is stale |

Policy:
```json
{
  "id": 42, "version": 3, "policyNumber": "POL-000042", "holderName": "Asha Verma",
  "product": "AUTO", "status": "ISSUED", "paymentPlan": "MONTHLY",
  "driverAge": 22, "vehicleYear": 2024, "accidentsLast3Years": 1, "coverageLimit": 300000.00,
  "premium": { "baseRate": 12000.00, "driverFactor": 1.50, "vehicleFactor": 1.00, "accidentFactor": 1.25, "annualPremium": 22500.00,
               "combinedFactor": 1.8750, "riskScore": 44, "riskLevel": "HIGH" },
  "coverStart": "2026-12-01", "coverEnd": "2027-12-01", "cancellationDate": null,
  "allowedActions": ["CANCEL"]
}
```
`allowedActions` comes from the state machine; the UI shows only these buttons.

## Billing

| Method | Path | Returns |
|--------|------|---------|
| GET | `/policies/{policyId}/invoices` | Invoice[] by installment |
| POST | `/invoices/{id}/pay` | Invoice (PAID); 409 if already paid |

Invoice: `{id, policyId, installmentNo, amount, dueDate, status: "DUE"|"PAID", paidOn}`

## Claims

| Method | Path | Body | Returns |
|--------|------|------|---------|
| POST | `/claims` | `{policyId, lossDate, description, claimedAmount}` | Claim (REPORTED), 201; 422 if not covered |
| GET | `/claims` | | Claim[] (newest 100) |
| GET | `/claims/awaiting-decision` | | Claim[] in REPORTED, highest risk score first (unscored last), max 100 |
| GET | `/claims/{id}` | | Claim |
| GET | `/policies/{policyId}/claims` | | Claim[] |
| POST | `/claims/{id}/approve` | `{amount}` | Claim (APPROVED); 422 if over claimed/limit |
| POST | `/claims/{id}/deny` | | Claim (DENIED) |
| POST | `/claims/{id}/pay` | | Claim (PAID); 409 if denied |
| POST | `/claims/{id}/close` | | Claim (CLOSED) |

Claim: `{id, claimNumber, policyId, policyNumber, lossDate, reportedOn, description, claimedAmount, approvedAmount, status, risk, allowedActions}`

`risk` (null if never assessed): `{score: 0–100, level: "LOW"|"MEDIUM"|"HIGH", reasons: [{label, points}], fastTrackEligible}`

## Reports

| Method | Path | Returns |
|--------|------|---------|
| GET | `/reports/dashboard` | `{lossRatioPercent, premiumWrittenThisMonth, openClaims, claimsAwaitingDecision, quoteToBindPercent}` |
| GET | `/reports/loss-ratio?months=6` | `[{month, claimsPaid, premiumEarned, lossRatioPercent}]` |

## Health

`GET /api/v1/health` → `{"status":"UP"}`
