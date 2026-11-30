# Portal-wise functional reference

**Source baseline:** `main` at `d6b65c10dff1f91e79b96e69812b1a2229a490e4` (1 December 2026).  
**Scope:** web portals and shared backend workflows. This document records verified route/role structure and current functional domains. It is not a deployment sign-off.

## Portal topology and routing

The shared web route resolver is `src/app/routing/routeConfig.ts`. It supports five role dashboards:
- Buyer: `/buyer`
- Seller: `/seller`
- Delivery: `/delivery`
- Daily Help professional: `/daily-help`
- Admin: `/admin`

Registration routes:
- Buyer: `/register/buyer`
- Seller: `/register/seller`
- Delivery: `/register/delivery`
- Daily Help professional: `/register/daily-help`

Shared routes: `/` and `/account`. Independently deployed portal builds may resolve `/` to a configured role dashboard. Unknown paths resolve to home in the shared resolver. This file does not imply separate backend microservices: the backend is a Spring Boot modular monolith.

Frontend source layout: `src/app`, `src/features`, `src/components`, `src/context`, `src/services/domains`. Portal-specific deployment projects may share this codebase and role routing.

## Shared identity and session

All portals use the shared account/session foundation:
- OTP request and verification.
- Current profile and role discovery.
- Onboarding status.
- Portal handoff and one-time redemption.
- Profile/address management and logout.
- Active-role enforcement is distinct from account having multiple profiles; role-scoped backend checks still apply.

Primary frontend API client: `src/services/domains/authApi.ts`; backend: `AuthController`. Browser session, CSRF, MFA and OTP abuse controls are described in [API](API.md) and [Security and compliance](SECURITY-AND-COMPLIANCE.md).

## Buyer portal

### Functional areas verified in maintained buyer UX spec and source route/client map
- Online Shop catalogue discovery, search and suggestions.
- Category/product browsing, seller offer comparison, favourites and saved lists.
- Product details, pack/unit and price presentation, add/remove/increment/decrement cart operations.
- Seller-grouped cart and checkout, including multi-seller checkout.
- Seller-direct COD/UPI payment state and buyer submission of payment reference/UTR.
- Buyer order list, order tracking, pickup confirmation, order issue reporting.
- Item adjustment/unavailable-item and refund-destination interactions.
- Snapshot-backed order financial summary for orders with a financial snapshot.

Frontend domain clients include `buyerApi.ts`, `catalogApi.ts`, `buyerOrdersApi.ts`, `buyerPaymentsApi.ts`, `buyerReturnsApi.ts`, `trackingApi.ts` and `negotiationChatApi.ts`. Backend controllers include `BuyerController`, `BuyerPaymentController`, `OrderFinancialReadController`, `NegotiationChatController` and `DeliveryTrackingController`.

### Important commercial boundary
Buyer product funds are paid directly to the seller. KU must not be described as receiving, holding, pooling, escrowing, netting or automatically debiting seller product funds. Product GST is separate seller-side supply tax. KU commission/revenue and GST on KU revenue are separate concepts. Buyer platform fee and delivery revenue recognition remain subject to approved commercial/tax classification. A financial summary is snapshot-backed; legacy orders without snapshots are not reconstructed.

## Seller portal

### Functional areas verified in seller portal source inventory and controller/client map
- Seller registration, onboarding application/draft continuation, contact verification and admin review.
- Seller profile, address and availability.
- Product catalogue management (list/create/update/delete).
- Order workspace, order status mutation and seller-side unavailable-item handling.
- Order adjustment and seller-executed refund workflow (destination, start, complete, failed).
- Seller discounts.
- Seller documents and compliance review lifecycle.
- Seller purchase-invoice OCR/review, item edits/skip, inventory posting and review completion.
- Commercial terms, subscription invoices and commission ledger.
- Seller billing, prepaid top-ups, proof upload/resubmission, invoices/PDF and payment instructions.
- Seller order financial summary and seller-specific order charge breakdown.
- Complaints/customer issues and suspension behavior are documented in the order/complaint workflow; verify current UI route/component against the source before treating every historical design screen as live.

Frontend domain clients include `sellerApi.ts`, `sellerOnboardingApi.ts`, `sellerPaymentsApi.ts`, `sellerPurchaseInvoiceApi.ts`, `sellerReturnsApi.ts` and `dailyHelpProviderApi.ts` for the separate professional role. Backend includes `SellerController`, `SellerBusinessController`, `SellerDocumentController`, seller application/onboarding controllers, seller billing controllers, `SellerReturnController` and financial read controller.

