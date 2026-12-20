# Domain rules

Every rule below is enforced in a domain class and covered by a test.

## Policy

| Rule | Where | Test |
|------|-------|------|
| Lifecycle: DRAFT → QUOTED (re-quote allowed) → BOUND → ISSUED → CANCELLED / EXPIRED; BOUND → CANCELLED | `PolicyStatus` | `PolicyStatusTest` |
| No step can be skipped (e.g. DRAFT → ISSUED) | `Policy.moveTo` | `PolicyTest.cannotSkipSteps` |
| Holder name required; coverage limit positive; driver 18–100; vehicle year ≥ 1980; accidents ≥ 0 | `Policy`, `RiskProfile` | `PolicyTest`, `AutoRatingStrategyTest` |
| Issuing starts one year of cover from the effective date and assigns `POL-000042`-style numbers | `Policy.issue`, `CoverPeriod`, `PolicyNumber` | `PolicyTest` |
| Cancellation date cannot be before cover starts; cover ends on the cancellation date | `Policy.cancel`, `CoverPeriod.endingNoLaterThan` | `PolicyTest`, `CoverPeriodTest` |
| Cancelled/expired policies cannot be edited | `Policy.rename` | `PolicyTest` |
| An edit made from an old version is rejected | `Policy.rename` + `@Version` | `LostUpdateIT` |

## Rating (Auto)

Premium = ₹12,000 × driver factor × vehicle factor × accident factor, rounded once to the paisa.

| Factor | Value |
|--------|-------|
| Driver under 25 | 1.50 |
| Driver over 60 | 1.20 |
| Otherwise | 1.00 |
| Vehicle older than 10 years | 1.15 |
| Each accident in the last 3 years | +0.25 |

Example: age 22, 2024 car, 1 accident → 12,000 × 1.50 × 1.00 × 1.25 = **₹22,500**.
Contract for every strategy, checked exhaustively over all 42,911 age × vehicle year × accident combinations: positive premium; premium = base × factors; more accidents never cheaper (`RatingStrategyContract`).

## Billing

| Rule | Where | Test |
|------|-------|------|
| ANNUAL = 1 invoice, MONTHLY = 12, one month apart from cover start | `PaymentPlan`, `Invoice.schedule` | `InvoiceTest` |
| Installments add up to exactly the premium; remainder paise on the last | `Money.split` | `InstallmentPropertiesTest` (100,000 random premiums × each plan) |
| Invoices are created in the issuing transaction | `BillingService` | `IssueRollbackIT` |
| A repeated `PolicyIssued` creates no duplicates | existence check + unique constraint | `BillingEventsIT` |
| A paid invoice cannot be paid again | `InvoiceStatus` | `InvoiceTest` |

## Claims

| Rule | Where | Test |
|------|-------|------|
| A claim is accepted only if the policy covered the **date of loss** | `Claim.report` + `PolicyService.coverageOn` | `ClaimTest`, `ClaimFlowIT` |
| Loss date cannot be in the future | `Claim.report` | `ClaimTest` |
| Approved amount ≤ amount claimed and ≤ coverage limit | `Claim.approve` | `ClaimTest`, `ClaimFlowIT` |
| REPORTED → APPROVED → PAID → CLOSED, or REPORTED → DENIED → CLOSED | `ClaimStatus` | `ClaimTest` |
| A denied claim is never paid | `ClaimStatus` | `ClaimTest`, `ClaimFlowIT` |

## Risk (advisory, never decides)

**Claim triage**, scored once when the claim is reported and stored with it (`ClaimRiskAssessor`, `ClaimRiskAssessorTest`):

| Signal | Points |
|--------|--------|
| Loss within 30 days of cover starting / within 90 days | +30 / +15 |
| Claimed ≥ 50% of coverage limit / ≥ 20% | +30 / +15 |
| Reported more than 30 days after the loss / more than 7 days | +20 / +10 |
| 2+ earlier claims on the policy / 1 earlier claim | +20 / +10 |

Score capped at 100: 0–29 LOW, 30–59 MEDIUM, 60–100 HIGH. **Fast-track eligible** = LOW and claimed ≤ ₹10,000.
The score never changes a claim's status; the adjuster decides.

**Pricing risk** of a policy (`PremiumBreakdown`): combined factor = driver × vehicle × accident factor.
Under ×1.20 LOW, under ×1.80 MEDIUM, otherwise HIGH; score = (factor − 1) × 50, capped at 100.

## Reporting

Loss ratio for a month = claims paid on losses in that month ÷ premium earned in that month,
where premium earned = annual premium ÷ 12 for each policy in force during the month (`ReportingIT`).
