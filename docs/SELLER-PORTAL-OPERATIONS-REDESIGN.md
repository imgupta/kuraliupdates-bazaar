# Seller Portal Operations Redesign

> **Current implementation plan:** use [Seller Experience Implementation Plan](SELLER-EXPERIENCE-IMPLEMENTATION-PLAN.md) for the consolidated one-PR execution sequence and acceptance gates, and [Seller Experience Design System](SELLER-EXPERIENCE-DESIGN-SYSTEM.md) for shared interaction/token/accessibility contracts. This document retains its historical capability audit and implementation notes; revalidate its older source baseline against the implementation PR base before treating individual details as current.

## Purpose

Upgrade the seller workspace from a collection of basic tabs into an operational home for KuraliUpdates local merchants. This is a capability-led redesign based on public seller documentation from Amazon Seller Central, Flipkart Seller Hub / Marketplace Seller APIs, and Flipkart Commerce Cloud seller-management documentation, adapted to KuraliUpdates' seller-direct payment and local fulfilment model.

## Current-source audit (main baseline: f86d5bc4868a886966efac4ea38f86a12942bf23)

### Existing capabilities verified in source

- Seller profile, approval state, onboarding document status and correction upload.
- Store open/close and shop address update (address change resets location verification).
- Product create/edit/delete with seller ownership checks and server-side price validation.
- Seller order list, 15-second polling, accept order and mark ready for pickup.
- Seller-direct UPI destination setup and UTR confirmation/rejection.
- Bargaining inbox and existing seller discount rules.
- Seller payment API already supports seller-funded refund request actions: initiate, reject, and record an external refund reference on completion.
- Backend seller order transitions are intentionally restricted to PLACED -> ACCEPTED_BY_SELLER -> READY_FOR_PICKUP, with eligible unpaid cancellation and stock restoration. Paid orders cannot be cancelled through this status endpoint.

### Gaps confirmed in source

- Seller portal mounted SellerPaymentWorkspace with hidePaymentRecords=true. This hid the payment records and refund actions from the normal seller UI.
- No dedicated seller return/RTO case API or item-level return entity/workflow was found in SellerController/SellerService.
- Order list had no search or status filter and separated only active vs completed orders.
- No dedicated overview/action queue or low-stock/out-of-stock attention summary.
- Inventory is a simple product card list; no bulk stock import, stock movement ledger, reservation/adjustment reason or stock history endpoint was found.
- No seller-facing support ticket workspace, listing moderation queue, downloadable invoices/packing slips, or payout statement/reconciliation workspace was verified in the seller API.
- Analytics such as net sales, contribution margin, return rate and fulfilment SLA cannot be truthfully calculated from the current seller API payload alone.

## Market capability benchmark and KuraliUpdates fit

| Capability | Common seller-platform pattern | KuraliUpdates decision |
|---|---|---|
| Operations overview | Actionable new-order, dispatch and stock queues | Implement summary/action queue from current API data |
| Orders | Search, filters, lifecycle actions, detail and exception visibility | Improve search/status filtering and preserve backend-authoritative state transitions |
| Returns / refunds | Return reason, decision window, reverse movement, receipt, refund state | Expose existing seller-funded refund actions; physical returns/RTO require a dedicated backend case model and policy |
| Inventory | Stock health, bulk adjustment, history, out-of-stock suppression | Add visible low/out-of-stock attention; do not fake history or bulk actions without backend support |
| Catalogue | Listing lifecycle, quality/compliance feedback, bulk edits | Keep current CRUD; future moderation/bulk support requires backend contract |
| Payments | Payment confirmation, statements, deductions and refund reconciliation | Keep seller-direct UPI, show payment records and refund references; no platform custody |
| Notifications | New order, cancellation and customer-issue alerts | New orders, newly observed cancellations and rising unresolved-issue counts create an in-page alert with an audible reminder every eight seconds until acknowledged; browser notification for new orders is permission-gated. Existing 15-second polling remains. This is page-session only: background push, durable inbox, return/listing/payout event delivery and closed-browser delivery are not implemented. |
| Analytics | Sales, SKU performance, cancellations, return and SLA metrics | Show only counts supported by seller orders/products; no fabricated margin or ratings |
| Support | Ticket IDs, status, escalation and seller help | Requires support API; do not fake a local-only ticket workflow |

## Implemented in this PR

- Seller portal now opens on an operational Overview.
- Overview surfaces order acceptance, ready-for-pickup, low-stock and out-of-stock counts with navigation into the relevant workspaces.
- Overview includes actionable order and inventory attention lists.
- Orders workspace adds search by order ID, buyer and delivery address plus status filtering.
- Seller navigation is a compact, horizontally scrollable, sticky workspace bar suitable for mobile.
- A dedicated Returns & refunds workspace exposes item-level return cases and the reverse-pickup/refund lifecycle.
- The refund workspace clearly states that refunds are seller-funded and KuraliUpdates does not transfer funds.
- UPI destination setup remains in Payments & UPI; no payment destination or custody model changed.

