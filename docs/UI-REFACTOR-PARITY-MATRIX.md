# Buyer and Seller UI refactor parity matrix

> **Historical evidence snapshot — not the current implementation reference.** This document records findings, test/deployment observations or component status at the baseline/date stated below. For current source behavior, use [Current State](CURRENT-STATE.md), [All Flows](ALL-FLOWS-END-TO-END.md), [API](API.md), [Database](DATABASE.md) and [Portal Functional Reference](PORTAL-FUNCTIONAL-REFERENCE.md). Revalidate any finding against current `main` before using it to change code. Historical CI/runtime results remain tied to their original commit and date.

Baseline: `main` at `2a2c802756dfad201c33d4fd831ddbfb9dde20eb` (1 December 2026). This inventory maps current components and public workflows. Catalogue, cart/checkout and checkout orchestration now live under `features/buyer-catalogue`, `features/buyer-cart-checkout/ui` and `features/buyer-cart-checkout/hooks`; old `components/Buyer` and context paths are compatibility re-exports. “Existing” means source is present; hosted/runtime verification is tracked separately.

## Buyer portal

| Area | Screen / capability | Current component / boundary | State and action coverage | PR3/4 |
|---|---|---|---|---|
| Navigation | Shop, Daily Help, Orders, Account, Help | `features/buyer/BuyerPortal.tsx`, `features/buyer-catalogue/ui/BuyerHome.tsx` | Active tab, safe-area bottom navigation; account subsections retained | Implemented |
| Discovery | Catalogue home, categories, locality, search suggestions | `features/buyer-catalogue/ui/OnlineShopHome.tsx`, `BuyerHome.tsx`, `shared/ui` | Empty catalogue, no matches, filters, search, buy-again; shared INR formatting and cart/order dock actions | Partially implemented |
| Product | Product card, details, related products | `features/buyer-catalogue/ui/ProductCard.tsx`, `ProductDetailsModal.tsx`, `shared/ui` | Stock, price, unit, seller, add, buy now; shared INR formatter and shared action buttons in cards/details | Partially implemented |
| Compare | Comparable seller offers | `features/buyer-catalogue/ui/CompareSellersModal.tsx`, `components/Buyer/comparableProducts.ts`, `shared/ui` | Strict comparable product/pack matching; shared action buttons and INR formatting | Partially implemented |
| Bargaining | Negotiation entry and chat | `features/buyer-catalogue/ui/NegotiationChatModal.tsx`, `services/domains/negotiationChatApi.ts`, `shared/ui` | Authenticated chat and offer lifecycle; shared primary actions and INR formatting | Partially implemented |
| Saved | Favourites and named lists | `BuyerSavedListsPanel.tsx`, `OnlineShopHome.tsx` | Local-device persistence; unavailable products omitted | Retained |
| Cart | Quantity, remove, coupon, totals | `features/buyer-cart-checkout/ui/CartDrawer.tsx`, `shared/ui`, `shared/formatters/money.ts` | Empty, populated, coupon error/success; shared Button and INR formatting | Partially implemented |
| Checkout | Single/multi-seller, delivery/pickup, COD/UPI | `features/buyer-cart-checkout/ui/CheckoutModal.tsx`, `buyerOrdersApi.ts` | Address, seller payment availability, review/payment, processing; submit uses shared accessible Button and synchronous in-flight guard against duplicate placement | Partially implemented; no semantics changed |
| Orders | Current and historical orders, cancellation | `features/buyer-account/ui/BuyerAccountPage.tsx`, `features/buyer-orders/ui/BuyerOrderGroupCard.tsx`, `buyerOrderGroupViewModel.ts` | Already-grouped context snapshots normalize back to individual seller rows; checkout-wide cancellation button appears only when every remaining seller order is eligible under server rules | Partially implemented |
| Confirmation and tracking | Server-confirmed receipt, seller suborder states, progress, map, rider, OTP, buy again | `buyer-orders/ui/BuyerOrderConfirmation.tsx`, `buyer-orders/ui/OrderTrackingPage.tsx`, `shared/LiveOrderMap.tsx`, `buyer-orders/model/orderGroupViewModel.ts` | Receipt and history share the seller-order projection; all store-pickup seller orders are retained independently in app state, receipt, history and tracking; returns and adjustments are surfaced per seller order so delivered sellers can start return requests before the rest of the checkout is delivered | Partially implemented |
| Payments | Seller-direct UPI and UTR | `BuyerSellerPaymentPanel.tsx`, `buyerPaymentsApi.ts` | Pending, seller confirmation, confirmed, expired, refund request | Retained; no payment semantics changed |
| Issues | Order complaint and response history | `features/buyer-orders/ui/BuyerOrderIssuePanel.tsx`, `features/buyer-account/ui/BuyerHelpSupport.tsx` | Group tracking supplies seller suborder IDs; buyer selects the specific seller order the issue belongs to | Partially implemented |
| Returns | Eligibility, request, status | `features/buyer-orders/ui/BuyerReturnPanel.tsx`, `buyerReturnsApi.ts` | Eligibility, quantity, reason and status rendered independently for each delivered seller order; partial checkout delivery supported | Partially implemented |
| Adjustments | Unavailable item and refund destination | `BuyerOrderAdjustmentPanel.tsx`, `buyerApi.ts` | Adjusted totals and seller-reported refund states | Retained; semantics unchanged |
| Account | Profile and addresses | `features/buyer-account/ui/BuyerAccountPage.tsx` | View/edit profile, add/edit/default address | Retained |
| Help | Support and complaint history | `BuyerHelpSupport.tsx` | Empty, submit, error/retry, history | Retained |
| Daily Help | Service discovery, slots, booking lifecycle | `DailyHelpHome.tsx`, `dailyHelpApi.ts` | Loading, availability, booking, status, OTP presentation | Retained; presentation only |

