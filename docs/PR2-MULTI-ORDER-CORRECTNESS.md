# PR2 — Multi-order correctness and delivery OTP boundary

**Status:** IMPLEMENTATION COMPLETE — merged as PR #477. Exact-head frontend, backend, browser E2E/read-only smoke and security CI checks passed. Follow-up hardening items are listed separately below and do not mean the PR2 scope is unmerged.

**Baseline:** merged PR1 commit `dd5a4cdc396dff5434cd1c360a67a1f1012ae2c6`  
**Scope:** Buyer checkout grouping invariants, delivery OTP exposure boundary, regression coverage and API contract documentation.  
**Out of scope:** portal redesign, database/schema migrations, payment/tax rule changes, provider configuration, deployment and shared business-data mutation.

## Implemented
- Grouped delivery checkout objects replace delivery OTP with an empty value in both the buyer group and nested child snapshots.
- Store-pickup and ungrouped orders remain standalone.
- Group status remains the least-progressed non-cancelled child; all-cancelled groups remain cancelled.
- All seller child orders in a delivery checkout share one handover OTP so the combined rider job can complete atomically.
- Authenticated buyer tracking returns that shared OTP only at PICKED_UP or OUT_FOR_DELIVERY.
- Delivery checkout placement responses carry an empty OTP; the authenticated buyer fetches the delivery OTP through live tracking at handover. STORE_PICKUP retains its separate pickup confirmation OTP contract.
- Regression tests cover every pair of active fulfilment statuses, cancellation mixtures, store pickup, ungrouped orders, aggregate totals, child identity, shared child OTP and OTP non-propagation.
- Backend tests cover pre-handover denial and handover-stage OTP delivery.

## Preserved invariants
- Backend remains authoritative for identity, seller ownership, payment, persisted totals and lifecycle transitions.
- Seller order records remain separate and seller-owned.
- Seller-direct payments and seller-executed refunds remain unchanged.
- No OTP is added to seller order DTOs, order history DTOs or logs.
- No schema, migration, Oracle data, secrets, hosting or runtime configuration changes.

## Verification completed on exact PR head

- [x] Frontend checks and grouping regression suite passed.
- [x] Backend tests passed.
- [x] Browser E2E and read-only staging smoke checks passed.
- [x] Docker/image, complexity, dependency, CodeQL and OWASP ZAP checks passed.

## Follow-up hardening (outside PR2 completion)
- Frontend TypeScript checks, grouping tests and production build.
- Backend focused tests and full backend verification suite.
- Browser lifecycle E2E: no OTP at placement/pre-handover; buyer receives it at pickup; invalid OTP fails; valid OTP completes once; post-delivery tracking hides OTP.
- Security scans and read-only staging smoke checks.
- Mutating E2E only against designated staging with run-scoped synthetic fixtures.

## Follow-up matrix
| Area | PR2 evidence | Remaining verification |
|---|---|---|
| Mixed status | All active status pairs tested | Runtime group lifecycle E2E |
| Store pickup | Explicit standalone regression | Pickup-specific lifecycle E2E |
| Aggregate totals | Deterministic child snapshot sums tested | Confirm persisted snapshots in staging |
| Seller ownership | Existing server checks preserved | Expand cross-seller IDOR tests across every mutation endpoint |
| UPI / COD | No behavior changes | Existing payment regressions and lifecycle E2E |
| OTP | Delivery OTP withheld until handover; store-pickup OTP contract preserved | Browser/API negative-stage E2E |
| Returns / adjustments | No code change | Dedicated multi-seller partial-return/refund matrix |
| Idempotency / concurrency | No code change | Extend checkout, cancellation and payment replay tests |

No deployment or database migration was performed by this PR. The later project deployment state is documented in [Current state](CURRENT-STATE.md).