## Physical return and refund workflow implemented in this PR

Oracle migration V51 adds SELLER_RETURN_CASES and SELLER_RETURN_EVENTS. V52 adds durable ORDERS.DELIVERED_AT plus KU_RETURN_POLICIES and append-only KU_RETURN_POLICY_EVENTS. Root admins can manage a global default and category-specific returnability/window rules from Seller Management → Category return policies. The backend exposes buyer, seller and delivery-agent endpoints with role checks and resource ownership checks.

1. Buyer creates an item-level return request against an order item and quantity. The order must be DELIVERED (or COMPLETED), the buyer must own it, category must be returnable, the configured calendar-day window must not have expired from DELIVERED_AT, and previously active returned quantities are deducted from the available quantity.
2. Seller reviews the request and approves or rejects it with a reason.
3. An ACTIVE, available delivery agent sees approved pickup jobs, claims one, records collection proof, then records seller handover proof.
4. The case moves to HANDED_TO_SELLER after agent handover. The seller then confirms physical receipt, condition and accepted quantity; zero accepted quantity enters RECEIPT_DISPUTED and blocks refund.
5. Seller initiates refund preparation only after confirming receipt. Refund amount is recalculated from accepted quantity; the seller executes the refund outside KuraliUpdates, then records the actual refund reference.
6. The backend enforces that the recorded refund method matches the original order payment method (UPI or COD). It does not initiate or move money.

The seller UI now supports approve/reject, tracking pickup progress, seller-side condition/quantity confirmation, preparing the refund after receipt, and recording the refund reference. Delivery-agent assignment uses the same ACTIVE profile/availability rule as ordinary delivery jobs. The delivery API exposes available, assigned, claim, pickup and handover operations. Buyer API exposes request and return-history operations.

Return states: REQUESTED -> APPROVED -> PICKUP_ASSIGNED -> PICKED_UP -> HANDED_TO_SELLER -> RECEIVED_BY_SELLER -> REFUND_PENDING -> REFUNDED; zero accepted quantity enters RECEIPT_DISPUTED.; seller rejection ends at REJECTED. Every state change writes an event record.

### Boundaries and remaining work

- Return eligibility requires a delivered/completed order. Root admins can configure a global default and category-specific returnable flag/window (1–90 days when enabled; 0 days allowed only when disabled). Policy updates are audited. Admin override and return-fee policy are not implemented.
- V52 backfills DELIVERED_AT for legacy delivered orders from their previous UPDATED_AT value; this is an approximation for historical orders. New delivery and store-pickup completions set DELIVERED_AT explicitly.
- Return quantity is item-level, but exchange/replacement, QC grading, partial acceptance of damaged quantities, and RTO before customer delivery are not implemented.
- Buyer tracking now exposes item-level return requests and return status history after delivery.
- Delivery dashboard exposes available and assigned return pickups, collection proof and seller handover proof. Buyer sees the return-case status and seller refund reference in the tracking panel.
- Pickup and handover use mandatory agent-entered proof/reference values, not OTP or photo uploads. Seller receipt confirmation is a separate authenticated seller action; accepted quantity controls the refund amount.
- COD/UPI refunds are externally executed by the seller. Cash refund evidence or UPI transaction reference is recorded; no platform money movement is implemented.
- Bulk inventory update, stock movement/audit ledger, inventory reservation visibility.
- Downloadable invoices, packing slips, pickup manifests or courier label generation.
- Seller statement export, fee/commission breakdown and settlement reconciliation.
- Durable notification centre and support tickets.
- Net margin, SKU profitability or return-rate analytics.

These require explicit contracts and staging verification before being represented as complete.
- Bulk inventory update, stock movement/audit ledger, inventory reservation visibility.
- Downloadable invoices, packing slips, pickup manifests or courier label generation.
- Seller statement export, fee/commission breakdown and settlement reconciliation.
- Durable notification centre and support tickets.
- Net margin, SKU profitability or return-rate analytics.

These need explicit API/DTO/domain/ownership/transaction contracts, migration and rollback design, and staging Oracle verification before being exposed. In particular, customer pays the seller directly; refunds remain seller-funded and externally executed. The platform records/reconciles the reference only. No aggregator, wallet, escrow, platform fund custody or automatic transfer is introduced.

## Verification and release gates

- TypeScript, frontend regression tests and seller portal production build.
- Backend Maven tests, controller/service authorization tests and security scans.
- Browser E2E for seller role, seller-owned orders, UPI confirmation and refund action visibility.
- Staging Oracle V51/V52 migration rehearsal and synthetic buyer -> seller decision -> delivery claim/pickup/handover -> seller receipt condition/quantity confirmation -> original-mode refund lifecycle, including category override and expired-window rejection.
- Negative tests for cross-seller payment/refund/order access.
- Manual responsive acceptance on iPhone Safari and desktop.
- No production launch claim until staging and deployed seller portal are checked.

