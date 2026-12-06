# Multi-order gap audit — PR3 / PR4

> **Historical evidence snapshot — not the current implementation reference.** This document records findings, test/deployment observations or component status at the baseline/date stated below. For current source behavior, use [Current State](CURRENT-STATE.md), [All Flows](ALL-FLOWS-END-TO-END.md), [API](API.md), [Database](DATABASE.md) and [Portal Functional Reference](PORTAL-FUNCTIONAL-REFERENCE.md). Revalidate any finding against current `main` before using it to change code. Historical CI/runtime results remain tied to their original commit and date.

**Audit date:** 1 December 2026  
**Branch:** `ui/pr3-buyer-discovery-cart-checkout`  
**PR:** [#480](https://github.com/imgupta/kuraliupdates-bazaar/pull/480)  
**Status:** Source-inspected; PR implementation and regression tests added. Exact-head frontend, backend and Docker/maintainability checks pass; dependency/CodeQL/ZAP scans are running. Hosted API smoke is blocked by nine Render `/health/live` timeouts over 180 seconds, so browser E2E did not start. This is not a production or security certification.  
**Scope:** Buyer multi-seller checkout, Buyer order history/tracking/support, Seller suborder presentation, rider grouping and per-seller return/payment/issue boundaries. This is not a production or security certification.

**Feature ownership:** Catalogue, cart/checkout and checkout orchestration, account, and order-tracking screens now live under `src/features/buyer-catalogue`, `src/features/buyer-cart-checkout`, `src/features/buyer-account/ui` and `src/features/buyer-orders/ui`. Legacy `src/components/Buyer` entry points are compatibility re-exports for older imports.

## 1. Executive findings

| ID | Finding | Classification | PR3/PR4 action / disposition |
|---|---|---|---|
| MO-01 | Non-store-pickup seller orders are grouped by `checkoutGroupId`; the group status is the least-progressed active child. Child IDs and child states are retained. | Confirmed | Shared seller-order view model now normalizes both raw API rows and already-grouped AppContext snapshots. |
| MO-02 | Store-pickup orders are intentionally standalone in `groupCheckoutOrders`; they must not be collapsed by checkout reference. | Confirmed bug in UI state/reconciliation, fixed in PR480 | Preserve every seller order in AppContext, confirmation, history, tracking and stale-list reconciliation. Carousel selection and keys use seller order IDs for store pickup. |
| MO-03 | Buyer cancellation of a multi-seller checkout is group-wide and all-or-nothing for remaining suborders. A fulfilled/paid/assigned child blocks the whole buyer cancellation. | Confirmed server contract | UI now offers group cancellation only when every remaining seller order passes the source-backed eligibility gate, including sibling pickup orders that remain separate cards. |
| MO-04 | A seller can cancel its own individual suborder; that does not automatically cancel sibling seller orders. | Confirmed server contract | Seller cards remain individual; Buyer group state retains cancelled and active children separately. |
| MO-05 | A seller cancellation leaves the child order's stored amount and delivery-fee snapshot in place; checkout delivery fee was allocated across seller orders at placement. | Confirmed source behavior; Buyer display decision approved | Buyer revised payable now sums only non-cancelled seller-order totals. The cancelled child total is shown as excluded; remaining seller delivery-fee snapshots are retained without redistribution. This is a display calculation only and does not create a refund or change payment state. |
| MO-06 | Combined rider claim requires every seller suborder to be READY_FOR_PICKUP, unassigned, delivery-mode and within route/configuration limits. | Confirmed server contract | Buyer tracking shows each seller's readiness separately. Partial rider-job availability policy remains a product decision. |
| MO-07 | Combined rider claim assigns all seller orders one shared delivery OTP and one combined batch. Individual claim fallback assigns a single seller order and clears its batch ID without rotating that OTP. | Confirmed source behavior | No OTP semantics changed. Confirm whether shared checkout-level OTP is intended for separately claimed jobs. |
| MO-08 | Return eligibility/request is scoped to an individual seller order and item; backend verifies buyer ownership, delivered state, return policy/window, remaining quantity and confirmed payment. | Confirmed source behavior | Tracking now renders return/adjustment entry points per delivered seller order, allowing partial returns before every seller order is delivered. |
| MO-09 | Issue creation is scoped to an individual order and backend verifies the authenticated buyer owns that order. | Confirmed source behavior | Group tracking supplies seller order IDs; Buyer selects the seller order. Component remounts when switching tracked checkout to avoid stale issue ownership. |
| MO-10 | Seller order status mutation verifies the order belongs to the authenticated seller; UPI payment and return decisions are also seller-scoped in their service queries. | Source-confirmed; test coverage needs expansion | No backend authorization change in PR480. Add explicit cross-seller negative tests before launch. |
| MO-11 | Buyer grouped history/confirmation/tracking and Seller order cards previously had separate display projections. | Confirmed design gap | One seller-suborder projection is now consumed by Buyer history, checkout confirmation, tracking and Seller order cards. |
| MO-12 | Checkout could receive repeated rapid submit events before React's disabled state re-rendered. | Confirmed UI risk; guard added | Synchronous in-flight ref now blocks duplicate placement; regression assertion added. |

## 2. Source-backed behavior

### Group construction and status

- `src/entities/orderGrouping.ts:10-66`
  - Groups non-store-pickup orders by `checkoutGroupId`.
  - Keeps store-pickup and ungrouped orders standalone.
  - Retains child seller orders and child IDs.
  - Sums persisted order amounts and delivery-fee snapshots.
  - Uses the least-progressed non-cancelled child for group status.
  - Marks the group cancelled only when all children are cancelled.
  - Clears delivery OTP from grouped list snapshots; visible handover OTP is sourced from the live tracking snapshot and stage-gated by Buyer tracking.

### Buyer and seller cancellation

- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/OrderService.java:424+`
  - Buyer cancellation resolves the checkout group, locks all member orders in stable order, and cancels eligible remaining seller orders together.
  - A paid, fulfilled, delivery-assigned or otherwise ineligible child rejects the whole group before inventory is changed.
  - Already-cancelled seller suborders are not stock-restored a second time.
- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerService.java:169+`
  - Seller status mutation checks that the order's seller ID matches the authenticated seller.
  - Seller cancellation is a child-order action; it restores reserved inventory once and rejects paid orders that require the refund workflow.

Existing backend regression evidence:
- `OrderServiceTest.java:188-219`: buyer cancellation cancels all seller children and restores stock.
- `OrderServiceTest.java:222-250`: one fulfilled child rejects whole-group cancellation before stock mutation.
- `OrderServiceTest.java:252-276`: a seller-cancelled child is not stock-restored twice when the buyer later cancels the group.
- `SellerServiceTest.java:102-126`: seller cancellation restores stock exactly once; paid-order cancellation is separately rejected at lines 130-145.

### Rider claim and partial readiness

- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/DeliveryService.java:45-80`
  - Available combined checkout jobs are exposed only when every seller order in a multi-seller delivery group is READY_FOR_PICKUP and unassigned.
  - Store-pickup orders are excluded from rider jobs.
- `DeliveryService.java:122-185`
  - Combined claim requires all group children ready and unassigned, delivery mode, configured seller limit and verified route limit.
  - Combined claim sets one shared OTP and one combined batch ID across children.
- `DeliveryService.java:89-120`
  - Individual claim assigns one seller order and clears its combined batch ID.
- `DeliveryService.java:271-350`
  - Combined delivery completion requires all batch children picked up by the same agent and the same OTP; individual fallback completes only the individually assigned order.
- Existing tests:
  - `DeliveryServiceTest.java:675-706`: combined claim assigns all children, shared OTP and one payout.
  - `DeliveryServiceTest.java:721-743`: partially-ready group is rejected without mutation.
  - `DeliveryServiceTest.java:746-758`: rider confirms each seller pickup independently.

### Payment, issues and returns

- `SellerDirectPaymentService.java:200-212`: group payment listing is scoped by checkout group and buyer user ID, then resolves each seller order's payment independently.
- `SellerDirectPaymentService.java:481+`: issue creation queries by both order ID and buyer user ID; issue is attached to that seller order.
- `SellerReturnController.java` exposes return request and eligibility routes per order ID and requires buyer role.
- `SellerReturnService.java:24-77`: return request verifies buyer ownership, delivered status, order-item ownership, return policy/window, quantity remaining after unavailable/previous returns and confirmed payment.
- `SellerReturnService.java:78-107`: eligibility is evaluated per seller order and item.
- `src/components/Buyer/BuyerOrderIssuePanel.tsx`: buyer selects the target seller order when multiple child IDs exist.
- `src/components/Buyer/BuyerReturnPanel.tsx`: return request and eligibility are loaded per seller order ID.

## 3. PR480 fixes and regression coverage

| Fix | Implementation | Regression evidence |
|---|---|---|
| Already-grouped AppContext orders collapsed into one seller row | Flatten existing `checkoutGroupOrders` before rebuilding seller rows | `tests/buyerOrderGroupViewModel.test.ts` |
| Multi-store pickup kept only the first seller order in local Buyer state | Preserve all standalone seller orders; return a receipt projection containing all pickup children | `tests/buyerCheckoutIsolation.test.mjs`, `tests/buyerOrderGroupViewModel.test.ts`, `tests/buyerOrderVisibility.test.ts` |
| Stale order-list sync deduplicated all pickup orders by checkout reference | Checkout-group dedupe now applies only to non-store-pickup orders | `tests/buyerOrderVisibility.test.ts` |
| Tracking carousel collapsed or selected wrong store-pickup seller order | Store pickup uses each child order ID for grouping key, pagination key and selection; pickup OTP input clears when switching seller orders | `tests/buyerOrderTrackingPage.test.mjs` |
| One delivered child could not start a return until whole checkout was delivered | Render return/adjustment panels per delivered seller order | `tests/buyerOrderTrackingPage.test.mjs` |
| Issue selector could retain previous checkout's selected order | Key issue panel by current tracked order | `tests/buyerOrderTrackingPage.test.mjs` |
| Group cancellation shown when only one child was eligible | Require every remaining child to pass status, payment and delivery-assignment checks | `tests/buyerOrderGroupViewModel.test.ts` |
| Buyer confirmation showed only a single group row and tracking opened immediately | Server-confirmed receipt shows all seller rows before tracking | `tests/buyerUiFoundation.test.mjs` |
| Current orders dropped a cancelled seller sibling before the active checkout was grouped | Retain all delivery seller rows while at least one sibling remains active; Store Pickup stays independent | `tests/buyerOrderVisibility.test.ts` |
| Buyer history/tracking totals included cancelled seller-order snapshots | Separate `revisedPayableTotal` from original stored total and disclose cancelled amount; keep active delivery-fee snapshots unchanged | `tests/buyerOrderGroupViewModel.test.ts`, `tests/buyerOrderTrackingPage.test.mjs` |
| Rapid duplicate checkout submit | Synchronous in-flight guard with reset in finally | `tests/buyerUiFoundation.test.mjs` |
| Modal keyboard navigation incomplete | Shared focus trap, Escape close and focus restoration used by Buyer dialogs and shared Modal/Sheet | `tests/buyerUiFoundation.test.mjs` |

## 4. Remaining verification gaps

| Area | Status | Required verification |
|---|---|---|
| 360px / 768px visual and interaction review | Not yet verified | Preview/manual checks for discovery, details, comparison, negotiation, cart, checkout receipt, account and tracking. |
| Browser E2E on current PR head | Pending | Successful read-only API smoke and authenticated Buyer browser flows. |
| Return service negative authorization tests | Not found in the inspected test paths | Add tests for another buyer's order, another seller's item, duplicate/over-quantity return and partial unavailable-item quantity. |
| Seller cross-tenant negative tests | Source guard observed; explicit negative coverage not confirmed | Verify Seller A cannot read/mutate Seller B order/payment/return through every endpoint. |
| Delivery OTP split-job behavior | Source behavior observed; business intent unconfirmed | Test combined and individually claimed children, including post-claim cancellation and OTP rotation policy. |
| Real provider and Oracle integration | Not verified by this source audit | Use isolated staging fixtures only; no production/shared business writes. |

## 5. Business decisions and approved Buyer payable presentation

1. **Partial seller cancellation and Buyer totals — decision recorded:** Buyer revised payable is the sum of non-cancelled seller-order persisted totals. Cancelled seller-order totals are shown separately as excluded, alongside the original checkout total. Each remaining seller order keeps its own persisted delivery-fee snapshot; cancelled fees are not redistributed. This is a display-only projection and is not a refund amount, payment adjustment, or ledger mutation.
2. **Buyer cancellation scope:** A standalone order can be cancelled individually; a multi-seller checkout cancellation cancels all remaining eligible children. There is no Buyer API to cancel one seller child within a multi-seller group. Confirm whether group-wide cancellation is the intended contract or whether a new server-side per-seller cancellation operation is required.
3. **Partially-ready delivery groups:** Current rider availability waits until all seller orders are READY_FOR_PICKUP before exposing a combined group. Confirm whether this hold-until-all-ready behavior is desired or whether ready children should be offered as separate rider jobs before the full group is ready.
4. **Shared OTP with separate-job fallback:** Combined claim creates one OTP for all children. Individual claim leaves the existing OTP on the individual child. Confirm whether the checkout-level OTP should remain shared for separately claimed seller jobs or be rotated per seller order.
5. **Store-pickup group cancellation:** Store-pickup seller orders are shown independently, but they may share a checkoutGroupId; Buyer cancellation service still resolves the group. Confirm whether cancelling from one pickup card should cancel every remaining pickup seller order or only that seller order.

## 6. Guardrails

- No database schema or migration changes in this audit.
- No payment, refund, GST, commission, seller-direct payment, rider payout or OTP contract changes.
- No mutating tests against live/shared business records.
- Revised payable is the sum of active seller-order snapshots; cancelled seller-order snapshots are separately disclosed. This is not a refund calculation, payment adjustment, or ledger mutation. Retain active delivery-fee snapshots as stored; do not reallocate fees or mutate stored order snapshots.
- Keep backend ownership checks authoritative; frontend hiding/filtering is not authorization.
- Treat this audit as source evidence, not proof of deployed runtime behavior.
