# Seller Portal Source Inventory

**Scope:** source-backed W0 inventory for seller web changes in PR #450.
**Inspected branch:** `docs/seller-portal-large-pr-plan`.
**Baseline:** `main` at `31b036e7744ec63809cd9508786600d86d3c8b8d`.
**Status:** partial source inventory; not an authorization/security sign-off.

## 1. Entry point and presentation ownership

| Concern | Source | Observed responsibility |
|---|---|---|
| Seller route compatibility | `src/components/Seller/SellerDashboard.tsx` | Compatibility export to the feature portal |
| Seller orchestration | `src/features/seller/SellerPortal.tsx` | Loads seller profile, products, orders, discounts, documents, onboarding and seller payments; owns active workspace and store/account actions |
| Workspace navigation | `src/components/Seller/SellerWorkspaceNavigation.tsx` | Home, Orders, Products, Returns, Complaints, Purchase bills, Bargaining, Add/Edit Product, Discounts and Payments |
| Home | `src/components/Seller/SellerOverviewWorkspace.tsx` | Task-first order and inventory attention |
| Orders | `src/components/Seller/SellerOrdersWorkspace.tsx` | Search/filter, order queues and existing seller order/payment actions |
| Products | `src/components/Seller/SellerInventoryWorkspace.tsx` | Catalogue search, stock filters and product actions |
| Returns | `src/components/Seller/SellerReturnsWorkspace.tsx` | Return decision, receipt and seller-recorded refund workflow |
| Complaints | `src/components/Seller/SellerComplaintsWorkspace.tsx` | Complaint list and seller response |
| Payments | `src/components/Seller/SellerPaymentWorkspace.tsx` | Seller payment destination, payment records and supported ledger presentation |
| Purchase bills | `src/components/Seller/SellerPurchaseInvoiceWorkspace.tsx` | Upload, OCR/manual review, item correction/skip and confirmed inventory posting |
| Address | `src/components/Seller/SellerAddressEditor.tsx` | Seller shop address/map-pin editing |

## 2. Seller API surface observed in source

| Seller capability | Frontend client | Backend controller / route family |
|---|---|---|
| Current seller, address, availability | `src/services/domains/sellerApi.ts` | `SellerController`: `GET /sellers/me`, `PUT /sellers/me/address`, `PUT /sellers/me/availability` |
| Catalogue CRUD | `sellerApi` | `SellerController`: `GET/POST /sellers/me/products`, `PUT/DELETE /sellers/me/products/{productId}` |
| Orders and status | `sellerApi` | `SellerController`: `GET /sellers/me/orders`, `POST /sellers/me/orders/{orderId}/status` |
| Bill discounts | `sellerApi` | `SellerController`: `GET/POST /sellers/me/discounts`, `DELETE /sellers/me/discounts/{ruleId}` |
| Seller documents and onboarding status | `sellerApi` | `SellerDocumentController`: `GET/POST /sellers/me/documents`; onboarding status is read through the seller API client |
| Payment destination | `src/services/domains/sellerPaymentsApi.ts` | `SellerPaymentController`: `GET/PUT /sellers/me/payment-destination` |
| Complaints and response | `sellerPaymentsApi` | `SellerPaymentController`: `GET /sellers/me/complaints`, `POST /sellers/me/complaints/{issueId}/response` |
| Seller payments and decision | `sellerPaymentsApi` | `SellerPaymentController`: `GET /sellers/me/payments`, `POST /sellers/me/payments/{paymentId}/decision` |
| Seller refund record | `sellerPaymentsApi` | `SellerPaymentController`: `POST /sellers/me/payments/{paymentId}/refund` |
| Returns | `src/services/domains/sellerReturnsApi.ts` | `SellerReturnController`: `GET /sellers/me/returns`, `POST /sellers/me/returns/{returnId}/decision`, `POST /sellers/me/returns/{returnId}/receipt`, `POST /sellers/me/returns/{returnId}/refund` |
| Purchase invoices | `src/services/domains/sellerPurchaseInvoiceApi.ts` | `SellerBusinessController`: `GET/POST /sellers/me/purchase-invoices`, `GET /{invoiceId}`, `POST /{invoiceId}/retry-ocr`, `POST /{invoiceId}/items`, `PUT /{invoiceId}/items/{itemId}`, `POST /{invoiceId}/items/{itemId}/skip`, `POST /{invoiceId}/post-to-inventory`, `POST /{invoiceId}/complete-review` |
| Commercial terms and ledgers | `sellerPurchaseInvoiceApi` | `SellerBusinessController`: `GET /sellers/me/commercial-terms`, `GET /sellers/me/subscription-invoices`, `GET /sellers/me/commission-ledger` |
| Bargaining/chat | `src/services/domains/negotiationChatApi.ts` and existing chat context | Existing negotiation/chat workflow; endpoint/state inventory still needs a dedicated pass |

## 3. Server-side identity and ownership observations

- `SellerController` accepts the bearer token and delegates current-seller resolution to `SellerService.getCurrentSeller`; its operations call seller-service methods with that authenticated token.
- `SellerPaymentController` resolves the current seller from the bearer token and passes the resolved seller ID into payment, destination and complaint service calls.
- `SellerReturnController` resolves the current seller before seller return actions and passes seller ID/user ID to the return service. Buyer and delivery endpoints use explicit role checks.
- `SellerDocumentController` and `SellerBusinessController` are the seller-document/invoice controller sources to inspect alongside their services for final owner-scope confirmation.
- These controller observations do **not** prove every service/repository query is owner-scoped, nor do they prove every frontend route guard is correct. Do not treat this inventory as IDOR testing or a security approval.
- Seller-direct payments and seller-executed refunds remain the product boundary. Seller-entered references are not platform/provider settlement evidence.

## 4. Tests and workflow registration

- `tests/sellerExperience.test.mjs` is registered in `.github/workflows/e2e-login.yml` under frontend checks.
- `tests/sellerBusinessManagement.test.mjs` remains registered and covers the seller purchase-bill entry and review contract.
- The new seller experience test currently uses source-contract assertions for the navigation, action feedback, workspaces, mutation reconciliation, workspace persistence and token foundation. It is not a substitute for component interaction tests or authenticated seller browser journeys.

## 5. Remaining W0 work — do not mark complete

1. Trace every seller route, alias, route guard, role/session transition, deep link, refresh and browser-back behavior from the router and auth context.
2. Trace each seller client method to exact HTTP method/path, DTO, controller, service and repository ownership predicate. Include negotiation/chat and onboarding/document status paths.
3. Record every visible action against allowed current states, server transition validation, conflict handling and tests.
4. Verify seller ownership at service/repository level for product, order, discount, document, payment, complaint, return and purchase-invoice records; add negative cross-seller tests only where gaps are found.
5. Map each mutation to pending/success/failure/outcome-unknown behavior and verify whether an authoritative read endpoint exists.
6. Capture actual screenshots and run responsive/accessibility/performance checks; source inspection cannot close those gates.

No backend endpoint, DTO, service, repository, authorization rule, schema, migration, payment flow or hosting setting is changed by PR #450.
