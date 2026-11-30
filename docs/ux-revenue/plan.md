# Revenue-flow UX implementation plan

**PR:** [#458 — Seller revenue billing, per-order charges and prepaid balance](https://github.com/imgupta/kuraliupdates-bazaar/pull/458)  
**Branch:** `feature/seller-revenue-billing`  
**Plan baseline:** commit `1156e8b146bdc7cc5a45ea37d26e96724cca5506` (research document)  
**Date:** 30 November 2026

## 1. Product goal and scope

Improve conversion and seller revenue operations across the repository's existing business model without changing how money, orders, stock, identity or authorization works.

### Target experience

- **Buyer:** understands item price, accepted bargain price, store/coupon discounts, delivery fee or pickup, total payable, and which seller receives each UPI payment before committing.
- **Seller:** can list/update products using a short, grouped workflow and understand the buyer-facing selling price without changing price validation or payload semantics.
- **Seller billing:** can immediately identify payable vs available credit, then inspect charges, top-ups and invoices without reading seven equally weighted metrics.
- **Daily Help buyer:** sees service rate, selected duration and estimated booking total before booking; no online payment is implied or introduced.
- **Post-order buyer:** sees clear payment loading, error/retry, pending seller confirmation, confirmed, expired and refund states. A UPI intent return or UTR submission never becomes “paid”.

### Confirmed existing commercial flows included

Third-party grocery sales and commission; own-store grocery sales through the shared catalogue/checkout; product/store/coupon discounts; bargaining; delivery and pickup; COD and seller-direct UPI; seller commission/subscription/prepaid billing; Daily Help booking. Paid featured placement and AI SaaS monetization are not evidenced as current billable flows and are excluded.

## 2. Non-negotiable behavior boundary

No changes to:
- payment method availability, UPI intent URI, UTR validation/submission, payment status, payee, payment amount, refund actions or confirmation semantics;
- price, discount, coupon, delivery fee, commission, subscription, platform fee, tax or total calculation;
- order creation/state machine, seller acceptance/fulfilment, stock lock, cancellation, returns, refund or booking state;
- OTP, authentication, session handling, role guards/authorization, admin MFA, security headers or CSP;
- API routes/contracts, backend services/controllers/repositories, database schema, Flyway migrations, deployment or runtime configuration.

UI-only changes may reorganize existing data and add presentational explanation. If a desired state cannot be rendered from existing data, stop that item and add it to “Needs human decision”; do not add an endpoint or schema.

**Existing PR caveat:** PR #458 already contains earlier seller billing work and V57–V59 migration files. This UX phase will not edit, add, reorder or execute any migration. Because the current task explicitly forbids migration changes, retaining the pre-existing V57–V59 diff in the same PR is a human decision if the prohibition is intended to apply to the entire PR history rather than only this UX phase. Do not silently remove or rewrite those migrations.

## 3. Before/after target flows

### 3.1 Buyer discovery → cart → checkout → payment

**Before**
1. Discover product; open details/compare/bargain.
2. Add to basket; inspect a threshold banner, product discounts, coupon area and final bill.
3. Checkout review; select delivery/pickup and address.
4. Continue to payment; wait for seller-specific COD/UPI eligibility; choose method.
5. Submit order; view separate seller payment instructions/status after order creation.

**After**
1. Keep discovery actions, but make price/MRP/savings and accepted-vs-pending bargain state consistent across card/details/cart.
2. Keep coupon entry optional and unselected. Present one readable bill hierarchy: items subtotal; already-included product savings (informational); store/coupon discounts; delivery fee or pickup (₹0); final payable.
3. Move free-delivery progress below the bill and label the threshold as optional information, never as an urgency message. Preserve the exact existing threshold/fee values.
4. In checkout, group fulfilment/address and bill summary before payment. Keep the same two-step progression and exact total.
5. In UPI explanation, say “Pay each seller directly” and “Payment is complete only after that seller confirms receipt.” Keep per-seller exact payable and UPI details on the post-order payment panel.
6. Post-order payment panel shows a skeleton/status while loading; explicit empty/not-applicable state; actionable retry on read failure; state-specific next step. Do not add or alter payment actions.

**Components**
- `src/components/Buyer/CartDrawer.tsx`
- `src/components/Buyer/CheckoutModal.tsx`
- `src/components/Buyer/BuyerSellerPaymentPanel.tsx`
- `src/components/Buyer/ProductCard.tsx` and `ProductDetailsModal.tsx` only if needed to align bargain/price language.
- Pure formatting/presentation helpers in `src/entities/` or `src/utils/` only where they do not calculate financial values.

**States**
- Cart: empty, populated, coupon invalid, coupon applied, no delivery, free delivery threshold met.
- Checkout: initial/review/payment, payment-method loading, payment-method error/retry, missing address, submitting, submit failure (surface existing error without changing retry semantics).
- Payment panel: loading, empty/not applicable, load error/retry, awaiting payment, awaiting seller confirmation, confirmed, expired, refund requested/rejected/initiated/completed.

**Accessibility**
- Persistent visible labels; 44px minimum touch targets for actions; semantic sections/headings; focus-visible; no color-only payment status; async loading/error via `role=status`/`role=alert`; reduced-motion respect; no focus trap regression.

### 3.2 Seller listing and inventory

**Before**
- SellerPortal orchestrates product form state and multiple seller workspaces.
- Inventory has task-first low/out-of-stock filters and product list; add/edit fields are owned by the portal component.

**After**
- Preserve current route/workspace and exact API payload.
- Visually group product identity (name/category/unit/image/description), selling price (MRP, seller price, current discount), and stock.
- Show a read-only customer-facing price preview derived using the exact existing display expression; no new price computation is sent to the API.
- Keep optional fields clearly marked; labels remain visible while typing; validation errors stay next to fields.
- Keep save/cancel and existing approval restrictions.

**Components**
- `src/features/seller/SellerPortal.tsx`
- `src/components/Seller/SellerInventoryWorkspace.tsx`
- A small presentational `SellerProductFormSections.tsx` only if extraction reduces complexity and can preserve the existing controlled state and action callbacks.
- Existing seller product form validation/tests remain authoritative.

**States**
- Initial seller data loading; partial load warning/retry; add/edit; invalid fields; saving; save failure; success; no products; filtered no results; unapproved seller disabled action.

**Accessibility**
- Explicit labels and help text, input modes for numeric amounts, focus to first invalid field if already supported without changing validation, 44px actions, focus-visible, status announcements.

### 3.3 Seller billing and prepaid

**Before**
- Seven metric cards are presented at the same visual priority.
- Charges, prepaid top-ups, ledger and invoices are long sections; component owns fetch, parsing, state and rendering.

**After**
- Lead with two primary account facts: “Amount due to KuraliUpdates” and “Available prepaid credit”.
- Place supporting metrics in a compact “Account summary” disclosure/secondary grid.
- Use distinct cards/sections for charges, top-up history and invoices; retain amounts, dates, rates, references and status values exactly.
- Top-up form clearly says payment must be made separately using approved instructions and the reference remains pending until admin verification. Do not invent or render an unverified UPI destination/QR.
- PDF errors and billing refresh errors are announced and retryable.
- Do not change API endpoints, request body, accounting calculations or status interpretation.

**Components**
- `src/components/Seller/SellerBillingWorkspace.tsx`
- Optional pure formatting/types in `src/entities/sellerBillingPresentation.ts`; no `any` added.
- Seller portal workspace navigation remains unchanged unless a new label is strictly necessary.

**States**
- Loading, loaded, empty ledger/invoices/top-ups, stale refresh, load error/retry, top-up validation/submitting/success/failure, PDF download failure/retry.

### 3.4 Daily Help discovery → booking

**Before**
- Buyer searches services and available time windows, then books; service rate and estimated total are snapshotted by the backend.
- No online payment or escrow exists in the documented flow.

**After**
- At the selected slot/duration review, display service, hourly rate, requested hours and estimated total from existing values.
- Explain that this confirms a booking request/booking and is not an online payment step.
- Keep booking API payload, availability selection, locking, OTP and booking state unchanged.

**Components**
- `src/components/Buyer/DailyHelpHome.tsx` (only if the current component exposes the rate/duration/estimated total needed).
- Otherwise this slice moves to Phase 2 backlog and records the missing field under Needs human decision.

## 4. Shippable slices (one commit per slice)

The <1,500 changed-line budget excludes tests and docs. Avoid unrelated refactors.

| Slice | Scope / likely files | Risk | Test plan | Rollback |
|---|---|---|---|---|
| 1 — Buyer bill clarity | `CartDrawer.tsx`, `CheckoutModal.tsx`, optionally pure display helper; focused buyer tests | Medium: payment-adjacent UI, no behavior changes allowed | Unit/source-contract tests proving same calculation sources and no new financial formula; fake tests for presentational state if actions extracted; run frontend checks on exact SHA before Slice 2 | Revert Slice 1 commit only |
| 2 — Post-order payment status clarity | `BuyerSellerPaymentPanel.tsx`, pure status helper, fake-injected API tests | Medium-high: payment state presentation | Fake API success/empty/failure/retry; assert no payment API call from read-only render/guarded state; status matrix; ensure UTR/intent action remains unchanged | Revert Slice 2 commit only |
| 3 — Seller billing hierarchy | `SellerBillingWorkspace.tsx`, typed presentation helper, seller billing tests | Medium: financial information display | Fake fetch/UI tests for load, refresh, top-up success/failure, PDF failure; assert payload/API paths unchanged; source contract for all key metrics | Revert Slice 3 commit only |
| 4 — Seller listing form clarity | `SellerPortal.tsx`, `SellerInventoryWorkspace.tsx`, optional presentational form; seller product tests | Medium: seller product form and payload preservation | Pure price-display helper tests; fake action tests; form source-contract; compare request payload fields before/after; no API call on invalid guard | Revert Slice 4 commit only |
| 5 — Daily Help price review | `DailyHelpHome.tsx` and Daily Help UX tests, only if existing data supports all fields | Medium: booking conversion UI | Source-contract and pure display tests; no booking state/API payload changes | Revert Slice 5 commit only |

Before each commit: fetch/re-read the complete changed source files, review identifiers and JSX balance, check no stale references, run tests, push exactly one slice, then wait for frontend checks to pass on that exact SHA before starting the next slice.

## 5. Size guard and backlog

Target under 1,500 changed production lines, excluding tests/docs. If the diff approaches the limit, keep slices 1–3 and move lower-impact slices to backlog.

**Phase 2 backlog**
- Paid featured placements, sponsored listing disclosures and ads controls (no paid placement pricing/entitlement source is confirmed).
- AI/OCR/SaaS usage pricing and purchase journey (no customer-facing paid service path confirmed).
- New analytics/funnel infrastructure (requires privacy/consent approval).
- Any Daily Help payment, provider payout or platform-fee flow (not in current documented product).
- New bulk listing/barcode/OCR automation or backend-driven seller guidance.
- New invoice correction, tax/GST, top-up proof, payment instructions/QR or notifications (billing product/backend scope; requires accounting/legal/human approval).

## 6. Assumptions and Needs human decision

### Assumptions (safe defaults)
- Target: first-time buyers and local sellers in Kurali; mobile-first, low-end Android, 3G/4G; responsive desktop remains supported.
- Existing commercial terms and current fee values are source of truth; UI never recomputes or guesses them.
- All optional promotions are opt-in; no default coupon, upsell, marketing consent or subscription.
- Existing PR remains Draft; no merge, migration, staging mutation or deployment during this work.
- No production analytics data is available; use synthetic tasks and source/test evidence.

### Needs human decision
1. **Pre-existing migration diff:** PR #458 already contains V57–V59 migration changes from the prior seller billing work. This UX phase adds/edits no migration. Confirm whether the no-migration rule applies only to this phase (retain prior diff) or to the entire PR (then the pre-existing migration work must be split/reverted with an explicit decision).
2. **Seller top-up instructions:** the current UI says admin shares approved UPI/bank details, but no admin-managed instruction/QR data source is present. Keep the form copy informational; do not fabricate payment coordinates.
3. **Daily Help pricing visibility:** only use existing selected service/hourly rate/duration/estimated total. If one is not present in the current UI state, defer the item rather than add backend fields.
4. **Analytics:** no event tracking added until privacy notice, consent/other lawful basis, retention and opt-out are reviewed.
5. **Legal:** CCPA dark-pattern and DPDP reviews are product guardrails, not legal sign-off. Obtain counsel review for price reduction claims, sponsored placement, seller subscriptions, GST invoices and data processing.

## 7. Success metrics and before/after verification (no production analytics)

| Metric | Before baseline | After verification |
|---|---|---|
| Buyer bill comprehension | Source audit: bill exists but split across cart and checkout; no user-study baseline | Synthetic 5-task checklist: user identifies item subtotal, all discounts, delivery/pickup fee, final total and payee correctly |
| Checkout task completion | No analytics baseline | Same synthetic buyer task, record taps/fields and completion; compare exact steps, no shared-staging transaction |
| Seller listing task | Existing form fields inventoried; no timed baseline | Synthetic seller completes create/edit flow; record fields/taps/backtracks and verify same API payload |
| Seller billing comprehension | Seven equal-priority metrics in source | Seller task correctly identifies payable, available credit, pending top-up and invoice due; fake API only |
| Payment-state comprehension | Existing UPI/seller confirmation text | Synthetic user correctly distinguishes app opened, UTR submitted, awaiting seller confirmation and confirmed |
| Daily Help price comprehension | Backend snapshots rate and estimated total | Synthetic slot review shows same rate × hours and existing estimated total before booking |
| Bundle/performance | Not measured locally in this connector workflow | Use exact-head CI build artifact sizes if exposed; otherwise report “not measured”. No Lighthouse/field CWV claims without actual run. |

## 8. Required verification gates

- Unit tests for pure presentation helpers; action tests use fake API/UI and cover negative paths.
- Add a clearly named Node test workflow step matching repository convention; prove the exact step ran in CI logs.
- Mutation-check each added/touched guard in a scratch copy; deleting it must fail one named test. Add tests for any previously untested guard.
- Source-contract tests assert new components are wired and removed code is gone.
- No new `any`, `@ts-ignore`, dependencies, analytics SDK, CSP changes or new API/backend/schema changes.
- Run lint/typecheck/build/tests locally only if a checkout is available. Otherwise state “not run locally” and use exact-head CI.
- Compare E2E by spec name against base run; report pass/fail/skipped counts and each skipped spec as “not exercised”.
- Use synthetic fixtures only. Never run mutating tests against shared staging data.
- Accessibility checks: 360px, 390px, 430px viewport; keyboard-only; visible focus; label/description; contrast; 44px touch target; reduced motion; async announcements.
- Draft PR description must include research link, this plan, slice commits, before/after descriptions, metrics, exact SHA CI jobs, manual synthetic QA, accessibility checks, risks, rollback and Needs-human-decision list.
