# Requirements (v1)

## Users
- **Customer / agent**: gets a quote, accepts it, sees the policy and its invoices, reports a claim.
- **Adjuster**: reviews claims, approves (up to limits), denies, pays and closes them.
- **Manager**: watches loss ratio, premium written, open claims and conversion.

## Functional
1. Quote an auto policy from driver age, vehicle year, accidents, coverage limit and payment plan, showing the price breakdown.
2. Bind, issue (choosing a start date) and cancel (choosing a date) a policy; re-quote while quoted.
3. Issuing creates invoices automatically: 1 (annual) or 12 (monthly). Invoices can be paid in order.
4. Report a claim against a policy; reject it if the policy did not cover the date of loss.
5. Approve (amount ≤ claimed and ≤ limit), deny, pay and close claims.
6. Dashboard: loss ratio (this month and 6-month trend), premium written, open claims, quote-to-bind.
7. Edit the policyholder's name safely when two people edit at once.

## Non-functional
- Money is exact to the paisa; invoices always sum to the premium.
- No invalid status change is possible through the API or the UI.
- Concurrent edits never silently overwrite each other.
- Database schema is versioned (Flyway); integration tests run on real PostgreSQL.
- One command (`mvn verify`) runs every backend test.
- Runs as one Docker image plus a PostgreSQL database.

## Out of scope (v1)
Authentication, Home product, automatic expiry job, payment gateway, notifications, ML.
