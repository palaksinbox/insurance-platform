# Visual design

Reference mockups: the "Insurance platform UI" design canvas (Dashboard, New quote, Policy detail, Claims).
Tokens live in `frontend/src/styles/tokens.css`; nothing else hard-codes colours.

## Palette

| Token | Hex | Used for |
|-------|-----|----------|
| `--navy` | #001D39 | sidebar, main text |
| `--blue` | #0A4174 | primary buttons, links, active nav, current chart bar |
| `--steel` | #49769F | reserve |
| `--teal` / `--teal-light` | #4E8EA2 / #6EA2B3 | reserve |
| `--sky` | #7BBDE8 | chart bars, logo tile |
| `--pale` | #BDD8E9 | sidebar link text |
| `--ok-ink` on `--ok-bg` | #1F5566 on #E1EEF1 | Issued, Paid, completed steps |
| `--warn-ink` on `--warn-bg` | #8A5A00 on #FDF2DD | Due, Approved |
| `--danger-ink` on `--danger-bg` | #A12A2A on #FBEAEA | Cancelled, errors, over-target month |

Red and amber are kept for warnings only, so problems stand out from the blues.

## Type and spacing
Inter, 14 px body, 28 px page titles, 16 px section titles. Cards: white, 1 px `--border`, 12 px radius.
Touch targets at least 44 px. Text contrast at least 4.5:1.

## Screens
- **Dashboard**: 4 KPI cards, loss-ratio bars with a 70% target line, recent policies, claims awaiting decision.
- **New quote**: form left, server-calculated premium breakdown right; "Accept and bind".
- **Policy detail**: lifecycle tracker; only allowed actions shown; cover, limit, premium, risk; invoices/claims tabs; breakdown; name edit with conflict message.
- **Claims**: queue + selected claim; approve with amount validation, deny, pay, close per allowed actions.
- **Report a claim**: loss date, description, amount; backend decides cover.