## PR #450 scope and historical implementation clarification — 29 November 2026

This document contains a historical seller capability audit and previously implemented backend capability descriptions, including seller return cases and Oracle migrations V51/V52. Those backend capabilities predate/are outside the current PR #450 change set; they must not be attributed to PR #450 or treated as evidence that this PR changes backend APIs, DTOs, schema or migrations. PR #450 is limited to the existing seller web experience, React components/API clients and regression tests. Its PR description and [Seller Experience Implementation Plan](SELLER-EXPERIENCE-IMPLEMENTATION-PLAN.md) are authoritative for current scope and release status.

The older source baseline recorded above differs from the PR #450 baseline. Revalidate historical claims against current main before using this file as a current API or authorization inventory.


## 29 November 2026 — PR #450 mutation recovery follow-up

The seller portal now attempts an authoritative read-back after uncertain failures for seller document correction uploads, shop address updates, store availability changes, product create/update/delete, and discount create/delete. The UI preserves correction/product form input where applicable and instructs the seller to verify the refreshed server state before retrying. Discount validation runs before entering the pending state so invalid input cannot strand the action in a busy state. The selected workspace is retained for the browser tab session; the Add/Edit Product workspace is intentionally not persisted because its unsaved form is not durable.

These are frontend reconciliation safeguards only. They do not provide server-side idempotency, prove that an operation failed or succeeded when read-back also fails, or replace backend ownership/state-transition checks. Manual accessibility, device, performance and seller-pilot gates remain open.


## 29 November 2026 — four-section seller navigation follow-up

The follow-up branch `feat/seller-simple-navigation-notifications-refunds` groups existing seller workspaces into Home, Orders, Products and Store & support. Store settings now have a dedicated workspace for availability and address updates; payment records and seller-funded refund actions are visible in Payments & refunds; physical return/refund cases remain under Orders. Complaints and bargaining chats are grouped under Store & support while retaining their existing separate APIs.

Inventory highlights low-stock and out-of-stock counts as direct filters and labels each product's stock health. Quantity changes continue through the existing product edit flow; no new stock mutation endpoint, movement ledger, bulk inventory API or audit history is implied.

Opt-in browser notifications are delivered only while the seller portal is open: the existing 15-second order poll detects new order IDs and can show a browser notification after explicit permission. This is not background push or a durable notification inbox.

**Not implemented:** pre-fulfilment item-level out-of-stock partial refunds. The current payment refund contract is payment-record scoped and the return-case workflow is post-delivery. A dedicated Orders-domain item/quantity refund contract with recalculation, idempotency, buyer notice/consent, ownership, concurrency and audit evidence is required before a partial refund action can safely be exposed. No platform funds are moved.

This is a frontend-only enhancement using existing API contracts. Exact-head CI, manual accessibility/device checks and seller pilot remain pending; no deployment or database migration is claimed.


## Exact-head verification checkpoint — 29 November 2026

**PR #453 head:** `8f0a0bbb1a7eafea21fe5f593c2f9fa8577ec278`.

Automated workflows on this exact head completed successfully:
- Frontend checks: TypeScript, registered regression suites (including seller experience), and production build passed.
- Backend Maven verification: 478 tests, 0 failures, 0 errors, 0 skipped; `BUILD SUCCESS`.
- Read-only staging API smoke: 8 passed, 0 failed. Scope was liveness, database-backed readiness and anonymous-access guards; catalogue/availability probes were intentionally skipped.
- Browser E2E: 5 passed, 7 skipped. OTP-driven login scenarios remained skipped because staging email suppression/capture was not confirmed. The skipped tests are not passes.
- Dependency vulnerability scan passed.
- CodeQL JavaScript/TypeScript passed; CodeQL Java/Kotlin passed.
- OWASP ZAP staging baseline passed.
- Backend Docker image security gate passed, including image/build-context exclusion checks; source-size/duplication and TypeScript/Java complexity reports completed successfully.

This exact-head CI is not a manual seller acceptance, Oracle-backed two-seller authorization test, stock concurrency/ledger proof, screen-reader/physical-device/200% zoom test, seller pilot, or production deployment. No migration or deployment was performed. Pre-fulfilment item-level out-of-stock partial refunds remain unimplemented for the API-contract reasons above.


## 29 November 2026 — PR #453 pre-fulfilment unavailable-item/refund implementation (source in progress)

The earlier section stating this capability was not implemented is superseded by this source update. PR #453 now includes a dedicated Orders-domain adjustment model; it does not reuse the post-delivery physical return workflow or the payment-record refund API.