## Seller portal (PR5 + PR6 consolidated workstream)

| Area | Screen / capability | Current component / boundary | Implementation status |
|---|---|---|---|
| Shell | `/seller` role portal, responsive header, navigation and persisted active workspace | `features/seller/SellerPortal.tsx`, `components/Seller/SellerPortalHeader.tsx`, `components/Seller/SellerWorkspaceNavigation.tsx` | Extracted header and navigation boundaries; workspace state and session key preserved |
| Overview | Store status, order action queue and inventory attention | `components/Seller/SellerOverviewWorkspace.tsx` | Existing task-first overview retained; now lazy-loaded |
| Orders | Seller-owned order cards, lifecycle actions, payment decisions and adjustments | `components/Seller/SellerOrdersWorkspace.tsx` | Existing actions retained; now lazy-loaded |
| Inventory | Product catalogue, stock filters, add/edit/remove product | `components/Seller/SellerInventoryWorkspace.tsx`, `components/Seller/SellerProductFormWorkspace.tsx` | Inventory and product form extracted; actions retained; workspace lazy-loaded |
| Purchase invoices | Upload, OCR/manual review, line confirmation and inventory posting | `components/Seller/SellerPurchaseInvoiceWorkspace.tsx`, `sellerPurchaseInvoiceApi.ts` | Existing workflow retained; now lazy-loaded |
| Payments | Seller-direct payment records, UPI destination and seller-recorded refund actions | `components/Seller/SellerPaymentWorkspace.tsx`, `sellerPaymentsApi.ts` | Existing workflow retained; now lazy-loaded |
| Returns | Return decision, physical receipt and seller refund evidence | `components/Seller/SellerReturnsWorkspace.tsx`, `sellerReturnsApi.ts` | Existing workflow retained; now lazy-loaded |
| Complaints | Seller responses and unresolved complaint status | `components/Seller/SellerComplaintsWorkspace.tsx` | Existing workflow retained; now lazy-loaded |
| Billing | Commercial terms, ledger, prepaid balance and statement presentation | `components/Seller/SellerBillingWorkspace.tsx`, seller billing actions | Existing workflow retained; now lazy-loaded; presentation only, no billing logic change |
| Shared loading and recovery | Lazy chunk loading, accessible pending state and failed-chunk recovery | `components/Seller/SellerWorkspaceLoader.tsx`, all 11 lazy workspaces | Implemented; failed chunk shows an accessible error and reload action |

PR5 and PR6 are delivered together in this PR. The Seller shell header, navigation, product form and operational workspaces are separated into focused UI components. All eleven Seller workspaces load on demand through a shared accessible loading and error boundary. A failed lazy chunk presents a recovery message and reload action. Navigation tab IDs, session persistence, screen content, API calls and server-owned actions remain unchanged. Product form and shell layouts use narrow-screen-first grids, `min-w-0` overflow protection and visible focus styles; the shared Seller stylesheet honors reduced-motion preferences. Automated regression coverage checks the responsive class contracts, keyboard-focus styling, reduced-motion styling and lazy-chunk recovery. Hosted visual screenshots and manual assistive-technology review remain release verification tasks; they are not claimed as completed by source-level CI. Production seller-portal build measurement (2026-12-03): primary `portal-seller` entry is 412.93 kB raw / 115.40 kB gzip; the previous consolidated checkpoint measured 411.28 kB / 114.85 kB gzip. The final shell/form extraction therefore adds 1.65 kB raw / 0.55 kB gzip to the entry while keeping all eleven workspaces split into separate lazy chunks. This is a checkpoint-to-checkpoint comparison, not a comparison against the pre-PR5 eager-loading baseline.

## Multi-order correctness audit

See [Multi-order Gap Audit](./MULTI-ORDER-GAP-AUDIT.md) for source-backed cancellation, pickup, rider claim, OTP, payment, issue and return findings, including decisions that must not be changed in the frontend without approval.

## Cross-cutting states and interaction checks

- Loading, empty, error/retry, success, partial/stale and unknown mutation outcomes remain visible and understandable in the existing workflows.
- Product details, seller comparison, negotiation and checkout dialogs share a keyboard focus trap, Escape close behavior and focus restoration; shared Sheet/Modal primitives apply the same lifecycle-aware behavior.
- Buyer navigation is thumb-reachable and respects safe-area insets; checkout confirmation is a server-confirmed page before tracking.
- Group cancellation is all-or-nothing at the backend: do not offer it if any remaining seller order is fulfilled, paid, has a delivery-agent/combined-batch assignment, or is otherwise outside the server's cancellation gate. A previously cancelled seller suborder is excluded from the remaining group transaction.
- Store-pickup suborders are independent for grouping, app-state retention, receipt and tracking; do not deduplicate them by checkoutGroupId.
- Preserve routes, deep links, role isolation, server-owned validation, API payloads, selectors and existing E2E contracts.
- Verify at 360px and 768px widths, keyboard operation, visible focus, reduced motion, long addresses/names and slow network.
- Seller rows are inventoried only. Seller portal redesign is not part of this Buyer PR.
