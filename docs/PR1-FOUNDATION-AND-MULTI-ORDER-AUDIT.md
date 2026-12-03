# PR1 — Shared UI foundation and multi-order audit

**Baseline:** `main` at `d45ad37404bc475718f3cbb063a778ed06ed0350`  
**Audit date:** 1 December 2026  
**Status:** IMPLEMENTATION COMPLETE — merged as PR #476. Exact-head frontend, backend, browser E2E/read-only smoke and security checks are recorded as passing; hosted/runtime and manual visual sign-off are tracked separately  
**Scope:** Shared design foundation and a source-backed Buyer/Seller multi-order audit. This PR does not redesign portal screens.

## 1. Guardrails

- Preserve the shared React 19 / TypeScript / Vite application and the single Spring Boot modular-monolith API.
- Preserve existing routes, deep links, browser history, authentication/session behavior and role isolation.
- Preserve seller-direct product payments and seller-executed refunds.
- Do not activate draft GST, tax, platform-fee or delivery-fee rules.
- Do not change database schema, migrations, provider configuration, hosting topology or secrets.
- Treat backend identity, ownership, financial snapshots and order-state transitions as authoritative.
- Use synthetic fixtures only. No mutating test is authorized against real/shared business records.

## 2. Current frontend boundaries observed

| Area | Source-backed implementation | Boundary / finding |
|---|---|---|
| Route registry | `src/app/routing/routeConfig.ts` | Canonical paths include `/`, `/account`, role dashboards and role registration routes. Trailing slashes are normalized. Unknown paths resolve to home. |
| Buyer portal | `src/features/buyer/BuyerPortal.tsx` | Buyer-only checkout/tracking state is composed from BuyerHome, CartDrawer, CheckoutModal, OrderTrackingPage and NegotiationChatModal. |
| Seller portal | `src/features/seller/SellerPortal.tsx` | Seller orchestration owns workspace state, loading, refresh, polling, alerts and API composition. It composes extracted overview, orders, inventory, payments, returns, complaints, invoice and billing workspaces. |
| Seller order workspace | `src/components/Seller/SellerOrdersWorkspace.tsx` | Renders seller-owned order cards and uses order ID for payment/charge lookup and actions. COD is informational; UPI confirmation/rejection remains an explicit seller action. |
| Order grouping | `src/entities/orderGrouping.ts` | Buyer-facing non-store-pickup suborders with the same checkout group are combined. Store-pickup and ungrouped orders remain standalone. |
| API boundaries | `src/services/domains/*Api.ts`, `src/services/api.ts` | Domain clients own their operations; the legacy API facade remains as a compatibility layer. |
| Shared visual foundation | `src/index.css` | Existing seller semantic tokens are scoped to `.seller-experience`. Buyer and other portal screens still primarily use utility classes. PR1 adds shared root tokens without forcing a visual migration. |

The five portal routes remain role experiences within one shared application/runtime; this PR does not claim independently deployed microfrontends or backend microservices.

## 3. Multi-seller checkout behavior observed

### Group construction

`groupCheckoutOrders` in `src/entities/orderGrouping.ts`:

1. Groups non-store-pickup orders by `checkoutGroupId`.
2. Keeps store-pickup and orders without a checkout group standalone.
3. Retains child orders in `checkoutGroupOrders` and their IDs in `checkoutGroupOrderIds`.
4. Combines item lists and order-level subtotal, discounts, delivery fee and total.
5. Uses the least-progressed status among non-cancelled children.
6. Marks the combined order cancelled only when every child order is cancelled.

Existing regression tests in `tests/orderGrouping.test.ts` cover:
- One cancelled seller suborder while another remains active.
- All seller suborders cancelled.

### Buyer tracking and support

`src/components/Buyer/OrderTrackingPage.tsx`:
- Resolves tracking through `trackingOrderId`.
- Renders the combined-order seller breakdown when child orders exist.
- Sends the checkout group ID to the seller-payment panel.
- Uses child order IDs for grouped issue reporting.
- Renders delivery OTP only from the live tracking snapshot when the delivery OTP stage is active and the value matches the expected four-digit format.

**Security review item for PR2:** `groupCheckoutOrders` currently copies the first available child `deliveryOtp` into the combined client-side Order object. The inspected tracking component uses the live tracking snapshot and stage gate for its visible OTP. Confirm the API DTO and every other consumer before changing this field; never expose delivery OTP in general order lists, seller summaries, logs or pre-handover screens.

### Seller order handling

`src/components/Seller/SellerOrdersWorkspace.tsx`:
- Keeps seller orders as individual seller-owned records rather than combining different sellers' suborders.
- Separates active, completed and cancelled queues.
- Sorts active orders by action priority, then recency.
- Looks up UPI payment records and seller charges by the individual order ID.
- Keeps item availability/refund workflows visible independently of the main order queue.
- Does not invent a COD confirmation endpoint; COD display is informational.