- Seller orders are sorted with `ACCEPTED_BY_SELLER` at the top. The View order disclosure shows the order item snapshot and permits unavailable quantity entry per item.
- Seller can submit one or more item/quantity exceptions without buyer approval. The server requires an approved owning seller and an accepted, not-yet-dispatched order.
- For unpaid orders, the order payable is recalculated and no refund is created. For paid orders, a buyer refund destination is required before the seller can execute an external refund.
- Supported destinations: UPI ID, GPay-linked mobile number and bank account (holder, account number and IFSC). Bank/UPI details are AES-GCM encrypted at rest. List responses are masked; the seller must explicitly reveal details, and the reveal is audited.
- Seller executes the refund outside KuraliUpdates, starts the refund attempt in the portal, then records the actual reference. If the transfer failed, the seller must confirm no transfer occurred before the case returns to ready.
- Partial unavailable items preserve the delivery fee. When all order items are unavailable, the delivery fee is also removed/refunded and the order is cancelled.
- Buyer tracking exposes unavailable quantities, adjusted payable, refund amount and status, and allows the buyer to submit missing refund details. Buyer approval is not required.
- V61 creates adjustment batch, item and event tables. Buyer notices are queued in the existing notice outbox; this does not imply provider delivery.
- Existing admin refunds or legacy payment-record refunds block this new workflow to prevent overlap. Idempotency, order/item locks, cumulative quantity checks and unique refund references are enforced in source.

**Not yet verified:** exact-head CI, Oracle V61 migration, transactional Oracle locking/rollback, full end-to-end buyer/seller refund journey, two-seller authorization matrix, external bank/UPI reconciliation, accessibility/device tests, seller pilot and deployment. Seller-reported completion is not independently verified by KuraliUpdates. No funds are moved by the platform.


### 29 November 2026 — refund overlap and return-quantity safeguards

The unavailable-item workflow is now guarded against the pre-existing full-payment refund workflow in both directions. Buyer whole-payment refund requests and seller whole-payment refund initiation lock the order and reject when an item-level adjustment already has a positive refund amount. Conversely, creating a pre-fulfilment adjustment rejects an active/processed legacy seller refund or admin refund.

Post-delivery physical return requests and buyer return eligibility subtract quantities already marked unavailable and previously returned. Return value applies the original order-level bill/coupon discount factor, avoiding a refund calculated from the undiscounted line total.

Exact-head automated verification on `a62f04171959f3cadf22c5e4c478a8c6f6c20ca8`: frontend pass; backend 490/490; staging smoke 8/8; browser E2E 5 passed/7 skipped (OTP suppression/capture not confirmed); dependency, CodeQL Java/Kotlin + JS/TS, ZAP, Docker exclusion, complexity, source-size/duplication and synthetic-session preflight passed. Oracle V61 and full transactional staging journey remain unverified.


### Final PR #453 exact-head verification — 29 November 2026

- Latest source head: `e5bbe29b207b72bf065ef40bca46243ac2a6bb6a`.
- Frontend TypeScript, registered regression tests and production build: passed.
- Backend Maven: `BUILD SUCCESS`; 490 tests, 0 failures, 0 errors, 0 skipped.
- Read-only staging API smoke: 8 passed, 0 failed. Only liveness, database-backed readiness and anonymous-access guards were exercised; catalogue/availability probes were intentionally skipped.
- Browser E2E: 5 passed, 7 skipped. OTP-driven login/transactional scenarios remain skipped because staging email suppression/capture is not confirmed. Skipped scenarios are not passes.
- Dependency scan, CodeQL Java/Kotlin and JavaScript/TypeScript, OWASP ZAP staging baseline, Docker image/build-context exclusion checks, source-size/duplication, TypeScript/Java complexity and role-session/synthetic-fixture preflight: passed.
- The E2E job uploaded its Playwright report artifact. The separate private-report publication check was skipped by workflow configuration.
- V61 has not been applied to Oracle. No Oracle transactional migration test, full authenticated buyer/seller adjustment/refund journey, two-seller Oracle IDOR/concurrency matrix, bank/UPI verification, production deployment or seller pilot is claimed.
- PR #453 remains draft/unmerged pending Oracle and manual release gates.


## Seller form label pass — 30 November 2026

All editable seller-facing form controls now have persistent visible labels rather than relying on placeholders. Product add/edit fields identify product name, category, pack size/unit, MRP, selling price, extra discount, available stock, image URL and description. Stock includes inline guidance explaining that it is the physical quantity currently available to sell, that zero is valid and means buyers see the product as out of stock, and which pack unit the entered count represents. Bill discount fields and manual purchase-bill line fields also have visible labels. Existing labelled controls for orders, unavailable quantities/refunds, returns, complaints, UPI destination, address and inventory filters are retained. No API, backend, database, migration, payment or stock mutation semantics changed.
