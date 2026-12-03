# Portal-wise functional reference

This document maps current web routes to the role experiences and their functional areas. The five portals share the same React application/runtime and Spring Boot backend.

## Portal routes

The shared route resolver is `src/app/routing/routeConfig.ts`.

| Experience | Dashboard | Registration |
|---|---|---|
| Buyer | `/buyer` | `/register/buyer` |
| Seller | `/seller` | `/register/seller` |
| Delivery | `/delivery` | `/register/delivery` |
| Daily Help professional | `/daily-help` | `/register/daily-help` |
| Admin | `/admin` | Admin account provisioning / sign-in |
| Shared | `/`, `/account` | — |

Standalone Vercel portal builds can use a role-specific root entry. That does not create separate backend services or separate domain runtimes.

## Shared identity and session

All roles use OTP request/verification, current-user and role discovery, onboarding status, profile, logout and (where applicable) one-time portal handoff. Active-role binding and account roles are distinct; backend authorization and ownership checks remain mandatory.

Frontend auth client: `src/services/domains/authApi.ts`. Backend auth/session routes are listed in [API](API.md).

## Buyer

- Product discovery, search, categories, seller/product detail and seller comparison.
- Cart, seller-grouped checkout and multi-seller checkout.
- Bargaining/negotiation and accepted-offer checkout validation.
- Seller-direct COD/UPI payment state and payment reference submission.
- Orders, delivery tracking, pickup/delivery status, issue reporting and returns.
- Snapshot-backed order financial breakdown when a financial snapshot exists.
- Daily Help service discovery, professional availability, booking and booking status.
- Optional first-party sponsored card on the order-tracking screen only; configured in the Buyer Vercel project. See [tracking sponsor configuration](TRACKING-SPONSOR-SETUP.md).

Frontend clients include `buyerApi.ts`, `catalogApi.ts`, `buyerOrdersApi.ts`, `buyerPaymentsApi.ts`, `buyerReturnsApi.ts`, `trackingApi.ts` and `negotiationChatApi.ts`.

### Buyer UI navigation and grouped order presentation

The Buyer portal has primary Shop, Daily Help, Orders, Account and Help destinations. Order history and tracking retain per-seller suborder status within a buyer-facing checkout group. Account sub-sections continue to provide profile, saved addresses, current/history orders, Daily Help history and support. No payment, refund, authentication, OTP or backend API semantics are changed by the presentation layer.

See [UI refactor parity matrix](UI-REFACTOR-PARITY-MATRIX.md) for the screen-to-component inventory.

## Seller

Seller dashboard route: `/seller` (role-gated by the shared route/session policy). The shell composes Overview, Orders, Inventory, Add/Edit product, Discounts, Buyer chats, Payments & refunds, Returns, Customer issues, Purchase bills, Billing & prepaid, and Store settings. Workspace tab selection is session-persisted where storage is available. All eleven Seller workspaces (Overview, Orders, Inventory, Payments, Returns, Complaints, Purchase Invoice, Billing, Discounts, Buyer chats and Store settings) are lazy-loaded through a shared accessible loading/error boundary; the product form and Seller header are separate components. This is a bundle-loading and maintainability improvement only. It does not change role guards, seller ownership, API contracts, payment/refund rules or billing calculations.

- Registration, draft continuation, business profile and applicable document upload.
- Admin application/lead CRM review and manual activation.
- Store profile, service area/availability, catalogue, pricing, discounts and stock.
- Purchase invoice upload, OCR/manual review and seller-confirmed inventory posting.
- Order workspace, payment destination, COD/UPI decisions and customer issue/complaint handling.
- Return decision, receipt and seller-recorded refund evidence.
- Commercial terms, financial summaries, seller statements and billing records where configured.

Frontend clients include `sellerApi.ts`, `sellerOnboardingApi.ts`, `sellerPaymentsApi.ts`, `sellerPurchaseInvoiceApi.ts` and `sellerReturnsApi.ts`.

## Delivery

- Profile, availability and assigned-role access.
- Available jobs, claim/assignment, pickup and delivery status.
- Handover OTP verification and tracking/location updates.
- Eligible return pickup and handover workflows.

Frontend client: `deliveryApi.ts`.

## Daily Help professional

- Registration/profile and verification state.
- Availability and slot management.
- Available/assigned jobs and booking status.
- Start OTP, completion OTP or authorized override.
- Earnings and dashboard.

Frontend client: `dailyHelpProviderApi.ts`. Buyer-facing service discovery and booking use `dailyHelpApi.ts`.

## Admin

- Seller lead/application CRM, assignment, notes, document review and activation.
- Seller and delivery account operations; Daily Help professional and service configuration.
- Order changes, cancellation, notes, events, refunds and returns.
- Complaint policy configuration and seller suspension controls.
- Seller commercial terms, billing, reconciliation, statements and financial reports.
- Privacy request triage, compliance settings, security audit, MFA and diagnostics.

Admin APIs are feature-specific; exact routes and permission boundaries are in [API](API.md).

## Cross-portal workflow map

| Workflow | Participants | Server-owned control |
|---|---|---|
| Sign-in and role switch | All roles | OTP, session, active role and handoff |
| Seller onboarding | Seller applicant, Admin | Contact verification, document scan and manual activation |
| Catalogue and checkout | Seller, Buyer | Seller ownership, current price, stock and offer validation |
| Multi-seller order | Buyer, Sellers, Delivery | Seller-owned suborders and checkout group |
| Seller-direct payment | Buyer, Seller, Admin | Payment state and evidence; external settlement not inferred |
| Delivery | Seller, Delivery, Buyer | Claim/assignment, pickup, OTP and fulfilment state |
| Returns | Buyer, Seller, Delivery, Admin | Eligibility, return receipt, refund record and external seller payment |
| Daily Help | Buyer, Professional, Admin | Slot reservation, booking, start/completion OTP |
| Seller billing | Seller, Admin | Commercial terms, statements, allocation, credit and ledger |
| Privacy request | Account holder, Admin | User ownership, admin triage and audit |

## Authority and evidence

- Backend session identity, role, ownership and state transitions are authoritative.
- Source implementation does not prove that provider credentials are configured or that a hosted journey has passed.
- Test evidence and hosted runtime evidence belong in release verification, not in this functional map.