Server-side seller ownership checks remain mandatory. Client-side filtering or hidden controls are not authorization.

## 4. Multi-order acceptance matrix for PR2

| Scenario | Expected invariant | Existing evidence / next action |
|---|---|---|
| One seller suborder cancelled, another active | Combined buyer order remains active and retains both child IDs | Covered by `tests/orderGrouping.test.ts` |
| All seller suborders cancelled | Combined order is cancelled | Covered by `tests/orderGrouping.test.ts` |
| Mixed seller fulfilment states | Combined status must not claim fulfilment beyond the least-progressed active child | Add exhaustive status-combination tests |
| Store pickup | Must remain standalone and must not enter rider grouping | Source behavior observed; add explicit regression test |
| Multiple sellers | Buyer totals and child breakdown must reconcile to persisted order snapshots | Add deterministic aggregate tests |
| Seller order queues | Each seller sees and mutates only its own suborders | Verify backend authorization/ownership tests and role E2E |
| UPI payment | Payment decision/evidence remains attached to the seller-owned order | Preserve existing seller payment tests |
| COD | UI remains informational unless a supported backend state transition exists | Preserve existing contract |
| Delivery OTP | Only authorized buyer receives OTP at the supported handover stage | Inspect API DTO/authorization and test negative stages |
| Returns / item adjustments | Child order and item ownership remain intact after partial cancellation or adjustment | Add multi-seller partial-return/adjustment tests |
| Duplicate/retry | Checkout, payment and state transitions remain idempotent | Verify backend service and integration coverage |

## 5. Shared UI foundation introduced in PR1

### Semantic design tokens

`src/shared/design-tokens.css` establishes root-level semantic tokens using the existing seller palette. The existing seller-specific variables become aliases to this shared source. This is an additive foundation; existing screens retain their current Tailwind classes and appearance.

Token groups:
- Surface, text, border, action and status colors.
- Typography family and page/section/card/body/caption sizes.
- 4px-based spacing scale.
- Control/card/panel radii.
- Focus-ring dimensions and motion durations.
- Reduced-motion helper and shared focus-ring helper.

### Formatters

`src/shared/formatters.ts` provides:
- `formatCurrency`: Indian locale and INR defaults, configurable currency/precision, and safe handling of null/invalid numeric values.
- `formatDateTime`: Indian locale defaults, configurable Intl date options, and a safe placeholder for missing/invalid dates.

Regression coverage is in `tests/sharedFormatters.test.ts`.

## 6. Documentation and test evidence

- Canonical route reference: `docs/PORTAL-FUNCTIONAL-REFERENCE.md`.
- Public-launch disposition and external evidence gates: `docs/BUYER-LAUNCH-READINESS-AUDIT.md`.
- Buyer current behavior: `docs/BUYER-AND-DAILY-HELP.md`.
- Daily Help buyer experience: `docs/DAILY-HELP-BUYER-EXPERIENCE.md`.
- Seller current behavior: `docs/SELLER-OPERATIONS.md`.
- End-to-end architecture and flows: `docs/ALL-FLOWS-END-TO-END.md`.
- Financial authority and fund flow: `docs/FINANCIAL-AND-ORDER-COMMERCE.md`.
- Test commands in CI are defined in `.github/workflows/e2e-login.yml`.
- Source review does not establish hosted runtime health, current deployment, provider configuration, database migration state or transactional E2E success.

## 7. PR1 acceptance criteria

- [x] Shared semantic token source added using existing palette values.
- [x] Seller token aliases remain backward-compatible.
- [x] Shared currency/date formatters added with regression tests.
- [x] Buyer/Seller route and component boundaries inspected.
- [x] Multi-order grouping, cancellation, payment, tracking and OTP boundaries documented.
- [x] TypeScript checks and shared formatter tests pass on the exact PR head.
- [x] Frontend production build and required frontend/backend, browser E2E/read-only smoke and security CI checks passed on the merged PR head.
- [x] Required CI and security checks passed; Playwright report publication was skipped as an optional artifact, not a failed test.
- [x] No deployment or database mutation was performed by PR1.

## 8. Deferred to PR2 — completed by merged PR #477

- Exhaustive mixed-status and store-pickup grouping tests.
- Full multi-seller lifecycle test matrix using isolated synthetic fixtures.
- Verification of buyer/seller API DTOs and server-side ownership at each child-order boundary.
- Delivery OTP DTO exposure and handover-stage negative tests.
- Partial cancellation, adjustment, return and refund interactions across child orders.
- Retry/idempotency and concurrency verification for group and child transitions.

PR2 correctness work is complete and merged. Buyer/Seller portal implementation work subsequently proceeded in PR3–PR6; see [PR1–PR6 implementation status](PR1-6-IMPLEMENTATION-STATUS.md).
