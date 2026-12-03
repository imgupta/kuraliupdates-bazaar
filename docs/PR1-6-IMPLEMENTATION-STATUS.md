# PR1–PR6 implementation status

**Overall status: IMPLEMENTATION COMPLETE — all six planned workstreams are merged into `main`.**

This document records the six-step Buyer/Seller portal implementation plan, the actual GitHub PRs used to deliver it, what changed, and what remains outside implementation completion.

## Delivery map

| Plan phase | GitHub PR | Status | Delivered scope |
|---|---|---|---|
| PR1 | [#476 — Shared UI foundation and Buyer/Seller multi-order audit](https://github.com/imgupta/kuraliupdates-bazaar/pull/476) | Merged | Shared semantic design tokens, backward-compatible Seller token aliases, INR/date formatters with regression tests, route/component boundary inventory and source-backed multi-order audit. No routes, API/DTOs, database, provider or hosting behavior changed. |
| PR2 | [#477 — Multi-order correctness and delivery OTP boundary](https://github.com/imgupta/kuraliupdates-bazaar/pull/477) | Merged | Exhaustive grouped-order status/cancellation/store-pickup/aggregate tests; delivery OTP removed from grouped/list snapshots and exposed through authenticated live tracking only at the allowed handover stages; shared OTP retained for combined delivery child orders; Store Pickup OTP contract preserved. |
| PR3 | [#480 — Buyer plan PR3 + PR4 implementation](https://github.com/imgupta/kuraliupdates-bazaar/pull/480) | Merged | Buyer discovery, catalogue, product details, seller comparison, bargaining, saved lists, cart and checkout moved into bounded feature modules; shared UI primitives and INR formatting; synchronous duplicate-submit guard; server-confirmed checkout receipt; multi-store pickup rows preserved independently. |
| PR4 | [#480 — Buyer plan PR3 + PR4 implementation](https://github.com/imgupta/kuraliupdates-bazaar/pull/480) | Merged | Buyer account/profile/address/order history/help modules; shared seller-suborder projection across history, receipt, tracking and Seller order cards; per-seller payment/issue/return/adjustment presentation; revised payable display after seller cancellation; group cancellation eligibility and tracking OTP input isolation. |
| PR5 | [#485 — Seller Portal PR5 + PR6 consolidated](https://github.com/imgupta/kuraliupdates-bazaar/pull/485) | Merged | Seller portal header and product form extracted; all 11 workspaces lazy-loaded; common accessible loading/error recovery boundary; responsive/mobile-first layout improvements; regression tests and Seller documentation updates. |
| PR6 | [#485 — Seller Portal PR5 + PR6 consolidated](https://github.com/imgupta/kuraliupdates-bazaar/pull/485) | Merged | Completed Seller workspace decomposition and lazy loading across Overview, Orders, Inventory, Payments, Returns, Complaints, Purchase invoices, Billing, Discounts, Buyer chats and Store settings; preserved route, tab IDs, session key, API contracts, server authorization and business actions. |

## Merged commits

| PR | Merge commit | Merged |
|---|---|---|
| #476 | `dd5a4cdc396dff5434cd1c360a67a1f1012ae2c6` | 1 Dec 2026 |
| #477 | `dc8a2e3fec8f55a6ed8826568bc268a7ee8ece81` | 1 Dec 2026 |
| #480 | `01eb2619f59003d0b54641062bfd40d06adc1aad` | 1 Dec 2026 |
| #485 | `d22423ccfa674abba98773b0846405babadccfb1` | 3 Dec 2026 |

PR #481 was an earlier Seller workstream branch targeting the Buyer branch; it was closed without merge and superseded by consolidated PR #485. It is not counted as a separate delivery.

## Verification evidence

### Merged implementation CI

- PR #476 exact head: frontend checks, backend tests, Browser E2E/read-only smoke, CodeQL, dependency scan, OWASP ZAP, final-image verification and complexity/source-size reporting passed. Optional private Playwright report publication was skipped.
- PR #477 exact head: frontend checks, backend tests, Browser E2E/read-only smoke, CodeQL, dependency scan, OWASP ZAP, final-image verification and complexity/source-size reporting passed. Optional private Playwright report publication was skipped.
- PR #480 exact head: frontend/backend, Docker/maintainability and security checks passed; its original Browser E2E/read-only staging smoke attempt failed because Render `/health/live` did not respond within the configured probe window. The Buyer implementation was subsequently included in the integrated PR #485 head.
- PR #485 exact head / merge commit: frontend checks, backend tests, Browser E2E/read-only smoke, Java and JavaScript/TypeScript CodeQL, OWASP ZAP, dependency scan, final Docker image verification and source-size/complexity checks passed. Optional private Playwright report publication was skipped.

### Deployment

- Seller portal Vercel production deployment is READY on `main`, commit `d22423ccfa674abba98773b0846405babadccfb1`: [Open Seller portal](https://kuraliupdates-seller-96ndy3i6j-ku24.vercel.app).
- Bazaar Vercel production deployment is READY on the same commit.
- Daily Help, Admin, Buyer and Delivery deployments were skipped by their Ignored Build Step rules; those cancellations are not build failures and do not indicate new deployment artifacts.
- Render backend remains LIVE on PR #487 deployment `dep-dc8rhcm8bjmc73cdrfgg`. PR #485 was a frontend-only Seller UI change and did not require a backend redeploy.

## Remaining release sign-off — not implementation blockers

These items were not completed by automated CI and must not be represented as verified:

1. Authenticated manual Buyer and Seller role walkthroughs in a browser session.
2. Visual screenshots and interaction review at 360px and 768px widths, including long names/addresses and slow network.
3. Keyboard-only and assistive-technology review.
4. Full external provider, legal/tax and operational readiness checks required for public launch.

Additional hardening identified by the multi-order audit remains separate from PR1–PR6 completion: expanded cross-seller IDOR negative tests for every sensitive mutation endpoint; a dedicated successful multi-seller Oracle lifecycle rehearsal; and expanded partial-return/adjustment, retry/idempotency and concurrency matrices. Do not claim these are complete solely because the six UI workstreams are merged.

## Preserved system boundaries

Across these six workstreams, the documented scope preserves backend ownership and lifecycle authority, seller-direct buyer payments, seller-executed refunds, existing API/DTO contracts except the specifically approved delivery OTP response boundary in PR2, database schema/migrations, provider configuration and hosting topology. The UI view models are display projections and do not create refund, settlement, tax or ledger mutations.

## Canonical references

- [PR1 foundation and multi-order audit](PR1-FOUNDATION-AND-MULTI-ORDER-AUDIT.md)
- [PR2 multi-order correctness](PR2-MULTI-ORDER-CORRECTNESS.md)
- [PR3/PR4 multi-order gap audit](MULTI-ORDER-GAP-AUDIT.md)
- [Buyer/Seller UI parity matrix](UI-REFACTOR-PARITY-MATRIX.md)
- [Current product and system state](CURRENT-STATE.md)
- [Seller operations](SELLER-OPERATIONS.md)