### Seller order financial display
Current seller order card is documented as displaying products/quantities, seller charges, financial breakdown and payment state inline, with UPI decision actions and COD collection instructions. This is a merged-source checkpoint; actual deployed UI must be checked by exact deployed SHA.

## Delivery portal

- Delivery profile and availability.
- Available jobs and own claimed jobs.
- Claim individual order or checkout group.
- Confirm pickup.
- Resend and verify delivery OTP.
- Delivery location update and order tracking.
- Assignment/active-role ownership checks are required; a different agent must not mutate or complete another agent's assigned order.

Frontend client: `deliveryApi.ts`; backend: `DeliveryController`, `DeliveryTrackingController`. Exact route inventory is in [API](API.md). Delivery OTP verification, payment/COD update and payout/trip side effects must be validated as a single server-authoritative lifecycle; do not infer successful settlement from a client action.

## Daily Help professional portal and buyer experience

Daily Help is a role in the shared app with registration path `/register/daily-help` and dashboard `/daily-help`. It is not merely a buyer-side category.

### Buyer-facing capabilities
- Public service catalogue and availability discovery.
- Create booking.
- Read booking details/list/latest booking.
- Cancel booking.
- Track booking status and start/completion lifecycle as permitted.

### Professional-facing capabilities
- Professional registration/profile.
- Availability and slot management.
- Available jobs, accept job, list jobs and earnings.
- Status update, start job with OTP and complete job.

Frontend clients: `dailyHelpApi.ts`, `dailyHelpProviderApi.ts`. Backend: `DailyHelpController`. Public catalogue/availability routes do not make professional mutations public. Booking, slot reservation and lifecycle ownership are enforced by backend service/controller logic.

## Admin portal

Admin is the platform operations portal, not just a dashboard:
- Buyer/seller/delivery account and profile visibility/updates.
- Seller and delivery approval/rejection.
- Daily Help professional verification, availability and catalogue/configuration.
- Return-policy and delivery configuration.
- Account status changes, session revocation and account audit.
- Admin MFA enrollment/status/verification and step-up protections.
- Order update/cancel/item changes, history, notes and refunds.
- Seller application queue, assignment, audit, document review and download.
- Seller registration OTP configuration and history.
- Seller commercial terms, subscription invoices/payment recording.
- Seller billing, top-up/proof decisions, invoice generation, payment instructions, platform fee updates and adjustments.
- Seller financial reconciliation, commercial statement preview/issuance/PDF/email outbox status and financial reports.
- Privacy request triage and compliance requirements.
- Demand/search analytics and diagnostics.

Frontend clients include `adminApi.ts` plus feature-specific admin components. Backend controllers include `AdminController`, `AdminOrderController`, `AdminMfaController`, seller application/document/billing/financial controllers, `PrivacyComplianceController` and diagnostics/analytics controllers.

## Cross-portal workflows

| Workflow | Portal participants | Key controls / data boundary |
|---|---|---|
| Registration and login | All roles, Admin for review | OTP, active role, session, portal handoff |
| Seller onboarding | Applicant, Admin, Seller | Contact verification, application token, documents, admin review |
| Catalogue and checkout | Seller, Buyer, Admin | Seller owns product; buyer order is validated server-side |
| Multi-seller order | Buyer, multiple Sellers, Delivery, Admin | Checkout group with seller-scoped orders; no pooled KU custody of product funds |
| Seller-direct payment | Buyer, Seller, Admin | COD/UPI state and UTR evidence; external settlement is not inferred |
| Delivery | Seller, Delivery, Buyer | Claim/assignment, pickup, OTP, tracking and server-side lifecycle |
| Returns/unavailable items | Buyer, Seller, Delivery, Admin | Item adjustment/refund workflow; external refund settlement needs evidence |
| Bargaining | Buyer, Seller | Chat/messages/offers and response; accepted price validated by backend |
| Daily Help | Buyer, Professional, Admin | Service catalogue, slots, booking, accept, start OTP, complete |
| Seller billing | Seller, Admin | Prepaid top-up/proof, commercial statement, allocation and credit note |
| Privacy request | Account holder, Admin | Authenticated user ownership, admin triage, audit trail |

## State and evidence discipline

- **Implemented in source** means route/controller/service code exists.
- **Test-verified** means an identified automated test passed for the exact code SHA.
- **Runtime-verified** means a real deployment/environment was checked on that exact SHA.
- **Planned** means documentation or issue only; do not present it as live.
- **Unverified** means source does not establish the external provider, database application, deployment or operational outcome.

Current-state and deployment caveats live in [Current State](CURRENT-STATE.md). Test and release evidence lives in [Testing and release](TESTING-AND-RELEASE.md). Portal functionality changes must update this file and the relevant frontend/backend contract docs in the same PR.
