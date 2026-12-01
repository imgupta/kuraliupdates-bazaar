# Buyer and Seller UI refactor parity matrix

Baseline: `main` at `2a2c802756dfad201c33d4fd831ddbfb9dde20eb` (1 December 2026). This inventory maps current components and public workflows. “Existing” means source is present; hosted/runtime verification is tracked separately.

## Buyer portal

| Area | Screen / capability | Current component / boundary | State and action coverage | PR3/4 |
|---|---|---|---|---|
| Navigation | Shop, Daily Help, Orders, Account, Help | `features/buyer/BuyerPortal.tsx`, `components/Buyer/BuyerHome.tsx` | Active tab, safe-area bottom navigation; account subsections retained | Implemented |
| Discovery | Catalogue home, categories, locality, search suggestions | `components/Buyer/OnlineShopHome.tsx`, `BuyerHome.tsx` | Empty catalogue, no matches, filters, search, buy-again; product price/savings use shared INR formatter | Partially implemented |
| Product | Product card, details, related products | `ProductCard.tsx`, `ProductDetailsModal.tsx`, `shared/ui` | Stock, price, unit, seller, add, buy now; shared INR formatter and shared action buttons in cards/details | Partially implemented |
| Compare | Comparable seller offers | `CompareSellersModal.tsx`, `comparableProducts.ts` | Strict comparable product/pack matching | Retained |
| Bargaining | Negotiation entry and chat | `NegotiationChatModal.tsx`, `services/domains/negotiationChatApi.ts` | Authenticated chat and offer lifecycle | Retained |
| Saved | Favourites and named lists | `BuyerSavedListsPanel.tsx`, `OnlineShopHome.tsx` | Local-device persistence; unavailable products omitted | Retained |
| Cart | Quantity, remove, coupon, totals | `CartDrawer.tsx`, `shared/ui`, `shared/formatters/money.ts` | Empty, populated, coupon error/success; shared Button and INR formatting | Partially implemented |
| Checkout | Single/multi-seller, delivery/pickup, COD/UPI | `CheckoutModal.tsx`, `buyerOrdersApi.ts` | Address, seller payment availability, review/payment, processing; submit uses shared accessible Button | Partially implemented; no semantics changed |
| Orders | Current and historical orders, cancellation | `BuyerAccountPage.tsx`, `buyerOrderGroupViewModel.ts` | Empty/current/history, per-seller child states | Implemented |
| Confirmation and tracking | Server-confirmed receipt, seller suborder states, progress, map, rider, OTP, buy again | `buyer-orders/ui/BuyerOrderConfirmation.tsx`, `OrderTrackingPage.tsx`, `shared/LiveOrderMap.tsx`, `buyer-orders/model/orderGroupViewModel.ts` | Receipt now renders each seller order from the shared view model; tracking uses the same model for combined checkout seller states | Partially implemented |
| Payments | Seller-direct UPI and UTR | `BuyerSellerPaymentPanel.tsx`, `buyerPaymentsApi.ts` | Pending, seller confirmation, confirmed, expired, refund request | Retained; no payment semantics changed |
| Issues | Order complaint and response history | `BuyerOrderIssuePanel.tsx`, `BuyerHelpSupport.tsx` | Submit, status, seller response, escalation | Retained |
| Returns | Eligibility, request, status | `BuyerReturnPanel.tsx`, `buyerReturnsApi.ts` | Eligible/ineligible, quantity, reason, return status | Retained |
| Adjustments | Unavailable item and refund destination | `BuyerOrderAdjustmentPanel.tsx`, `buyerApi.ts` | Adjusted totals and seller-reported refund states | Retained; semantics unchanged |
| Account | Profile and addresses | `BuyerAccountPage.tsx` | View/edit profile, add/edit/default address | Retained |
| Help | Support and complaint history | `BuyerHelpSupport.tsx` | Empty, submit, error/retry, history | Retained |
| Daily Help | Service discovery, slots, booking lifecycle | `DailyHelpHome.tsx`, `dailyHelpApi.ts` | Loading, availability, booking, status, OTP presentation | Retained; presentation only |

## Seller portal (inventory baseline for later workstreams)

| Area | Screen / capability | Current component / boundary | Planned work |
|---|---|---|---|
| Shell | Role navigation and seller portal shell | `features/seller/SellerPortal.tsx`, `components/Header.tsx` | PR5 |
| Overview | Seller operational summary and attention items | `features/seller/SellerPortal.tsx` | PR5 |
| Orders | Seller orders workspace and lifecycle actions | `SellerOrdersWorkspace.tsx`, seller feature actions | PR5 |
| Inventory | Product catalogue and product form | Seller feature components and `sellerProductFormPresentation.ts` | PR5 |
| Payments | Seller-direct payment status | Seller portal payment workspace | PR6 |
| Returns | Seller return decisions | Seller portal return workspace | PR6 |
| Complaints | Seller issue/complaint handling | Seller portal complaint workspace | PR6 |
| Billing | Commercial statements and invoice presentation | Seller billing feature and financial APIs | PR6, presentation only; billing logic is out of scope |

## Cross-cutting states and interaction checks

- Loading, empty, error/retry, success, partial/stale and unknown mutation outcomes remain visible and understandable in the existing workflows.
- Buyer navigation is thumb-reachable and respects iOS safe-area insets; cart and checkout remain independent overlays.
- Preserve routes, deep links, role isolation, server-owned validation, API payloads, selectors and existing E2E contracts.
- Verify at 360px and 768px widths, keyboard operation, visible focus, reduced motion, long addresses/names and slow network.
- Seller rows are inventoried only. Seller portal redesign is not part of this Buyer PR.
