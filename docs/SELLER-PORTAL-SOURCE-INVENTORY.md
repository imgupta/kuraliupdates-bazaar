# Seller Portal Source Inventory

**Scope:** source-backed seller web inventory, current Orders workspace and remaining ownership/security audit.
**Inspected branch:** `main`, including PR #472 seller order-card changes.
**Latest UI baseline:** PR #472 merge `d248645a5f96978933ae6c0d6507ca30961f359c`.
**Status:** partial source audit; targeted service-level ownership tests are merged. Not a complete authorization/security sign-off.

## 1. Entry point and presentation ownership

| Concern | Source | Observed responsibility |
|---|---|---|
| Seller route compatibility | `src/components/Seller/SellerDashboard.tsx` | Compatibility export to the feature portal |
| Seller orchestration | `src/features/seller/SellerPortal.tsx` | Loads seller profile, products, orders, discounts, documents, onboarding and seller payments; owns active workspace and store/account actions |
| Workspace navigation | `src/components/Seller/SellerWorkspaceNavigation.tsx` | Home, Orders, Products, Returns, Complaints, Purchase bills, Bargaining, Add/Edit Product, Discounts and Payments |
| Home | `src/components/Seller/SellerOverviewWorkspace.tsx` | Task-first order and inventory attention |
| Orders | `src/components/Seller/SellerOrdersWorkspace.tsx` | Search/filter, single visible order cards with products/quantities, seller charges, financial breakdown, UPI decisions, COD collection guidance and unavailable-item actions (PR #472) |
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


## 6. Post-merge seller ownership audit — 29 November 2026

**Inspected baseline:** `main` at `4e2275b83ead897ef614eaa6a4fbedee26e742dd`.

The following source paths were re-read after the seller portal merge. The findings below describe the inspected code paths; they are not a formal security certification or proof against every route and persistence edge case.

| Capability | Identity resolution | Record-owner enforcement observed |
|---|---|---|
| Seller profile/address/availability | `SellerService.getCurrentSeller` requires active SELLER session, resolves user from session, then seller profile | Profile is resolved from authenticated user; address/availability mutations operate on that resolved entity |
| Products | `SellerController` delegates token to `SellerService` | List query uses seller ID; update/delete load product then compare its seller ID before write |
| Orders | `SellerService` resolves current seller | List query uses seller ID; status mutation locks order and compares its seller ID before transition |
| Discounts | `SellerService` resolves current seller | List query uses seller ID; delete checks rule seller ID before deletion |
| Payment destination | `SellerPaymentController.currentSeller` resolves seller via active seller session | Destination read/write SQL is constrained by seller ID |
| Payments/refunds | Controller resolves current seller and passes seller ID | Payment decision and refund lock query constrain both payment ID and seller ID; seller payment list filters by seller ID |
| Complaints | Controller resolves current seller and passes seller ID | List joins order owner; response query constrains issue ID and order seller ID |
| Returns | Controller resolves current seller and passes seller ID | Seller list filters by seller ID; mutation lock and returned record query constrain return ID and seller ID |
| Seller documents | Controller validates active SELLER session and maps user ID to seller profile | Metadata query uses seller ID; repository exposes document ID + seller ID lookup; admin document access uses admin guard |
| Purchase invoices | Business controller resolves active SELLER session and seller profile | Invoice header and mutations constrain invoice ID + seller ID; item update/skip/post paths join or check the seller-owned invoice header |

### Negative-test evidence added in this follow-up

- Existing `SellerServiceTest` already covers another seller's product update/delete, order status mutation, discount deletion and seller-scoped product/order/discount lists.
- Added `SellerDirectPaymentServiceTest` cases asserting another seller cannot confirm a payment or record a refund; the service's locked lookup includes payment ID and seller ID and no write follows a missing owner-scoped record.
- Added `SellerReturnServiceOwnershipTest` cases asserting another seller cannot approve a return, confirm receipt or complete a refund; the locked lookup includes return ID and seller ID and no write follows a missing owner-scoped record.
- These are service-level Mockito tests. They do not replace Oracle-backed integration tests, HTTP/security-filter tests with two real seller sessions, or a full IDOR matrix.

### Remaining security and navigation closure

1. Complete route and alias inventory, including `PortalAppShell`, auth context role switching, expired/revoked session handling, browser history, direct links and refresh.
2. Trace bargaining/chat and seller onboarding/document status routes end-to-end, including their repository predicates and negative cross-seller cases.
3. Add Oracle-backed integration tests using two independent seller identities for product, order, discount, document, payment, complaint, return and invoice records.
4. Inspect all service methods and SQL in the seller domain for indirect joins, child-row mutations and race conditions; this pass focused on the controller/service paths listed above.
5. Confirm method-level authorization and filter behavior for all MVC and non-MVC endpoints; do not infer route security solely from controller naming or frontend visibility.

## 7. Accessibility and responsive validation evidence

Follow-up implementation now:
- Associates visible labels with return rejection reason, return inspection notes and refund reference fields.
- Labels the complaint response field and purchase-bill file input; the upload help text is connected with `aria-describedby`.
- Exposes the shop-address editor as a labelled modal dialog.
- Routes seller neutral surfaces, text, borders and focus outlines through the scoped semantic token palette; reduced-motion preferences suppress seller transitions/animations.

Automated source-contract regression assertions were added to `tests/sellerExperience.test.mjs`. They verify markup contracts, not actual rendered accessibility.

Still required before claiming accessibility/device sign-off:
- Keyboard-only and screen-reader test with focus entry/return and modal focus containment.
- Contrast audit for every status/action state, including blue/amber/rose/green combinations.
- Actual 320, 360, 390, 768 and 1024+ CSS px viewports, 200% zoom and iOS/Android browser checks.
- Low-end Android and throttled-network test with large seller catalogue and concurrent refresh/mutation.
- Consented seller pilot and owner-approved rollout decision.

No production seller workflow, seller pilot, screen-reader session, physical-device test or Oracle-backed cross-seller test is claimed by this source audit.


## 8. PR #451 merged evidence and residual gaps — 29 November 2026

PR #451 merged as `6a2045b201b248dd2ee093cdc1656cfcbd9a773e`. Exact-head automated checks passed, including 478 backend tests, frontend checks/build, browser Playwright E2E, dependency scan, CodeQL Java/JS, OWASP ZAP staging baseline and Docker/complexity/source audits.

Additional service-level negative tests now cover:
- Seller payment confirmation and refund attempts against another seller's payment.
- Seller return approval, receipt confirmation and refund attempts against another seller's return.
- The tests assert owner-scoped locked lookup misses and no JDBC write on cross-seller access.

These are Mockito/service-level tests. They do not prove Oracle SQL behavior, HTTP filter-chain enforcement for two independently authenticated sellers, all indirect child-row access, race behavior or the complete route-to-repository graph.

**Remaining authorization/security work:**
1. Add isolated Oracle-backed integration fixtures for two distinct seller identities and cover product, order, discount, document, payment, complaint, return and purchase-invoice records.
2. Trace every seller route/controller/client method through service and repository/native SQL, including indirect joins, child rows, chat/bargaining, onboarding and document status.
3. Verify role/session transitions, aliases, direct links, refresh/back/history, expired/revoked sessions and unauthorized seller state.
4. Review concurrency/race conditions and ensure no mutation occurs after ownership mismatch.

**Remaining experience/release work:** implement modal focus containment/restoration; perform keyboard-only and screen-reader testing; audit all status/action colour combinations for WCAG 2.2 AA; test 320/360/390/768/1024+ px and 200% zoom; profile low-end Android and slow networks/large catalogues; obtain consented seller pilot evidence and owner rollout approval.

No Oracle-backed two-seller test, manual screen-reader/physical-device test, seller pilot or production deployment is claimed by PR #451.

## 9. Four-section seller navigation follow-up — 29 November 2026

Branch `feat/seller-simple-navigation-notifications-refunds`, base `299ccb591edd1f636ee334bb0e176d02c89e2259`:

| Primary section | Existing workspaces grouped beneath it |
|---|---|
| Home | Overview |
| Orders | Orders; Returns & refunds |
| Products | Inventory; Add/Edit product; Purchase bills; Discounts |
| Store & support | Store settings; Payments & refunds; Customer issues; Buyer chats |

Source changes in the initial implementation checkpoint:
- `src/components/Seller/SellerWorkspaceNavigation.tsx`: four primary sections plus contextual secondary navigation; desktop buttons and mobile select; current workspace announced through a polite live region.
- `src/features/seller/SellerPortal.tsx`: Store settings for open/close and address; existing payment records/refund actions are no longer hidden; opt-in page-visible browser order alerts.
- `src/components/Seller/SellerInventoryWorkspace.tsx`: accessible low-stock/out-of-stock summary filters and explicit per-product stock health labels.

Seller activity alerts now use the existing 15-second order polling: new orders, newly observed cancellations and increases in unresolved customer issues create an in-page alert that rings every eight seconds until acknowledged. Browser notifications remain permission-gated and are shown for new orders when the page is hidden. Audio requires a user gesture in browsers that enforce autoplay restrictions. Alerts are in-memory for the active page session; there is still no service worker, background push, durable inbox or delivery guarantee when the seller page is closed. The polling cadence is unchanged.

The current item-level return API is for delivered/completed orders. The current seller payment refund action is payment-record scoped. Neither is a safe implementation of pre-fulfilment item-level out-of-stock partial refunds. That feature remains blocked on a dedicated Orders-domain API/data contract and explicit business-rule approval; do not represent it as delivered.

No API/DTO/schema/migration/auth/payment-flow/hosting change is included. Exact-head verification and human release gates remain open.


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


## 29 November 2026 — PR #453 unavailable-item workflow source additions

The earlier source-inventory note that pre-fulfilment partial refunds were unimplemented is superseded by the current PR branch source. New source locations:

| Layer | File | Responsibility |
|---|---|---|
| Seller UI | `src/components/Seller/SellerOrdersWorkspace.tsx` | Accepted-order priority, item detail, unavailable quantity selection, refund execution/reconciliation UI |
| Seller orchestration | `src/features/seller/SellerPortal.tsx` | Loads adjustment records, submits idempotent item adjustment, reconciles uncertain mutations |
| Seller API | `src/services/domains/sellerApi.ts` | Seller adjustment list/create, destination reveal, external refund state endpoints |
| Buyer UI | `src/components/Buyer/BuyerOrderAdjustmentPanel.tsx` | Shows unavailable quantities/refund state and collects buyer refund destination |
| Buyer tracking | `src/components/Buyer/OrderTrackingPage.tsx` | Hosts adjustment/refund panel |
| Buyer API | `src/services/domains/buyerApi.ts` | Buyer adjustment reads and refund destination submission |
| Backend service | `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerOrderAdjustmentService.java` | Orders-domain validation, locks, pricing, adjustment/refund state machine and audit/outbox writes |
| Encryption | `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/RefundDestinationCrypto.java` | AES-GCM encryption/decryption of buyer-supplied destination |
| Controllers | `SellerController.java`, `BuyerController.java` | Role-scoped seller and buyer endpoints |
| Schema | `backend-java-spring/src/main/resources/db/migration/V61__seller_order_item_unavailability_and_refunds.sql` | Adjustment batch/item/event tables and indexes |
| Test | `backend-java-spring/src/test/java/com/kuraliupdates/bazaar/service/RefundDestinationCryptoTest.java` | Encryption round-trip and tamper rejection |

Normal seller/buyer list responses include only masked destination details. The seller reveal endpoint is a separate explicit POST and records an audit event. Do not expose ciphertext or plaintext destination in logs, notices or ordinary list responses.

Source presence does not prove migration execution, Oracle behavior, CI success or production runtime acceptance.


### 29 November 2026 — refund overlap and return safeguards

- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerDirectPaymentService.java`: whole-payment buyer refund requests and seller refund initiation lock the order and reject overlap with positive item-level adjustment refunds.
- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerReturnService.java`: return quantity checks and buyer eligibility subtract unavailable quantities; return amount applies original order-level discount factor.
- `src/components/Buyer/BuyerReturnPanel.tsx`: quantity selector uses remaining returnable quantity.
- Exact-head verification at `a62f04171959f3cadf22c5e4c478a8c6f6c20ca8`: backend 490 tests and frontend passed; read-only smoke 8/8; E2E 5 passed/7 skipped due unconfirmed staging OTP suppression; dependency, CodeQL, ZAP, Docker exclusion, complexity and source-size/duplication passed. Oracle migration and transactional staging are still not verified.


## Visible seller form labels — 30 November 2026

- Product add/edit form: every field has a visible label; stock field has persistent explanatory help linked with `aria-describedby` and contextual unit text.
- Bill discount configuration: minimum bill amount, discount type/value and optional description are visibly labelled.
- Purchase-bill manual line entry: product name, quantity and unit cost are visibly labelled.
- Existing visible labels in order search/status filters, unavailable-item quantities/reasons, refund references/failure reasons, return handling, complaint responses, UPI destination, address editor and inventory filters remain in place.
- Automated seller experience regression assertions cover these labels and stock guidance. Human screen-reader, keyboard, viewport and device checks remain separate release gates.
- Scope is frontend-only: no API/DTO/schema/migration/auth/payment/hosting/runtime change and no stock transaction semantics change.


## 1 December 2026 — unified seller order card (PR #472)

- `src/components/Seller/SellerOrdersWorkspace.tsx` now renders products/quantities, order total, seller charges, snapshot-backed financial breakdown and payment state inline rather than behind collapsible sections.
- Seller-direct UPI confirmation/rejection actions remain attached to the relevant payment record. COD instructions are informational and tell the seller to collect at handover; no COD confirmation endpoint/state transition was added.
- Seller order acceptance/ready-for-pickup and unavailable-item reporting remain in the same order workflow. No backend/API/DTO/schema/migration/auth/payment semantics changed.
- Exact-head browser E2E and frontend checks passed on PR #472. Manual responsive/accessibility/device validation remains open.
