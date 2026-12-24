# C2 — API surface and contract cleanup

**Workstream:** Initial-codebase cleanup C1–C4  
**Branch:** `cleanup/c2-admin-seller-location-review-service`  
**Base:** `main` at PR #517 merge commit `3bd3f049fe980ec263bd1a00c86ed366697a41d8`  
**Status:** In progress. This document records completed, testable slices; it does not mark C2 complete.

## Scope

## Execution decision — 24 December 2026

The repository owner has directed that the remaining C2 work be completed in this existing PR without further test-case implementation or expansion. Accordingly:

- Do not add new unit, integration, browser E2E, mutation, or other test cases as part of the remaining work.
- Do not spend additional implementation time on the 86 outstanding browser E2E candidates. Record this as an explicit owner-approved coverage waiver, not as completed or passing coverage.
- Continue the non-test work: source-level controller/service boundary review, duplicate-route disposition, frontend caller/shared DTO reconciliation, request/response and validation contract reconciliation, API documentation and generated OpenAPI alignment.
- Existing test and security workflows may run as part of normal CI. Report their actual state; never describe skipped or unrun checks as passing.
- Keep all implementation and documentation changes on this PR's existing head branch. Do not create a follow-up implementation PR.
- Preserve the protected security, ownership, transaction, idempotency, audit and financial invariants. Do not change schema/Flyway, secrets, provider configuration, shared Oracle data or deployed environments.

This decision changes the remaining work priority; it does not waive correctness, documentation, security or production-code requirements.


Operation-level tracking for all 289 expanded method/path operations is maintained in [C2 Operation Contract Matrix](C2-OPERATION-CONTRACT-MATRIX.md). The matrix intentionally distinguishes a service-boundary extraction from full caller/security/contract/test/OpenAPI evidence. The C1 inventory CI guard now verifies that the matrix has exactly the same 289 method/path/handler rows as the source-generated route manifest; this guards completeness and drift, not the truth of pending evidence cells.

1. Consolidate duplicate or inconsistent API routes only after proving all UI, E2E, operational and external consumers.
2. Reconcile request/response DTOs and frontend callers against controller serializers and validation.
3. Align route-level authentication, role and resource-ownership checks without weakening existing controls.
4. Move SQL, persistence orchestration and business validation out of controllers into services/repositories.
5. Keep `docs/API.md` and generated OpenAPI behavior aligned with the actual controller contract.

## Protected boundaries

- Preserve all current buyer, seller, delivery, Daily Help and admin capabilities.
- Preserve HttpOnly sessions, CSRF, OTP/MFA, role isolation and ownership checks.
- Preserve immutable financial snapshots, append-only ledgers/adjustments, idempotency and transactional/locking behavior.
- Do not remove C3 identity, bearer-bridge, legacy-data, schema or historical-record compatibility in C2.
- Do not alter Flyway migrations, schema baseline, secrets, provider configuration or deployed environments.

## Implemented C2 slices

### C2-001 — Seller commercial terms persistence boundary

- Moved seller commercial-term input validation, seller existence check, effective-date defaulting, and Oracle MERGE persistence from `AdminSellerCommercialController` into `SellerCommercialTermsService`.
- Kept the HTTP route `PUT /admin/sellers/{sellerId}/commercial-terms`, request field names, response fields, administrator authorization and database semantics unchanged.
- Added service tests for normalized valid terms, invalid pricing models/rates, required positive subscription/hybrid amounts, and missing sellers.
- Expanded `docs/API.md` with the request contract, validation behavior and unchanged-wire-contract statement.
- No frontend caller change is required because the route and wire payload are unchanged.


### C2-002 — Admin seller billing proof read boundary

- Moved top-up existence checks, proof metadata listing, top-up/proof-scoped retrieval and BLOB extraction into `SellerBillingProofService`.
- Kept explicit `ROLE_ADMIN` authorization and HTTP download headers in `AdminSellerBillingProofController`.
- Preserved both existing endpoint paths, metadata response fields, media type, sanitized attachment filename and `no-store` response policy.
- Added service tests for metadata-only listing, missing top-up, top-up/proof scoping and byte retrieval.
- Added the service test to the focused Maven CI regression set and documented both endpoints in `docs/API.md`.

### C2-003 — Admin diagnostics read boundary

- Moved database/schema status, signed-in administrator account presence, allowlisted table counts and Flyway history reads into `AdminDiagnosticsService`.
- Kept `GET /admin/diagnostics`, its dynamic response keys and the existing `/admin/**` security boundary unchanged.
- Preserved best-effort degradation behavior: database and migration failures remain represented in response status fields, and individual table-count failures remain isolated.
- Added focused service tests for healthy diagnostics, database/history degradation, and individual table-count failures.
- Added the service test to the focused Maven CI regression set and documented the endpoint response in `docs/API.md`.

### C2-004 — Seller application review service boundary (merged; exact-head validation passed)

- Moved audit reads, administrator assignment validation and persistence, document review validation and persistence, audit writes, and quarantined-document download reads into `SellerApplicationReviewService`.
- Preserved the four existing admin routes, request/response fields, active-admin assignment requirement, application/document scoping, clean-scan verification/download gate, rejection reason validation and download headers.
- Made assignment and document-review changes transactional so the data update and audit event commit or roll back together.
- Added focused service tests for inactive administrator assignment, quarantined-document verification, missing rejection reason and document/application scoping.
- Added the service test to the focused Maven CI regression set.

## C2 completion criteria

- [x] Consumer inventory is recorded for all 289 controller operations in the operation matrix, including explicit backend-only operations, compatibility aliases and owner-waived browser E2E candidates.
- [x] Every operation has an operation-matrix entry for authentication, role, ownership, request/response, validation, caller and source notes; dedicated field-level contracts are documented for buyer checkout/refunds, seller purchase invoices, negotiation and seller applications.
- [x] Duplicate-route disposition audited in [C2 Route Duplicate Disposition](C2-ROUTE-DUPLICATE-DISPOSITION.md): 289 unique method/path pairs, no exact duplicate operation; the legacy public OTP alias is intentionally retained.
- [x] Controller-owned JDBC/inline SQL and controller transaction wrappers are absent across the 41-controller scan; remaining direct SellerRepository access is limited to session-bound seller-profile resolution. Business persistence/orchestration is delegated to domain services.
- [x] All 12 changed frontend domain API modules and shared apiTypes.ts are free of `any`; TypeScript check and production build passed on the preceding completed code-bearing CI run; the latest code-bearing CI run is pending.
- [ ] Complete generated OpenAPI field/property-description parity across the 289 operations. The existing Springdoc structural contract verifies method/path and request-body schema presence, but does not prove every property description/validation annotation matches the source-level docs.
- [ ] Existing tests remain as-is per owner instruction. Test coverage expansion is waived; current test failures/unrun checks remain visible and are not treated as passing.
- [ ] Frontend API callers and shared DTOs use one canonical contract per capability; remaining field/type drift must be resolved without changing protected wire behavior.
- [x] Springdoc generated HTTP method/path parity is asserted against registered production controller operations.
- [ ] Field-level request/response schema and validation descriptions match source. All 258 distinct route paths from the 289-operation matrix are present in `docs/API.md`; field-level semantics still require source reconciliation.
- [ ] Non-test correctness gates: exact-head source review, frontend/backend build, security scans, API/OpenAPI and documentation alignment. Any unrun or failing workflow remains explicitly reported; test-case expansion is owner-waived.

## Current limitations

- The C1 inventory is a source annotation manifest and controller-level crosswalk, not a runtime route registry or method-level authorization proof.
- All 289 source method/path operations now have matrix rows and the 41-controller consumer/security/test crosswalk is maintained separately. The matrix still marks generated OpenAPI parity and a number of dedicated browser E2E flows as pending; populated source/test references are not a claim of runtime route registration or browser verification.
- Canonical frontend DTO/API consolidation and field-level request/response schema reconciliation remain non-test work items. Duplicate-route disposition is complete and recorded in `C2-ROUTE-DUPLICATE-DISPOSITION.md`. The purchase-invoice inventory posting extraction is implemented in `SellerPurchaseInvoiceInventoryService` (C2-041); the earlier C2-040 note that it remained in the controller is superseded by C2-041.
- The C2-001 change intentionally does not claim that the broader C2 criteria are complete.


### C2-005 — Seller document service boundary (merged; exact-head validation passed)

- Moved document-type/MIME/size/signature validation, document persistence, scanner configuration lookup, malware scan state transitions, seller-scoped metadata and document reads, rescan behavior, clean-scan enforcement, and verification updates into `SellerDocumentService`.
- Kept seller bearer-session/profile checks, explicit administrator role checks, multipart binding and HTTP download response construction in `SellerDocumentController`.
- Preserved all six existing routes, seller/document scoping, accepted file types and 5 MiB limit, scanner-disabled exception, quarantine behavior, verification reason constraints and download security headers.
- Added service tests for upload validation, clean and failed scans, scanner-disabled behavior, seller-scoped metadata/lookups, verification gates and admin audit identity; simplified controller tests to verify authentication and delegation.
- Added `SellerDocumentServiceTest` to the focused Maven CI regression set and documented the endpoint contracts in `docs/API.md`.


### C2-006 — Financial reconciliation detail read boundary (merged; exact-head validation passed)

- Added `SellerFinancialReconciliationReadService` for seller search, seller-scoped order financial detail, and invoice-notice outbox status reads.
- Kept all existing HTTP routes, admin authorization checks, query normalization/length validation, response keys and 404 behavior unchanged.
- Kept invoice notice delivery explicitly disabled; a PENDING outbox row is not represented as sent or delivered.
- Added focused service tests for bounded seller search, parameterized search, seller/order scoping, missing snapshot handling, financial child reads and disabled notice delivery semantics.
- Added the service test to the focused Maven CI regression set.
- The paginated reconciliation orders, summary, issue queries and invoice-PDF lookup remain in the controller for a subsequent separately tested extraction; no financial writes, ledger mutation, snapshot updates or schema changes are included.


### C2-007 — Paginated reconciliation orders read boundary (implementation in progress)

- Move the paginated seller/order reconciliation query, count query, optional order/payment/invoice filters and bounded offset pagination from `AdminSellerFinancialReconciliationController` into `SellerFinancialReconciliationReadService`.
- Preserve the existing GET route, ADMIN authorization, date-range validation, page/size bounds, response keys (`items`, `total`, `page`, `size`), ordering, filter semantics and parameterized SQL.
- Preserve seller scoping across invoice joins and financial ledger/charge subqueries. This is read-only and does not reconstruct missing snapshots or mutate financial records.
- Add service tests for parameter binding, date upper-bound behavior, pagination metadata, invoice filters and invalid filter rejection.

### C2-007 — Paginated reconciliation orders read boundary (merged; exact-head validation passed)

- Moved the paginated seller/order reconciliation count query and row query from `AdminSellerFinancialReconciliationController` into `SellerFinancialReconciliationReadService.orders(...)`.
- Preserved route, ADMIN authorization, six-month date-range validation, page/size bounds, response keys, ordering, seller-scoped invoice joins and supported invoice status filters.
- Added focused tests for parameter binding, pagination metadata, invoice filters and invalid filter rejection. Exact-head backend, frontend, browser E2E/read-only smoke, CodeQL, dependency, OWASP ZAP and Docker security checks passed before merge.

### C2-008 — Reconciliation summary and issue read boundary (merged; exact-head validation passed)

- Move the seller-scoped reconciliation summary aggregate and bounded issue-list query into `SellerFinancialReconciliationReadService`.
- Preserve summary aggregates, issue codes/descriptions, date/status filters, invoice-status semantics, ordering and 500-row issue cap.
- Keep reads parameterized and read-only; preserve immutable snapshots and append-only ledger semantics.
- Add focused service tests for summary aggregation, filter binding, issue classification/bounds and invalid invoice filters.
- Invoice PDF seller lookup was extracted separately in C2-009; invoice rendering/generation remains in `SellerBillingInvoiceService`.

- C2-008 exact-head browser E2E/read-only smoke, backend, frontend, CodeQL, dependency, OWASP ZAP and Docker security checks passed; PR #512 was squash-merged at `704edd60966718c392a9b19147cd5eca55da6899`.

### C2-009 — Invoice PDF seller lookup service boundary (merged; exact-head validation passed)

- Moved the invoice-ID-to-seller-ID lookup from the admin reconciliation controller into `SellerFinancialReconciliationReadService.invoiceSellerId(...)`.
- Preserved `GET /admin/seller-billing/invoices/{invoiceId}/pdf`, explicit `ROLE_ADMIN` authorization, missing-invoice 404 behavior, invoice rendering delegation, PDF content type, attachment filename and `Cache-Control: no-store`.
- Kept PDF generation/rendering in `SellerBillingInvoiceService`; this slice only extracts the read query. No financial writes, invoice mutation or schema changes.
- Added focused tests for bound invoice lookup and missing-invoice 404 behavior. Exact-head backend, frontend, browser E2E/read-only smoke, CodeQL, dependency, OWASP ZAP and Docker security checks passed.
- PR #513 squash-merged at `2f57f9b73c70e43922b357f4f73fed8a597e18eb`.

### C2-010 — Privacy and compliance service boundary (merged; exact-head validation passed)

- Moved privacy notice metadata reads, notice acknowledgement persistence, privacy request creation/listing/status updates, compliance configuration reads/writes and security-audit inserts into `PrivacyComplianceService`.
- Preserved all eight routes, public notice metadata access, user scoping, admin-only operations, request/response fields, validation, Oracle MERGE idempotency, due-date calculation and query ordering.
- Kept principal extraction and admin authorization in the controller; made each write and its audit event transactional. No schema or migration changes.
- Added focused service tests and the regression workflow entry. Exact-head backend, frontend, browser E2E/read-only smoke, CodeQL, dependency, OWASP ZAP and Docker security checks passed.
- PR #514 squash-merged at `046e90ee36df0fef200034fe1dbe97e693d8c4b2`.

### C2-011 — Return policy service boundary (merged; exact-head validation passed)

- Move return-policy listing, category/window validation, insert/update persistence and append-only policy event creation from `AdminController` into `ReturnPolicyService`.
- Keep the exact root-administrator check in the controller and preserve both routes, response aliases, accepted category patterns, whole-number day validation, limits and error messages.
- Keep policy mutation and its event record in one transaction. No schema, migration, frontend or deployment changes.


### C2-012 — Daily Help configuration service boundary (merged; exact-head validation passed)

- Move the administrator Daily Help turnaround-configuration JDBC read, numeric/range validation and update from `AdminController` into `DailyHelpConfigurationService`.
- Preserve GET/PUT `/admin/daily-help/configuration`, the `turnaroundBufferMinutes` response key, null-value default of 15, accepted numeric range 0–120, exact whole-number conversion behavior and existing SQL setting key.
- Keep the existing admin route security boundary and preserve the setting's use by Daily Help booking availability checks. Add focused service tests and the backend CI regression entry.
- No schema/Flyway, frontend, booking lifecycle, provider or deployment changes.
- Added `DailyHelpConfigurationServiceTest` to focused backend CI. Exact-head frontend, backend, browser E2E/read-only staging smoke, CodeQL, dependency, OWASP ZAP and Docker security checks passed; PR #516 squash-merged at `7100fa394cdea66a8586b9d31c4cf61384a1727a`.

### C2-013 — Admin delivery configuration service boundary (merged; exact-head validation passed)

- Moved the existing GET/PUT `/admin/delivery/configuration` SQL read, required-field and optional route-capacity validation, and transactional update from `AdminController` into `DeliveryConfigurationService`.
- Preserved every response alias, SQL column, numeric range, integer conversion, flag acceptance rule, optional-field fallback, ETA zero-to-null behavior and `maxDeliveryWindowGapMins` semantics. The `/admin/**` security boundary and current admin UI payload contract remain unchanged.
- Kept runtime delivery/checkout/route consumers and their configuration read methods unchanged. No schema/Flyway, frontend, payout snapshot, route lifecycle or deployment changes.
- Added focused service tests and backend CI coverage; exact-head frontend, backend, browser E2E/read-only staging smoke, CodeQL, dependency, OWASP ZAP and Docker security checks passed. PR #517 squash-merged at `3bd3f049fe980ec263bd1a00c86ed366697a41d8`.

### C2-014 — Admin seller location review service boundary (implemented in consolidated PR #518; exact-head validation pending)

- Move seller lookup, coordinate validation/update, approval/rejection validation, seller persistence and the matching `ADMIN_ACCOUNT_AUDIT` insert from `AdminController` into `AdminSellerLocationReviewService`.
- Preserve POST `/admin/sellers/{sellerId}/location`, the existing request and response fields, coordinate numeric/finite/range checks, approval coordinate requirement, rejection reason requirement/500-character limit, status codes and audit action/status/reason semantics.
- Keep principal extraction and the `/admin/**` security boundary in the controller. Keep seller self-service address changes resetting `locationVerified=false` unchanged.
- Preserve the existing AdminSellerManagement UI caller; add focused service tests, backend CI coverage and API/C2 documentation. No schema/Flyway, frontend, route, delivery, or deployment changes.


### C2-015 — Admin account support operations service boundary (implemented in consolidated PR #518; exact-head validation pending)

- Move the account directory role projection, buyer contact/address validation and persistence, account status validation and session invalidation, session revocation, and account audit reads from `AdminController` into `AdminAccountManagementService`.
- Preserve the five existing route paths, response fields, HTTP status/body behavior, role projection and search semantics, contact uniqueness checks, root-admin/self-protection rules, status/reason constraints and audit action/field semantics.
- Keep authentication principal extraction and HTTP response mapping in the controller. Keep account mutation, session invalidation and audit persistence transactional.
- Add focused service tests and backend CI coverage; update the API reference. No session model, token format, C3 identity bridge, schema/Flyway, frontend or deployment changes.


### C2-016 — Admin seller and delivery account operations service boundary (implemented in consolidated PR #518; exact-head validation pending)

- Move seller/buyer/delivery list projections, seller profile validation/update/audit, seller document approval gates, seller rejection and delivery-agent approval/rejection from `AdminController` into `AdminSellerOperationsService`.
- Preserve the existing route paths, response DTOs, root-admin requirement for seller profile edits, seller-document approval gates, status values and 404 behavior.
- Keep seller profile persistence and its audit event transactional. Do not change seller onboarding, document verification, seller commercial terms, delivery dispatch/route lifecycle or financial behavior.
- Add focused service tests and backend CI coverage; update API documentation.


### C2-017 — Admin analytics read service boundary (implemented in consolidated PR #518; exact-head validation pending)

- Move demand/locality/category aggregation and top search-trend reads from `AdminController` into `AdminAnalyticsService`.
- Preserve the two GET routes, response DTOs, current source tables, category/locality ordering, 30-day search window and top-20 limit.
- Keep the operations read-only; do not change financial snapshots, order totals, seller/inventory state, search analytics retention or schema.
- Add focused service tests, backend CI coverage and API documentation.


### C2-018 — Daily Help admin helper directory read boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved the /admin/daily-help/helpers directory repository read and DailyHelpProfessionalResponse projection from AdminController into the read-only DailyHelpService.getAllProfessionalsForAdmin() method.
- Preserved the route, response DTO and ordering behavior (findAll() repository order); the controller keeps its existing /admin/** security boundary and delegates only.
- Added a focused service test verifying the repository-backed projection and updated the API reference.
- Removed obsolete repository/JDBC dependencies and imports from AdminController after verifying they were no longer used by its remaining operations.
- No schema/Flyway, frontend, booking lifecycle, OTP, professional verification/availability, payout or deployment changes.

## Consolidated PR #518 current state

- C2-014 through C2-018 are implemented in the single umbrella PR; exact-head validation remains pending after each new commit.
- C2 completion is **not** achieved: the 289-operation caller/auth/ownership/validation/test/OpenAPI crosswalk, duplicate-route evidence, remaining controller-to-service extractions outside the completed slices, frontend DTO reconciliation and generated OpenAPI comparison are still open.
- Do not merge until all completion criteria above are met and every required check passes on the final exact PR head.


### C2-019 — Admin order read service boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved the admin order directory filtering/sorting/projection and read-only order event history, internal-note listing and refund listing from AdminOrderController into AdminOrderReadService.
- Preserved all GET routes, root-administrator checks, search/status semantics, null-safe descending placement-time ordering, SQL projections, parameterized order scoping and not-found behavior.
- Added focused service tests and registered AdminOrderReadServiceTest in the backend CI regression set.
- Left order edits, checkout-group cancellation, inventory restoration, item quantity/financial recalculation, refund requests, refund processing, commission ledger reversal, audit and customer-notice writes unchanged in the controller. These mutations need a dedicated invariant-preserving extraction and are not claimed complete by this slice.
- No schema/Flyway, frontend, payment-provider, financial snapshot, ledger or deployment changes.


### C2-020 — Admin order internal-note write boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved internal support-note validation, note insert and matching ORDER_EVENT insert from AdminOrderController into transactional AdminOrderSupportService.addInternalNote(...).
- Preserved POST /admin/orders/{orderId}/notes, root-admin authorization, 1–2000 character trimmed note validation, response fields, actor email, event type/details and shared timestamp.
- Kept the note row and audit event in one transaction so partial writes cannot commit.
- Added focused service tests for valid note/audit writes, blank/oversized rejection and missing-order behavior; registered the test in backend CI.
- No schema/Flyway, frontend, customer-notice, refund, inventory or deployment changes.


### C2-021 — Admin order buyer/contact detail update boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved order row locking, buyer name/phone/email and delivery address/locality normalization and validation, change detection, persistence, admin audit, order event and customer-notice outbox insert from AdminOrderController into AdminOrderSupportService.updateDetails(...).
- Preserved PATCH /admin/orders/{orderId}, root-admin authorization, all field defaults/limits/normalization, existing error response text, no-op behavior (save without audit/outbox when values are unchanged), audit action, event type, outbox event/message and transaction boundary.
- Added focused service tests for successful audited updates and invalid-phone rejection before persistence. The test is covered by the existing backend focused-regression CI command.
- Checkout cancellation, inventory restoration, item quantity/financial recalculation and refund request/processing paths remain unextracted due to their stock-locking, immutable snapshot, refund-basis, append-only ledger and idempotency invariants.
- No schema/Flyway, frontend, payment-provider, financial snapshot or deployment changes.


### C2-022 — Admin checkout cancellation and stock restoration boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved checkout-group lookup/locking, requested-order membership verification, COD/unpaid/pre-fulfilment/rider/batch eligibility checks, inventory-item presence checks, product stock aggregation/locking/restoration, cancellation status updates, admin audit, order events, customer-notice outbox inserts and group save into AdminOrderFulfillmentService.cancel(...).
- Preserved POST /admin/orders/{orderId}/cancel, root-admin authorization, optional reason/default, checkout-group atomicity, already-cancelled child handling, deterministic product lock order (TreeMap), Math.addExact overflow behavior, response projection and transaction boundary.
- Added focused tests for multi-seller grouped stock restoration/audit writes, paid-order rejection before stock mutation and replayed cancellation not restoring stock twice. Registered the test in backend CI.
- Item quantity/financial recalculation and refund request/processing remain unextracted; their stock and immutable financial snapshot/commission-ledger invariants require dedicated service tests before moving.
- No schema/Flyway, frontend, payment-provider or deployment changes.


### C2-023 — Admin order item quantity, stock and total update boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved order row locking, pre-fulfilment/rider/batch eligibility checks, request item-set/quantity validation, deterministic product stock locking and delta adjustment, negotiated/unit price total calculation, subtotal/order-total delta recalculation, order save, event insert and customer-notice outbox insert into AdminOrderItemService.updateItems(...).
- Preserved PUT /admin/orders/{orderId}/items, root-admin authorization, accepted status set, exact existing item-set requirement, whole-number quantity range 1–999, duplicate item rejection, TreeMap product lock ordering, stock sufficiency semantics, negotiated-price preference, HALF_UP rounding, total delta behavior, event text and customer-notice text.
- Added focused tests for quantity/stock/total update, insufficient stock rejection before order mutation, rejection of fractional and duplicate item quantities, and rejection of fulfilled/unknown item sets. Registered the test in backend CI.
- No schema/Flyway, frontend, payment-provider, financial snapshot or deployment changes.


### C2-024 — Admin refund request and processing transaction boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved paid-order eligibility, order row locking, seller-return/adjustment/legacy-refund conflict checks, refund amount validation/caps, required product commission basis validation, immutable financial snapshot basis resolution (with pre-V67 fallback only when no snapshot exists), unknown prior-basis guard, cumulative basis/amount caps, refund insert, audit event and customer notice outbox into AdminOrderRefundService.requestRefund(...).
- Moved provider-reference validation, order/refund scoped REQUESTED row lock, conditional REQUESTED-to-PROCESSED transition, stored commission basis lookup, seller commission ledger reversal, event and customer notice outbox into AdminOrderRefundService.markRefundProcessed(...).
- Preserved existing routes, root-admin authorization in controller, SQL predicates, messages, rounding, status transition and one-transaction behavior. Ledger reversal still delegates to SellerCommercialLedgerService.reverseCommission using the stored product-only basis and refund ID as idempotency reference.
- Existing focused AdminOrderRefundCommissionBasisTest cases now exercise the controller-to-service path and remain registered in backend CI.
- No payment provider call, schema/Flyway, frontend, financial-history rewrite or deployment change.


### C2-025 — Seller billing payment instruction read/write boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved active payment instruction listing and admin replacement persistence into SellerBillingInstructionsService.
- Preserved GET /sellers/me/billing/payment-instructions and PUT /admin/seller-billing/payment-instructions, seller session-role check and administrator authority check in the controller, supported UPI/BANK_TRANSFER methods, method-specific required fields, response shape, active-row deactivation before insert and transaction boundary.
- Added focused service tests for active instruction reads, replacement persistence ordering/normalization and method-specific validation. Registered in backend CI.
- No schema/Flyway, payment provider, credentials, frontend or deployment changes.


### C2-026 — Search analytics validation, attribution, rate-limit and persistence boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved query normalization/length validation, verified-principal attribution, anonymous IP vs authenticated-user rate-limit key selection, rate-limit enforcement and SearchTrendEntity persistence into SearchAnalyticsService.
- Preserved POST /analytics/search response semantics (400 for invalid query, 202 after recording), normalized/display query behavior, 255-character limits, anonymous 600/min and authenticated 300/min thresholds, and rejection of client-supplied userId attribution.
- Added service tests for normalization, authenticated/anonymous attribution, rate limiting and invalid-input rejection; updated controller delegation tests and registered the service test in backend CI.
- No schema/Flyway, frontend, rate-limit policy or deployment changes.


### C2-027 — Seller billing summary read-model boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved seller billing summary aggregation into SellerBillingSummaryService, including prepaid credit/consumption/restoration, commission net, subscription amount, unbilled platform charges, invoice due, available credit, outstanding amount, recent order charges, top-ups, prepaid ledger, invoice projection and active platform-fee status.
- Preserved seller ownership resolution in the controller, existing SQL predicates and ordering/limits, calculation/rounding semantics, invoice service integration, response keys and explicit notice that customer delivery fees are not seller charges.
- Added a focused service projection test and registered it in backend CI.
- No schema/Flyway, billing rule, financial ledger, payment provider, frontend or deployment changes.


### C2-028 — Prepaid top-up request-information and seller-resubmission boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved admin request-for-information and seller resubmission validation/state-transition SQL into SellerPrepaidTopupReviewService.
- Preserved POST /admin/seller-billing/topups/{topupId}/request-info and POST /sellers/me/prepaid-topups/{topupId}/resubmit, admin authority and seller-session ownership checks in the controller, trimmed required notes, allowed source states, pending top-up requirement, sellerId predicate and response fields.
- Added service tests for valid transitions, seller scoping, blank-note rejection and invalid-state conflict; registered in backend CI.
- No schema/Flyway, financial ledger, payment provider, frontend or deployment changes.


### C2-029 — Seller prepaid adjustment ledger transaction boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved administrator prepaid credit/debit validation, seller row lock, credit/debit balance aggregation, negative-balance prevention, immutable prepaid ledger insert and matching billing adjustment record insert into SellerPrepaidAdjustmentService.
- Preserved POST /admin/seller-billing/sellers/{sellerId}/adjustments, ROLE_ADMIN check in controller, CREDIT/DEBIT values, ₹1,000,000 maximum, HALF_UP scale-2 rounding, reason normalization, lock order, ledger reference/description, actor attribution and atomic dual inserts.
- Added focused tests for ledger+adjustment creation, negative-balance rejection and invalid input rejection; registered in backend CI.
- No schema/Flyway, existing ledger rewrite, payment provider, frontend or deployment changes.


### C2-030 — Prepaid top-up payment-proof validation and storage boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved base64 decoding, 1-byte–5-MiB size bounds, PDF/JPEG/PNG MIME and magic-byte signature validation, seller-owned pending-top-up verification, safe filename normalization, SHA-256 hashing and proof BLOB insert into SellerPrepaidTopupProofService.
- Preserved POST /sellers/me/prepaid-topups/{topupId}/proof, active seller session and seller identity resolution in controller, error statuses/messages, proof metadata response, stored hash and transaction boundary.
- Added focused tests for valid PDF proof, sanitized filename/hash-bound insert, invalid signature/base64/oversize rejection and non-owned/non-pending top-up rejection. Registered in backend CI.
- No storage-provider, schema/Flyway, frontend, payment-provider or deployment changes.


### C2-031 — Seller billing credit-note issuance and prepaid restoration boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved credit-note validation, invoice owner resolution, seller-then-invoice row locking, deterministic SHA-256 idempotency key derivation, replay consistency checks, remaining invoice value cap, append-only credit-note insert, allocation restoration ordering, linked prepaid CREDIT ledger inserts, paid amount/status reconciliation and outstanding calculation into SellerBillingCreditNoteService.
- Preserved POST /admin/seller-billing/invoices/{invoiceId}/credit-notes, ROLE_ADMIN check in controller, idempotency key scope (invoice + actor + key), 16–100 key length, 500-character reason limit, ₹1,000,000 amount cap, same-key replay/no-double-restoration behavior, immutable original invoice source and transaction boundary.
- Existing SellerBillingCreditNoteTest now exercises the controller-to-service path for allocation restoration and idempotent replay; registered in backend CI.
- No schema/Flyway, ledger rewriting, payment-provider, frontend or deployment changes.


### C2-032 — Admin prepaid top-up directory read boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved admin top-up directory query and status filtering into SellerPrepaidTopupDirectoryService.
- Preserved GET /admin/seller-billing/topups, ROLE_ADMIN authorization in controller, pending-first ordering when unfiltered, supported PENDING/VERIFIED/REJECTED filters, normalized status binding and response columns.
- Added focused tests for unfiltered ordering, supported status binding and invalid status rejection; registered in backend CI.
- No schema/Flyway, top-up decision state machine, payment proof, financial ledger or deployment changes.


### C2-033 — Seller prepaid top-up submission and admin verification boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved seller top-up amount/method/reference validation, pending top-up insert and duplicate transaction-reference handling into SellerPrepaidTopupService.submit(...).
- Moved admin decision validation, top-up row lock, pending-state guard, conditional status transition, verified prepaid ledger CREDIT insert, invoice prepaid allocation and credit-policy recording into SellerPrepaidTopupService.decide(...).
- Preserved POST /sellers/me/prepaid-topups and POST /admin/seller-billing/topups/{topupId}/decision, seller identity and ROLE_ADMIN checks in controller, ₹1–₹10,00,000 range, UPI/BANK_TRANSFER methods, UTR regex, duplicate conflict, required rejection reason, exactly-one-row transition and verification side effects order.
- Added service tests for pending submission/no early credit, duplicate reference conflict, verify ledger+allocation+credit policy and reject-without-credit. Registered in backend CI.
- No schema/Flyway, payment-provider confirmation, financial ledger rewrite, frontend or deployment changes.


### C2-034 — Seller invoice detail and outstanding projection boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved seller invoice detail line retrieval, empty-lines invoice existence/ownership check, invoice header projection and credit/debit-note-aware outstanding calculation into SellerBillingInvoiceService.sellerInvoiceDetail(...).
- Preserved GET /sellers/me/billing/invoices/{invoiceId}, seller identity resolution in controller, sellerId-scoped SQL joins/lookup, 404 behavior, exact invoice and line response keys, and inclusion of issued credit/debit note totals without mutating original invoice source.
- Added focused tests for invoice detail projection and missing/non-owned invoice behavior; registered SellerBillingInvoiceServiceTest in backend CI.
- Removed direct JdbcTemplate dependency from SellerBillingController after confirming its remaining billing reads/writes are service delegates.
- No schema/Flyway, financial ledger, payment provider, frontend or deployment changes.


### C2-035 — Seller commercial terms and commission ledger read boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved effective seller commercial terms lookup/default projection and seller-scoped commission ledger history query into SellerCommercialReadService.
- Preserved GET /sellers/me/commercial-terms and GET /sellers/me/commission-ledger, seller session ownership resolution in controller, effective-date cutoff using Asia/Kolkata date, latest effective rule ordering, awaiting-configuration default response and newest-first ledger ordering.
- Added focused tests for unconfigured defaults, configured effective terms and seller-scoped commission ledger read; registered in backend CI.
- No commercial pricing, commission accrual/reversal, ledger write, schema/Flyway, frontend or deployment changes.


### C2-036 — Seller purchase invoice review directory boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved seller purchase invoice NEEDS_REVIEW directory query into SellerPurchaseInvoiceDirectoryService.
- Preserved GET /sellers/me/purchase-invoices, authenticated seller ownership resolution in controller, sellerId predicate, NEEDS_REVIEW-only filter, newest-first order and single latest draft limit.
- Added a focused service test for seller scoping and ordering; registered in backend CI.
- No OCR behavior, purchase invoice mutation, inventory posting, schema/Flyway, frontend or deployment changes.


### C2-037 — Admin seller application directory read boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved seller application directory search/status SQL, parameter binding, row projection and result limit into SellerApplicationDirectoryService.
- Preserved GET /admin/seller-applications, existing security-filter enforcement, status normalization, case-insensitive owner/email/shop search, wildcard escaping for percent/underscore, response field names and 200-row newest-first cap.
- Added focused tests for normalized filters, escaped search binding, result cap/order and unfiltered query shape; registered in backend CI.
- No application state transitions, contact verification, seller application tokens, document handling, schema/Flyway or deployment changes.


### C2-038 — Seller application detail read and continuation-token verification boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved seller application JSON/status/assignee/timestamp projection and continuation-token verification into SellerApplicationReadService.
- Preserved admin and seller detail routes, not-found and invalid-token responses, SHA-256 token hash comparison via MessageDigest.isEqual, expiry check, tokenHash/tokenExpiresAt removal from returned data and applicationId projection.
- Controller retains the same read helper signatures and all caller workflows; seller token remains hashed/time-limited and is never returned.
- Added focused tests for admin projection/secret removal, valid/invalid token and expired/missing application; registered in backend CI.
- No application token format, contact verification, application mutation, document lifecycle, schema/Flyway or deployment changes.


### C2-039 — Seller purchase invoice detail and OCR classification read boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved seller-scoped purchase invoice header, ordered line-item projection, OCR text retrieval, parser classification and point-of-sale receipt review warning into SellerPurchaseInvoiceReadService.
- Preserved GET /sellers/me/purchase-invoices/{invoiceId}, sellerId-scoped header/OCR queries, line ordering, response fields and SALES_RECEIPT reviewMessage behavior. Existing controller helper delegates to this service for other purchase invoice workflows too.
- Added focused tests for seller-scoped detail projection and receipt classification; registered in backend CI.
- No OCR execution/retry, invoice mutation, inventory posting, schema/Flyway, frontend or deployment changes.


### C2-040 — Seller purchase invoice line review and completion boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved manual line validation/insert, pending line review and price/discount/gross-margin projection, seller-scoped skip transition and complete-review state checks into SellerPurchaseInvoiceReviewService.
- Preserved POST manual item, PUT line review, POST line skip and POST complete-review routes; seller identity resolution in controller; NEEDS_REVIEW invoice ownership; quantity/cost/name/unit bounds; MRP/selling-price constraints; HALF_UP discount calculation; pending/confirmed line requirements; and explicit separation between review completion and inventory publication.
- Added focused tests for manual line creation, review pricing calculations, seller-scoped skip, valid completion and pending/empty line rejection; registered in backend CI.
- Inventory posting remains unchanged in the controller pending separate review of product creation, stock quantity, idempotent item linking and final invoice state invariants.
- No schema/Flyway, OCR, product pricing rules, inventory, frontend or deployment changes.


### C2-041 — Seller purchase invoice inventory posting transaction boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved draft ownership check, confirmed/unlinked line query, bearer-token validation, product category fallback, confirmed line data validation, whole-number stock validation, SellerService product creation, conditional item-to-product linking and final invoice confirmation into SellerPurchaseInvoiceInventoryService.
- Preserved POST /sellers/me/purchase-invoices/{invoiceId}/post-to-inventory, seller profile ownership resolution in controller, confirmed-only/unlinked-only row selection, product request defaults/tags/category, token-based SellerService call, exactly-one-row link and final state transitions.
- Added focused tests for successful product creation/link/completion, fractional stock rejection before product creation, no-lines/missing-token rejection and changed-line conflict preventing invoice completion; registered in backend CI.
- All operations remain in one transaction; a failed product link or invoice completion rolls back the same database transaction. No schema/Flyway, OCR, price-rule, frontend or deployment changes.


### C2-042 — Purchase invoice upload, malware scan, OCR and retry boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved seller approval check, 5-MiB MIME/signature validation, malware scanner configuration and result handling, SHA-256 hash, sanitized filename, OCR extraction, parser classification, prior NEEDS_REVIEW draft lock/replacement, invoice BLOB insert, initial line inserts and read-model response composition into SellerPurchaseInvoiceIngestionService.
- Moved OCR retry seller ownership read, current NEEDS_REVIEW state guard, no-existing-line guard, OCR re-extraction, MANUAL_REVIEW/EXTRACTED state updates and draft-line inserts into the same service.
- Preserved POST /sellers/me/purchase-invoices and POST /sellers/me/purchase-invoices/{invoiceId}/retry-ocr, seller session/ownership resolution in controller, 5-MiB limit, accepted MIME types, magic-byte checks, malware scan behavior, duplicate bill conflict, old draft replacement semantics, OCR response messages and review state transitions.
- Added focused tests for valid scanned/hashed invoice persistence and line parsing, old draft cleanup, invalid file/unapproved seller rejection and infected file rejection; registered in backend CI.
- No malware provider, OCR provider, schema/Flyway, frontend or deployment configuration changes.


### C2-043 — Seller application submission and document-gate boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved application state readiness checks, required owner/email/phone/shop validation, admin-vs-seller agreement semantics, clean document requirements, linked verified lead requirement, SUBMITTED transition, lead conversion update and audit insert into SellerApplicationSubmissionService.
- Preserved both admin and applicant submit routes, token verification through SellerApplicationReadService for applicant path, seller agreement acceptance requirement, SHOP_FRONT_PHOTO/GST/FSSAI conditional clean-document gates, lead ID requirement for seller acceptance and existing response.
- Added focused tests for admin submission and lead/audit side effects, seller-token submission, missing clean document/missing lead rejection and agreement bypass rejection; registered in backend CI.
- No application token format, document upload/scan/verification behavior, schema/Flyway, seller creation or deployment changes.


### C2-044 — Admin seller application status transition and approval gates (implemented in consolidated PR #518; exact-head validation pending)

- Moved allowed transition matrix, mandatory reason validation for ACTION_REQUIRED/REJECTED, application state read, conditional approval document requirements, status update, linked onboarding-lead conversion and audit insert into SellerApplicationStatusService.
- Preserved PATCH /admin/seller-applications/{id}/status, ROLE_ADMIN authorization in controller/security, allowed transitions, conflict/bad-request messages, SHOP_FRONT_PHOTO clean+verified requirement, conditional GST/FSSAI clean+verified requirements, onboarding lead conversion only on APPROVED and audit action naming.
- Added focused tests for valid review transition/audit, complete document-gated approval and lead conversion, invalid transition/missing reason and missing required document; registered in backend CI.
- No seller creation, token, document upload/scan, schema/Flyway, frontend or deployment changes.


### C2-045 — Seller self-service application create/resume command boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved verified user detail projection, application field validation, seller-owned existing application lookup, editable-state resume gate, access-token generation/hash/30-day expiry, application create/update and audit persistence into SellerApplicationCommandService.
- Preserved POST /seller-applications/self, active SELLER session enforcement in controller, server-authoritative owner/email/phone fields, DRAFT/IN_PROGRESS/ACTION_REQUIRED resume states, read-only conflict after submission, response access token semantics and audit action names.
- Added focused tests for new application creation, ACTION_REQUIRED resume/token rotation, submitted application read-only behavior and invalid details; registered in backend CI.
- No token format/TTL, contact verification, application workflow, schema/Flyway or deployment changes.


### C2-046 — Admin and applicant seller application create/update command boundaries (implemented in consolidated PR #518; exact-head validation pending)

- Moved admin draft creation, one-time continuation-token issuance/hash/expiry, admin detail merge/update, applicant-token-authorized detail update, verified-contact immutability checks, validation, ACTION_REQUIRED reopening, audit writes and response projection into SellerApplicationCommandService.
- Preserved POST /admin/seller-applications, PUT /admin/seller-applications/{id}, PUT /seller-applications/{id}; ROLE_ADMIN checks remain in controller/security, applicant token remains checked by SellerApplicationReadService, verified email/mobile cannot be changed on linked applications, admin update clears agreement acceptance and ACTION_REQUIRED returns to IN_PROGRESS.
- Added focused tests for admin draft/token creation, admin update/state reopening, applicant token update and verified-contact tamper rejection; registered under SellerApplicationCommandServiceTest in backend CI.
- No contact verification, token format/TTL, application document, schema/Flyway or deployment changes.


### C2-047 — Seller application document upload and metadata read boundary (implemented in consolidated PR #518; exact-head validation pending)

- Moved document type/MIME/size/signature validation, sanitized filename, quarantine BLOB insert, configurable malware scanning/fail-closed SCAN_FAILED state, scan status update, upload audit and document metadata projection into SellerApplicationReviewService.
- Preserved admin and applicant document upload/list routes, ROLE_ADMIN check and applicant continuation-token plus post-submission editability checks in controller, allowed document types, PDF/JPEG/PNG and 5-MiB limit, magic-byte checks, quarantine/PENDING initial state, malware scan behavior and response fields.
- Added focused tests for clean scan, scanner failure remaining unavailable, invalid type/signature rejection and metadata listing; registered in backend CI.
- No document verification/rejection rules, storage provider, schema/Flyway, frontend or deployment changes.
### C2-048 — Admin Daily Help and return-policy operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all nine admin routes for Daily Help helper directory, verification, availability, turnaround configuration, service catalogue read/create/update and root-admin return-policy read/update to their actual adminApi, admin hooks, tabs/actions, service methods, request DTOs, authorization rules, focused tests and docs/API.md route/contract notes.
- Preserved /admin/** ROLE_ADMIN security. Return-policy routes additionally retain the controller's root-administrator check and append-only KU_RETURN_POLICY_EVENTS audit writes. Helper verification revocation continues to force the helper offline; availability cannot be set to AVAILABLE until verification is active.
- Hardened DailyHelpProfessionalAvailabilityRequest to accept only AVAILABLE/OFFLINE/UNAVAILABLE (case-insensitive, surrounding whitespace accepted; UNAVAILABLE is retained for the existing mobile provider caller) and locality up to the 150-character entity limit.
- Hardened DailyHelpServiceAdminRequest against the actual entity column bounds: category 100, name 150, description 1000, pricing unit 20, price precision 10,2 with minimum 0.01, image URL 500 and active flag 0/1. Existing service normalization, generated IDs, timestamps, status semantics and response shape are unchanged.
- Added focused backend tests for admin service directory projection, create/update/missing-service behavior and DTO validation boundaries. Existing helper verification/availability, Daily Help configuration and return-policy audit tests remain registered in backend CI. Existing tests/adminDailyHelp.test.ts covers the admin UI actions and state transitions.
- No route changes, schema/Flyway changes, financial configuration changes, provider integrations or deployment changes. Dedicated browser E2E and generated OpenAPI parity remain explicit follow-up evidence gates.
### C2-049 — Admin financial configuration request parsing and operation evidence (implemented in consolidated PR #518; exact-head validation pending)

- Moved delivery-commission body parsing from AdminFinancialConfigurationController into AdminFinancialConfigurationService. The controller now retains only ROLE_ADMIN authorization and delegates the unchanged request map; missing/non-numeric rates keep a 400 response, and the service retains rate range/precision, mandatory reason/evidence, exactly-one-row update and append-only audit transaction.
- Added focused service regressions for valid audited commission configuration and null/non-numeric rate rejection, plus controller authorization/delegation tests.
- Reconciled all eight AdminFinancialConfigurationController operations to the actual AdminFinancialConfiguration UI, request DTOs, `/admin/**` ROLE_ADMIN plus controller authorization, server-derived actor, effective-date and field validation, inactive draft/approval invariants, backend tests and API documentation.
- Added focused tax-rule and delivery-classification draft tests, including the persisted supplier-model constraint rejection. Existing tests continue to assert seller/KU tax profile, buyer fee, approval/rejection idempotency and all financial rules remain inactive.
- No route, DTO wire shape, migration, tax activation, checkout, invoice, payment-provider or deployment changes. Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-050 — Admin diagnostics operation-level contract reconciliation (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled GET /admin/diagnostics to the adminApi caller, useAdminDiagnostics/adminDiagnosticsActions workflow, production-smoke operational consumer, SecurityConfig ROLE_ADMIN guard, controller principal-to-email projection, AdminDiagnosticsService, focused controller/service/security tests and docs/API.md response description.
- Confirmed diagnostics are read-only and do not accept a caller-selected account or table name. Table counts are restricted to the service allowlist; individual table-count failures and database/Flyway-history failures degrade into explicit response status fields without aborting the full diagnostics projection.
- No route, schema, Flyway, data mutation or deployment behavior changes. Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-051 — Admin MFA enrollment, recovery and step-up operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all four `/admin/mfa` operations to AdminMfaGate's direct same-origin fetch workflow, authenticated UserEntity/session credential binding, `/admin/**` ROLE_ADMIN security, AdminMfaFilter exemptions/enforcement, AdminMfaService cryptographic/persistence behavior, existing service/filter tests and new AdminMfaControllerTest coverage.
- Added controller tests for status/correlation ID, missing principal, enrollment projection, one-time recovery-code response, secure HttpOnly step-up cookie attributes, current-session verification and missing-session rejection. Registered AdminMfaControllerTest, AdminMfaFilterTest and AdminMfaServiceTest in focused backend CI.
- Documented TOTP one-use counter consumption, AES-GCM secret encryption, hashed recovery/step-up/session tokens, one-time recovery codes, 10-minute `__Host-ku_admin_stepup` cookie and 403 `ADMIN_MFA_REQUIRED` enforcement for every non-MFA `/admin/**` path.
- No auth/session contract, cookie name/flags/TTL, role policy, factor storage schema, migration, provider or deployment changes. Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-052 — Admin seller commercial terms and subscription invoice operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled PUT commercial terms, POST subscription invoice generation, GET subscription invoice directory and POST external payment recording to SellerCommercialTermsService/SellerSubscriptionBillingService, the scheduled monthly invoice worker, admin security/MFA step-up, authenticated actor attribution, seller/invoice scoping, service/controller tests and docs/API.md.
- Added AdminSellerCommercialControllerTest for admin authorization, commercial-term delegation, month normalization, optional seller invoice scope and external-payment actor attribution. Added SellerSubscriptionBillingServiceTest coverage for all-seller and seller-filtered invoice reads. Registered controller/service tests in focused backend CI.
- Documented that no active admin UI caller was located for these four operations; seller self-service commercial-term/subscription invoice reads remain distinct, and the seller billing UI's ordinary invoice-generation endpoint is not treated as a caller for subscription invoice generation.
- Preserved external-payment-only semantics: method/reference validation, seller+invoice row lock, ISSUED-only state transition, append-only negative PAYMENT ledger entry, duplicate reference conflict and no transfer initiation. No routes, schema, payment provider, funds custody, or deployment behavior changed.
- Dedicated admin browser E2E and generated OpenAPI parity remain evidence gates.
### C2-053 — Admin seller financial reconciliation and invoice operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled the nine seller financial reconciliation and commercial statement operations to AdminSellerFinancialReconciliation UI direct fetches, AdminSellerFinancialReconciliationController, SellerFinancialReconciliationReadService, SellerBillingInvoiceService, ROLE_ADMIN plus MFA step-up, seller/invoice scoping, date/pagination constraints, focused service tests and docs/API.md.
- Added AdminSellerFinancialReconciliationControllerTest covering admin authorization, normalized seller search, oversized search rejection, seller-scoped order query and pagination/date validation, summary/issues/order-detail delegation, seller-period invoice preview/generation, seller-scoped PDF resolution/no-store headers and email-status projection.
- Registered the controller, reconciliation read-service and invoice-service test suites in focused backend CI. Existing service tests cover bound filters, issue classification, cross-seller isolation, open-period rejection, preview non-mutation, idempotent invoice issuance, explicit no-email-worker status and invoice seller lookup.
- Preserved commercial-statement-only behavior and NOT_ASSESSED tax; no tax inference, invoice-email delivery claim, payment-provider call, schema/migration, frontend API change or deployment change.
- Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-054 — Admin seller billing debit-note and proof routes (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled POST invoice debit-note issuance and GET top-up proof metadata/download to AdminSellerBillingControls, AdminSellerBillingDebitNoteController/AdminSellerBillingProofController, SellerBillingDebitNoteService/SellerBillingProofService, ROLE_ADMIN plus MFA step-up, invoice/top-up/proof composite scoping, service tests and docs/API.md.
- Added AdminSellerBillingDebitNoteControllerTest for authenticated admin attribution/delegation and non-admin rejection. Added AdminSellerBillingProofControllerTest for metadata listing, topupId+proofId scoping, attachment MIME/name, no-store headers and non-admin rejection.
- Registered both controller tests and SellerBillingDebitNoteServiceTest/SellerBillingProofServiceTest in focused backend CI.
- Preserved debit-note append-only and idempotent replay behavior without rewriting invoice totals. Proof listing remains metadata-only; proof bytes are returned only from the topup-scoped download route with Cache-Control no-store. No storage, schema, provider or deployment changes.
- Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-055 — Admin seller onboarding CRM operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all eight seller-lead CRM routes to SellerOnboardingCRM direct fetches, AdminSellerOnboardingController, SellerOnboardingLeadService, `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up, server-derived admin actor, lead-scoped activity/notes, service state guards, focused tests and docs/API.md.
- Extended AdminSellerOnboardingControllerTest to cover directory filters, assignee/summary/activity/note reads and authenticated-admin OTP resend. Added SellerOnboardingLeadServiceTest cases for terminal status transition rejection, blank note rejection and OTP resend only while contact verification remains pending.
- Registered AdminSellerOnboardingControllerTest, AdminSellerOnboardingControllerSecurityTest and SellerOnboardingLeadServiceTest in focused backend CI.
- Preserved active-admin-only assignee choices, bounded page size and activity history, explicit status transition graph, ISO local follow-up time, note/audit transaction, and actor attribution from the authenticated UserEntity (client-supplied actor is ignored). No OTP secret is returned in admin responses.
- No route, schema, OTP provider, frontend wire contract or deployment changes. Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-056 — Admin seller payment destinations and complaint policy hardening (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all ten AdminSellerPaymentController routes to AdminSellerPaymentReview/AdminComplaintsTab/adminApi callers, SellerDirectPaymentService methods, `/admin/**` ROLE_ADMIN plus fresh MFA step-up, actor attribution, seller/issue scope, service tests, UI validation and docs/API.md.
- Added a shared controller authorization guard to list, issue-directory and COD-settings reads as defense in depth; all existing writes now use the same guard. Added explicit tests for role denial, route delegation and actor email.
- Fixed unsafe request coercions: complaint threshold now requires an exact integer instead of `Number.intValue()` truncation; COD enabled and UPI active require explicit JSON Booleans instead of treating missing/invalid values as false; destination review requires explicit approve/activate Booleans and a nonblank <=500-character reason, and rejects rejected+active combinations.
- Added SellerDirectPaymentServiceTest coverage for unsupported destination/issue filters, invalid complaint thresholds and missing COD seller. Added AdminSellerPaymentControllerTest coverage for admin read/write authorization, actor attribution, strict threshold/Boolean/review validation. Registered both suites in focused backend CI.
- Preserved issue row locking, status transitions, audit records, complaint-suspension recalculation, verified-only UPI activation and existing COD/destination behavior. No payment flow, seller funds, schema, provider, route or deployment changes.
- Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-057 — Admin seller financial report operation contract (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled GET `/admin/seller-financial-reports/summary` to AdminSellerFinancialReports UI date-range generation, AdminSellerFinancialReportsController, SellerFinancialReportService, `/admin/**` ROLE_ADMIN plus controller authentication check and MFA step-up, bounded date validation, report caveats, focused service/controller tests and docs/API.md.
- Added AdminSellerFinancialReportsControllerTest for admin-only access, selected date range delegation and mapping service range errors to HTTP 400; registered controller and service tests in focused backend CI.
- Preserved the service's maximum 12-month report range, separate GMV/KU revenue/cash/tax/unresolved-fee projections and explicit limitations; no unsupported tax inference, financial snapshot mutation, route, schema or deployment changes.
- Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-058 — Auth, OTP, session, portal handoff and profile operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all 16 AuthController operations to authApi/secureApiFetch, AuthPageV2 and role-specific registration/profile/address callers, AuthService, BuyerAddressService, PortalHandoffService, SecurityConfig/CSRF/Origin/rate-limit/session filters, controller/service/repository tests, E2E login/handoff evidence and docs/API.md.
- Added AuthControllerContractTest for OTP send response masking/expiry/cooldown, registration-check null-body 400, CSRF bootstrap, first-party OTP cookie/no-token behavior, non-first-party bearer compatibility, atomic refresh response, role/onboarding projections, current-user/profile update response and dual-cookie logout clearing. Registered auth controller/address/handoff/session/role tests in backend CI and local security suite.
- Fixed a null registration-check body that previously could dereference a null map and return an uncontrolled 500; it now returns a deliberate 400 while preserving the existing identity/role validation path.
- Preserved allowlisted first-party Origin behavior, HttpOnly/Secure/SameSite=Lax session cookie, 30-minute idle and immutable absolute session expiry, one-time hashed portal handoff, role/profile ownership, CSRF double-submit enforcement, address 404 cross-account isolation, and current bearer compatibility. C3 legacy profile linking and bearer-bridge removal are explicitly out of scope.
- Added AuthServiceProfileUpdateTest for active-session ownership, persisted profile field updates, duplicate-phone conflict without save, expired-session rejection and all ProfileUpdateRequest field/phone validation bounds. Registered it in focused backend CI and local security suite. Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-059 — Buyer catalogue, checkout, order, tracking and refund-destination operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all ten BuyerController operations to buyerApi/buyerOrdersApi, ProductService, OrderService, DeliveryConfigurationService and SellerOrderAdjustmentService; recorded public-vs-BUYER-session security, stable buyer identity, order/batch ownership, DTO/idempotency/stock/OTP rules, focused tests, UI/E2E callers and docs/API.md.
- Added buyer controller tests for configured/unconfigured delivery estimate, single-seller checkout buyer/run/idempotency propagation; expanded focused CI with BuyerControllerOrderAuthorizationTest, OrderBuyerAccessPolicyTest, OrderServiceTest and SellerOrderAdjustmentServiceTest.
- Added DeliveryConfigurationServiceTest coverage that configured ETA is returned and unset ETA remains null at the service boundary (controller response retains its documented zero fallback). Added SellerOrderAdjustmentServiceTest coverage proving buyer adjustment cases require ownership of the order and only read batch/item rows for that buyer.
- Preserved public approved-catalogue search, buyer session role rather than primary account role, atomic single/multi-seller stock reservation, checkout idempotency, group cancellation stock restoration, buyer pickup OTP and payment gate, stable-user order history/tracking, encrypted seller-executed refund destination and composite owner scoping.
- No route, checkout/payment method, financial snapshot, schema, refund provider, seller payout or deployment changes. Dedicated buyer browser E2E and generated OpenAPI parity remain evidence gates.
### C2-060 — Buyer seller-direct payment, UTR, refund and complaint operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all seven BuyerPaymentController operations to buyerPaymentsApi, SellerDirectPaymentService, authenticated BUYER session identity, order/group/buyer composite predicates, payment/UTR/refund state transitions, complaint audit/SLA behavior, focused tests and docs/API.md.
- Added BuyerPaymentControllerTest for buyer-role enforcement, seller payment-option lookup, checkout-group/single payment owner propagation, UTR idempotency key and buyer email attribution, refund reason/identity, issue directory and 201 complaint creation. Added SellerDirectPaymentServiceTest for approved/open seller payment options, buyer composite-scoped payment view, checkout group scope, buyer issue directory, invalid UTR/idempotency rejection and invalid issue type rejection before writes.
- Registered BuyerPaymentControllerTest and SellerDirectPaymentServiceTest in focused backend CI.
- Preserved seller-direct UPI semantics: payment options require approved/open seller; buyer payment/group queries always scope to authenticated buyerUserId; UTR is a seller-review submission and never payment confirmation; UTR/idempotency are validated and audited; refunds require confirmed payment and conflict with active item-adjustment refunds; complaints are owner-scoped, audited and receive response/escalation deadlines.
- No payment gateway, automatic transfer, raw financial credential exposure, schema, payment state reinterpretation or deployment changes. Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-061 — Daily Help public booking and professional operations contract reconciliation (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all 20 DailyHelpController operations to dailyHelpApi/dailyHelpProviderApi, buyer/provider role sessions, phone-to-professional ownership, booking/batch assignment, slot/OTP/transition rules, DailyHelpService, controller/service tests, E2E order-daily-help lifecycle and module-boundary checks.
- Added DailyHelpControllerTest coverage for public active service catalogue/availability and authenticated professional self-registration/profile-by-phone ownership. Added DailyHelpServiceTest coverage for active catalogue projection and retained database-aligned DTO bounds.
- Preserved multi-profile account behavior: a BUYER-primary account may access a separate PROFESSIONAL profile only through the authenticated phone mapping and ROLE_PROFESSIONAL session. Buyer phone/name are taken from the authenticated session, not request-supplied identity. Provider booking/job/slot mutations are scoped to the phone-linked professional and the assigned professional on the booking.
- Availability DTO accepts AVAILABLE/OFFLINE and the existing mobile-client UNAVAILABLE alias (case-insensitive/trimmed); locality remains <=150 characters. Slot duration, booking duration, quarter-hour increments, overlap, verified/available state, booking cancellation, one-time start OTP, replay idempotency, completion OTP/reasoned override and actor/time audit invariants remain unchanged.
- Registered DailyHelpControllerTest with DailyHelpServiceTest/DailyHelpSchedulingServiceTest in focused backend CI. Matrix explicitly retains dedicated tests still needed for professional earnings projection, buyer booking list/latest read methods, plus dedicated browser E2E and generated OpenAPI parity.
- No route, booking/payment model, service commission, OTP provider, schema, mobile wire shape or deployment changes.
### C2-062 — Buyer/seller negotiation chat and notification operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all six NegotiationChatController operations to negotiationChatApi/useNegotiationChatState, authenticated BUYER/SELLER active-role headers, buyer email and approved-store participant scoping, NegotiationChatService, controller authorization/service tests, module-boundary and bargain-cart E2E coverage, and docs/API.md.
- Registered NegotiationChatControllerAuthorizationTest in focused backend CI alongside NegotiationChatServiceTest.
- Preserved the private draft-chat behavior: opening a chat does not create an offer, expiry or seller notification until the buyer explicitly sends an offer/message. Message text and offer validation remain in the service; offer responses are limited to supported state transitions. Notifications and mark-read mutations are scoped to authenticated recipient plus active role; foreign buyer/store chats and offers remain inaccessible.
- No route, bargaining price, cart conversion, notification delivery, schema, payment, or deployment changes. Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-063 — Delivery agent portal, pickup/OTP and live tracking operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all 12 DeliveryController/DeliveryTrackingController operations to deliveryApi/trackingApi and the existing iOS tracking caller, DELIVERY session role, stable userId-to-agent profile ownership, row-locked single/group claim, pickup/OTP transitions, delivery payout idempotency, live-location policy, focused tests and docs/API.md.
- Extended DeliveryControllerTest for current agent, availability, route and OTP resend/verification. Registered DeliveryControllerTest, DeliveryControllerRoleTest and DeliveryTrackingControllerSecurityTest in focused backend CI; DeliveryServiceTest and DeliveryTrackingServiceTest remain registered.
- Preserved approved/active/available rider eligibility, no partial checkout-group claim, shared group OTP, seller pickup confirmation, persisted 60-second resend cooldown, no OTP returned to rider, one-time delivery payout, and active-job-only location updates with coordinate bounds.
- Tracking remains owner/assignment scoped: buyer sees delivery OTP only at pickup/out-for-delivery stages; assigned rider never sees buyer OTP; seller and unrelated rider sessions cannot read buyer tracking; rider coordinates are hidden after completion.
- No delivery workflow, payout amount, OTP provider, route, schema, mobile API or deployment changes. Dedicated delivery browser E2E and generated OpenAPI parity remain evidence gates.
### C2-064 — Admin buyer/seller/delivery directory, account support, analytics and location operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled the 20 remaining AdminController operations to their real adminApi.ts/AdminSellerManagement.tsx callers, `/admin/**` ROLE_ADMIN authorization, AdminMfaFilter session-bound step-up requirement, root-admin service guards, authenticated actor attribution, resource target, request/response shape, validation, transaction/audit behavior, focused tests and docs/API.md.
- Added AdminControllerOperationContractTest for the seven directory/analytics reads, seller/delivery approval/rejection 404 mapping, actor propagation for seller/buyer/account/location commands, account audit and delivery configuration reads/writes. Added AdminControllerSecurityTest for anonymous/BUYER denial and ADMIN access to admin directory routes. Registered both in focused backend CI.
- Expanded AdminSellerOperationsServiceTest for buyer/seller/delivery projections, shop-front and food-seller FSSAI approval gates, non-food seller approval, and delivery partner ACTIVE/REJECTED transitions. Existing AdminAccountManagementServiceTest, AdminAnalyticsServiceTest, AdminSellerLocationReviewServiceTest and DeliveryConfigurationServiceTest cover unique buyer contact validation, root/self-account protections, reason-gated status changes, session revocation, audit reads/writes, top-20 search trends, coordinate/rejection reason bounds and delivery configuration alias/range/transaction behavior.
- Corrected the operation matrix to record the additional AdminMfaFilter step-up gate on all 20 AdminController operations; role-only tests are complemented by the existing AdminMfaFilterTest. Buyer profile and seller profile edits retain their extra root-admin `isAdmin=1` service checks.
- No endpoint, DTO wire shape, authorization policy, schema/Flyway, seller compliance, account/session, delivery configuration, financial snapshot, provider or deployment behavior was intentionally changed. Dedicated browser E2E and generated OpenAPI parity remain explicit evidence gates.
### C2-065 — E2E-only support and public health/readiness operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all seven E2E support routes and three HealthController route mappings to staging workflows, E2eRunTagging, E2eOtpCaptureService, E2eFixtureService, E2eRunCleanupService, rate-limit and portal-handoff services, public health consumers, security guards, focused tests and docs/API.md.
- Added E2eAuthControllerTest for staging/strong-secret/allowlist token issuance and fail-closed cases; E2eFixtureControllerTest for run authorization, fixture preparation, expiry cleanup and rate-limit probe bucket cleanup; E2eRunCleanupControllerTest for run-token authorization and no-write-on-rejection; and HealthControllerRouteTest for public liveness/readiness path mappings. Registered these plus existing E2eOtpControllerTest in focused backend CI.
- Preserved the intentionally public outer `/e2e/**` matcher while retaining per-controller guards: E2E auth requires staging, 32+ character flow token and allowlisted identity; fixture and cleanup routes require E2eRunTagging run authorization; OTP capture uses a separate staging-only token and allowlist, returns no OTP on readiness, and consumes latest OTP once within its 180-second TTL.
- Documented that fixture preparation only uses existing approved/active/available profiles bound to the same configured staging identity; the expiry route deletes only expired handoffs; the rate-limit probe proves 429 enforcement and clears its synthetic bucket; destructive run cleanup preflights all tagged relationships and aborts before writes on unsafe data.
- Corrected health API docs to match source: `/health/live` is datasource-free process liveness; `/health` and `/health/ready` share a 3-second datasource validity check and return 503/DEGRADED on failure without exposing SQL details. No separate Flyway readiness query is claimed.
- No customer API, account provisioning, OTP delivery, fixture data policy, cleanup deletion scope, database schema, production health semantics or deployment configuration was changed. Existing E2E and production smoke workflows remain the external integration consumers.
### C2-066 — Buyer and seller immutable order financial summary contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled both OrderFinancialReadController routes to shared OrderFinancialBreakdown buyer/seller views, OrderFinancialReadService, buyer ROLE_BUYER principal ownership, seller bearer+ROLE_SELLER+stable-user seller-profile resolution, order party predicates, immutable snapshot/component and seller ledger reads, focused tests and docs/API.md.
- Added OrderFinancialReadControllerTest for buyer role and identity propagation, seller bearer/session/profile resolution, wrong-role/missing-token/missing-profile rejection. Extended OrderFinancialReadServiceTest for seller-owned snapshot/component/commission and seller-charge projection plus cross-seller 404 isolation. Registered both tests in focused backend CI.
- Preserved read-only snapshot semantics: neither buyer nor seller view recalculates historical price/tax/commission from current configuration. Buyer sees customer payable breakdown; seller sees seller-only commission/platform fee details and persisted seller charges, never buyer delivery fees.
- No snapshot schema, calculation, financial ledger, tax configuration, refund, route or deployment changes. Dedicated browser E2E and generated OpenAPI parity remain evidence gates.
### C2-067 — Privacy notice, data-rights request and compliance configuration operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all eight PrivacyComplianceController operations to the public notice bootstrap, authenticated self-service identity, IndiaComplianceSettings.tsx admin queue/config caller, `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up, request owner and admin actor, PrivacyComplianceService persistence/validation/audit behavior, focused tests and docs/API.md.
- Added PrivacyComplianceControllerTest for public notice metadata, acknowledgement/create/list userId derived only from authenticated principal, missing/malformed session rejection, null/empty mutation-body 400 responses, admin-only queue/update/config access, authenticated actor attribution and root-admin flag behavior. Registered it alongside PrivacyComplianceServiceTest in focused backend CI.
- Added explicit controller guards for null acknowledgement/request/admin-update bodies and empty compliance configuration maps so malformed JSON cannot cause a null dereference/500; service allow-list and validation remain authoritative.
- Preserved idempotent notice acknowledgement and audit; ACCESS/CORRECTION/ERASURE/WITHDRAW_CONSENT/GRIEVANCE request types; <=2,000-character details; 30-day due date; own-request-only listing; OPEN/IN_REVIEW/COMPLETED/REJECTED admin queue; resolution note requirement for COMPLETED/REJECTED; and transactionally audited admin updates.
- Documented the exact compliance configuration allow-list, boolean and minimum-age bounds, explicit rejection of enabling minor registration until parental-consent and child-data safeguards exist, and admin actor attribution. No userId/actorId is accepted from request bodies.
- No privacy request lifecycle, audit schema, notice publication, compliance key, minor-registration policy, financial snapshot, payment or deployment behavior was changed. Dedicated browser E2E for end-user privacy rights remains pending; no direct self-service UI caller was located.
### C2-068 — Seller application review audit, assignment and document operations (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all four SellerApplicationReviewController routes to admin seller-application review consumers, `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up, application/document composite scoping, service validation, authenticated actor attribution, malware scan/download rules, focused tests and docs/API.md.
- Added SellerApplicationReviewControllerTest for audit delegation, assignment and document-review actor propagation, malformed-principal denial, and attachment download headers. Expanded SellerApplicationReviewServiceTest for bounded newest-first audit, active-admin assignment and audit, clean-document verification and audit, clean-only download, and quarantined download rejection. Registered the controller test with existing service tests in focused backend CI.
- Fixed a real audit-identity defect: controller previously used `Authentication.getName()` while SessionAuthenticationFilter stores `UserEntity` as the principal; that could serialize the principal's toString rather than a stable user ID. Assignment and review now require a `UserEntity` principal and pass `userId` to the service, returning 401 for malformed principal. No actor is accepted from request JSON.
- Hardened document response caching: downloads now send `Cache-Control: no-store` in addition to attachment disposition and `X-Content-Type-Options: nosniff`. Service still requires application+document composite match and `SCAN_STATUS=CLEAN`; quarantined/failed files remain 409 and missing/foreign files remain 404.
- Preserved review decisions VERIFIED/REJECTED, rejection reason <=1,000 characters, active-admin-only assignment, null/blank assignment clearing, 200-entry newest-first audit cap, transactional application audit, upload quarantine and malware scan flow. No file storage, MIME allow-list, document size, malware scanner, application lifecycle, database schema or deployment changes.
### C2-069 — Buyer, seller and delivery return lifecycle operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all 12 SellerReturnController operations to buyerReturnsApi/sellerReturnsApi/deliveryReturnsApi, BUYER session identity, session-resolved seller profile, DELIVERY agent ownership, SellerReturnService locking/state machine, service/controller ownership tests, lifecycle E2E evidence and docs/API.md.
- Fixed seller decision coercion: the `approve` field must now be an explicit true/false value. Missing or invalid input returns 400 instead of silently becoming `false` and unintentionally rejecting a buyer's return.
- Added SellerReturnControllerTest for buyer request/eligibility/history identity, seller profile/decision/receipt/refund scope, delivery rider role and lifecycle delegation. Registered controller, service, ownership and refund-guard suites in focused backend CI.
- Preserved delivered-order eligibility, category-specific return windows, remaining quantity after unavailable/previous returns, admin-refund and seller-refund conflict guards, seller row-lock ownership, accepted receipt quantity, seller refund state transitions, rider-before-return lock order, one-rider claim, pickup/handover references, audit events and replay guards.
- No refund amount, payment provider, payout, return policy, schema, route or deployment changes. Dedicated buyer/seller/delivery browser E2E and generated OpenAPI parity remain evidence gates.
### C2-070 — Seller billing invoice directory/PDF, monthly issuance and platform-fee proposal contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled the four pending SellerBillingController operations to seller billing invoice history/PDF consumers and admin invoice generation/platform-fee proposal workflows, active SELLER bearer session/profile ownership, `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up, service validation, stable actor attribution, focused tests and docs/API.md.
- Added SellerBillingControllerContractTest for seller invoice list owner resolution, non-SELLER denial before invoice reads, PDF attachment/no-store/nosniff headers, admin-only monthly generation, admin-only platform-fee draft delegation and top-up decision actor ID. Expanded SellerBillingInvoiceServiceTest for monthly issuance idempotency/open-month rejection and seller-scoped PDF rendering. Registered SellerBillingControllerContractTest and AdminFinancialConfigurationServiceTest in focused backend CI.
- Fixed an audit actor identity defect across AdminFinancialConfigurationService: SessionAuthenticationFilter stores UserEntity as Authentication principal, so `Authentication.getName()` can be the entity's toString rather than stable userId. All financial configuration draft/decision/audit writes now require a UserEntity principal and persist userId; tests were updated and malformed principal fails before writes. SellerBillingController top-up decisions likewise use the authenticated UserEntity.userId.
- Hardened seller invoice PDF response with a sanitized invoice identifier in Content-Disposition, `Cache-Control: no-store`, `application/pdf` and `X-Content-Type-Options: nosniff`; seller invoice list/detail/PDF queries remain scoped to the seller resolved from stable session userId.
- Preserved invoice generation as closed-India-month-only, seller/period idempotent, row-locked, sourced only from unbilled commission/reversal/platform/delivery/rider-payout ledger rows. The email outbox remains PENDING and no invoice is represented as emailed. Platform-fee proposals require bounded FIXED/PERCENTAGE values, <=3 decimal places, change reason and evidence; they always remain unapproved/inactive DRAFT even if request `active=true`.
- No invoice tax treatment, statutory invoice status, seller fee activation, historical snapshot, prepaid allocation, payment provider, database schema, financial ledger, delivery charge, or deployment behavior was changed.
### C2-071 — Seller portal profile, inventory, orders, adjustments/refunds and discounts operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all 18 SellerController operations to sellerApi/SellerPortal, bearer session and token-resolved seller profile, SellerService and SellerOrderAdjustmentService, owner predicates, product/order/discount validation, idempotency and seller-executed refund transitions, focused controller/service tests and docs/API.md.
- Extended SellerControllerAuthorizationTest to cover seller order adjustment listing, unavailable-item batch creation with idempotency key, explicit buyer refund-destination reveal, refund start/version check, seller-reported completion and reasoned no-transfer failure. Added malformed item-list 400 coverage. Registered controller authorization and adjustment service suites in focused backend CI.
- Preserved seller ownership on product CRUD, store address/availability, orders and discounts; seller-only buyer refund destination reveal with audit; immutable buyer destination version guard; no gateway call; seller-reported refund completion; explicit `confirmsNoTransfer=true` before marking refund failed; and seller-caused full refund handling for cancellation after pickup.
- No seller inventory model, price calculation, checkout, discount application, buyer financial snapshot, payment provider, schema, route or deployment changes. Dedicated seller browser E2E and generated OpenAPI parity remain evidence gates.
### C2-072 — Seller subscription invoice history operation contract (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled `GET /sellers/me/subscription-invoices` to `sellerPurchaseInvoiceApi.subscriptionInvoices`, SellerBusinessController's active SELLER bearer-session guard, stable userId-to-sellerId resolution, SellerSubscriptionBillingService seller-scoped read query, focused tests, API docs and controller inventory.
- Added SellerBusinessControllerContractTest for correct seller profile resolution, buyer-role rejection before seller repository/invoice access, and missing seller-profile rejection. Registered it in focused backend CI alongside SellerSubscriptionBillingServiceTest.
- Preserved the route as a read-only invoice-history projection. It does not accept sellerId from the client, expose the all-seller admin directory, initiate payment or mark an invoice paid. UI fetch uses `cache: no-store`.
- No subscription invoice issuance schedule, commercial terms, subscription pricing, payment recording, commission ledger, schema, or deployment behavior was changed. Dedicated browser E2E for the subscription invoice history route remains pending.
### C2-073 — Seller credit policy assessment, admin controls and seller notice operations (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all five SellerCreditPolicyController routes to the admin seller-credit policy/enforcement controls and seller notice UI, `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up, active SELLER bearer-session profile resolution, seller/notice ownership, policy validation, audit behavior, focused tests and docs/API.md.
- Added SellerCreditPolicyControllerTest for seller assessment read/not-found mapping, admin policy and enforcement delegation, stable authenticated admin actor userId, buyer/malformed-principal denial, seller notice owner resolution and foreign notice read rejection. Expanded SellerCreditPolicyServiceTest for successful audited policy update, global enforcement change audit/no-auto-pause behavior, bounded owner notice list, seller-scoped idempotent mark-read, admin pause reason and global gate reason/evidence requirements. Registered both in focused backend CI.
- Fixed the admin audit actor identity defect: policy and global enforcement controllers previously passed `Authentication.getName()` although SessionAuthenticationFilter stores UserEntity as principal. Updates now require a valid UserEntity principal and pass its stable userId to SellerCreditPolicyService; malformed principals return 401 before service writes.
- Preserved PREPAID/POSTPAID, explicit postpaid approval, nonnegative INR amounts up to two decimals, due days 1–90, grace days 0–90, manual pause reason, mandatory change reason/evidence, OFF/WARN_ONLY/ENFORCE, WARN_ONLY notice-only behavior and ENFORCE only at PLACED → ACCEPTED_BY_SELLER. Global gate changes do not automatically pause sellers.
- Seller notices remain sellerId-scoped, newest-first and capped at 100; mark-read uses NOTICE_ID+SELLER_ID, preserves first read timestamp and returns not-found for foreign notices. No automatic payment collection, seller account suspension, order interruption, schema or deployment behavior was changed.
### C2-074 — Seller document upload, metadata, admin review, malware scan and download operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all six SellerDocumentController routes to seller onboarding document upload/status and admin seller-document review workflows, active SELLER bearer-session ownership, `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up, seller/document composite lookup, scan state gates, focused tests and docs/API.md.
- Expanded SellerDocumentControllerTest for admin metadata list, clean attachment download, rescan and verification actor propagation, malformed principal denial, buyer/non-admin denial and missing bearer rejection. Registered it with SellerDocumentServiceTest and existing ClamAvMalwareScannerTest in focused backend CI.
- Fixed admin document verification actor attribution: controller previously passed `Authentication.getName()` although SessionAuthenticationFilter stores UserEntity as principal. Verification now requires a UserEntity principal and persists stable userId. Admin download filename is sanitized again at the response boundary; response remains private/no-store and nosniff.
- Preserved seller upload types, 5 MB limit, PDF/JPEG/PNG MIME and file signature checks, filename sanitization, default ClamAV quarantine/scan behavior, SCAN_FAILED/INFECTED non-downloadability, explicit NOT_SCANNED behavior only while scanning is disabled, seller metadata without binary bytes, composite seller/document lookup, clean-only download, and VERIFIED/REJECTED decisions with 1–1,000-character rejection reason.
- No storage provider, malware scanner, upload size, file MIME allow-list, seller verification lifecycle, document schema, database migration, or deployment configuration was changed. Dedicated browser E2E for admin document review remains pending.
### C2-075 — Public seller onboarding lead, contact OTP and callback operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all four SellerOnboardingLeadController operations to SellerRegistrationWizard/sellerOnboardingApi, SecurityConfig public-route allowlist, normalized contact identity, per-contact/per-lead rate limits, UUID reference validation, OTP channel configuration, lead state machine, consent/callback rules, focused tests and docs/API.md.
- Extended SellerOnboardingLeadControllerTest for malformed UUIDs and missing OTP body/oversized lead fields failing before rate-limit/service access. Existing controller tests cover normalized contact and independent budgets (3/hour contact/email/phone, 3/hour OTP send, 10/15-minute verification, 2/day callback); SellerOnboardingLeadServiceTest covers verification channel/state transitions and callback replay/consent.
- Changed email case folding in both controller and service to `Locale.ROOT`, avoiding locale-dependent email normalization while retaining trim and phone-digit/+91 normalization.
- Preserved the intentionally public unauthenticated entry: it creates/updates a lead only, not an account or seller profile; reusing a lead does not overwrite applicant name before contact verification. OTP values are never returned; at least one enabled contact channel must actually verify; disabled channels are not counted as verified. Callback requires CONTACT_VERIFIED and explicit consent, is single-use and rate-limited.
- No seller registration approval, account provisioning, OTP provider, channel configuration, callback scheduling, lead schema, or deployment behavior was changed.
### C2-076 — Seller UPI destination, complaints, payment decisions and refund operations (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all eight SellerPaymentController operations to `sellerPaymentsApi`, SellerService bearer-session resolution, active SELLER role, sellerId ownership, SellerDirectPaymentService state/ledger behavior, focused tests, portal workflows and docs/API.md.
- Added SellerPaymentControllerTest for seller destination read/save, complaint list/summary/response, payment list/decision/refund delegation, resolved seller/email actor propagation and missing/invalid session rejection. Expanded SellerDirectPaymentServiceTest for seller-owned payment directory and expiry sweep, UTR decision/reason/expiry/audit, refund reference/state transitions, destination approval/validation/reset-to-pending, seller complaint list/summary/response owner scope and audit. Registered controller and service tests in focused backend CI.
- Preserved seller UPI destination rules: only APPROVED seller can submit a valid normalized UPI ID/payee name; any changed destination resets to PENDING_VERIFICATION and inactive until separate admin verification/activation. Buyer UPI options remain unavailable until verified and active.
- Preserved seller issue ownership through order sellerId; seller response is required <=1,000 characters, cannot be added to RESOLVED/CLOSED issue, moves issue to IN_REVIEW and appends an audit event. Complaint summary remains seller-scoped and exposes configurable suspension threshold/state.
- Preserved seller payment list's distributed-safe expiry sweep and sellerId filter; decision locks paymentId+sellerId, only reviews submitted UTRs, requires rejection reason and returns 410 for expired submission. Seller refund state machine remains REQUESTED → INITIATED_BY_SELLER → COMPLETED_BY_SELLER with actual reference required; reject only from REQUESTED and mandatory seller-fault full refund after pickup cannot be rejected.
- No payment gateway, auto-transfer, UTR auto-confirmation, refund completion without external reference, complaint suspension policy, payment schema, financial ledger, or deployment behavior was changed.
### C2-077 — Seller registration draft read, save and delete operation contracts (implemented in consolidated PR #518; exact-head validation pending)

- Reconciled all three SellerRegistrationDraftController routes to SellerRegistrationWizard/sellerApi, bearer-session user ownership, repository primary-key scope, draft size/step validation, recursive sensitive payload stripping, focused security/service tests and docs/API.md.
- Extended SellerRegistrationDraftControllerSecurityTest for empty-body rejection; existing tests verify anonymous denial and that GET/PUT/DELETE always use authenticated userId even when request/query includes another userId. Expanded SellerRegistrationDraftServiceTest for nested-map/list stripping of OTP/token/password/secret/session/cookie/authorization and image/photo/file/base64/dataURL/binary/document payload keys, while retaining ordinary text fields; added the 100KB serialized JSON cap regression. Registered controller-security and service tests in focused backend CI.
- Fixed a UI/service mismatch: backend accepts wizard steps 1–4 and rejects legacy step 5; SellerRegistrationWizard restore now also accepts only 1–4 rather than restoring an obsolete fifth step.
- Draft endpoints remain available to any authenticated account role because buyers/admins may prepare a seller application; ownership is always the authenticated userId, not client input. Files are not persisted in drafts and must be re-selected; successful application submission deletes the draft.
- No seller account creation, application approval, document upload, role promotion, draft schema, retention policy, or deployment behavior was changed.
### C2-078 — Seller registration OTP policy and service-area operation contracts (implemented in consolidated PR #518; full CI validation passed)

- Completed the final seven method/path rows in the 289-operation matrix: both public seller-registration OTP settings aliases; admin OTP settings read, bounded audit history and update; and public seller-service-area read plus admin-only service-area update.
- Traced public OTP policy to SellerRegistrationWizard.tsx and the admin controls/history to SellerRegistrationOtpConfig.tsx. The public aliases expose only required channel flags. Admin routes require ROLE_ADMIN and AdminMfaFilter session-bound step-up; update actor comes from authenticated UserEntity, both booleans are required, at least one channel must stay enabled, changes write before/after audit and config in one transaction, and no-op saves do not create audit rows.
- Traced service-area reads to SellerRegistrationWizard.tsx and adminApi/useAdminConfiguration.ts. GET remains public. PUT retains the existing explicit ROLE_ADMIN controller guard, validates geographic bounds and radius (0–100 km exclusive at zero), rejects (0,0), normalizes coordinate/radius precision, increments version and writes a history snapshot transactionally. Authenticated UserEntity supplies the actor. Explicitly documented that this route is outside `/admin/**`, so AdminMfaFilter's path-based step-up does not apply; no authorization policy was silently changed.
- Added SellerServiceAreaControllerTest and SellerServiceAreaServiceTest for public projection, role denial, authenticated actor, missing config, coordinate/radius validation, rounding, version/history writes, enabled-area distance eligibility and fail-closed disabled/outside cases. Expanded SellerRegistrationOtpConfigServiceTest for changed-value audit, no-op behavior, one-channel invariant and bounded history. Existing SellerRegistrationOtpConfigControllerTest and SellerRegistrationOtpConfigControllerSecurityTest cover public field minimization, partial update rejection, history projection, anonymous/BUYER denial and ADMIN actor attribution.
- Registered all five OTP/service-area controller/service test classes in the focused backend CI command. Updated docs/API.md and CLEANUP-ENDPOINT-INVENTORY.md with the exact callers, public/admin boundary, audit/validation semantics and test evidence.
- Matrix coverage now has no rows marked PENDING across all 289 operations. This closes the operation-level caller/auth/ownership/validation/test/API-doc reconciliation checklist; generated OpenAPI parity and final exact-head full validation remain separate merge gates. No schema, OTP delivery provider, live registration policy, service-area configuration, deployment or staging data was changed.

### C2-079 — Stable admin actor identity and missing seller controller contract suites (implemented in consolidated PR #518; full CI validation passed)

- Fixed audit actor attribution in SellerApplicationController and SellerBillingCompletionController. Their admin mutations previously passed Authentication.getName(); SessionAuthenticationFilter installs the authenticated UserEntity as the principal, so getName() is not a reliable stable user identifier. Admin create/update/upload/submit/status, payment-instruction, request-info, prepaid adjustment and credit-note operations now derive actor from UserEntity.userId.
- Both controller guards now require an authenticated ROLE_ADMIN principal and reject malformed/non-UserEntity principals with 401 before service writes. Existing route paths, request/response shapes, admin role checks, applicant-token flows and seller bearer-session ownership remain unchanged.
- Removed redundant controller-level `@Transactional` wrappers from seller application submission and seller billing instruction/proof/adjustment/credit-note handlers. The corresponding service methods already own their transaction boundaries, so transaction scope now resides with the use case/persistence orchestration rather than the HTTP adapter.
- Added SellerApplicationControllerTest for active SELLER session resolution, application-token read/update/documents/upload and agreement acceptance, post-submission document lock, admin delegation and stable actor attribution. Added SellerBillingCompletionControllerTest for seller profile ownership, seller role rejection, proof delegation, admin write delegation with stable actor ID and malformed-principal denial.
- Registered both controller suites in the focused Maven CI selector. Refreshed the 41-controller crosswalk for BuyerPaymentController, admin seller billing/finance/payment controllers, SellerApplicationController and SellerBillingCompletionController; corrected the Section 2 class inventory so it remains a three-column controller/domain/decision index, not a duplicate crosswalk.
- Updated docs/API.md with the stable UserEntity.userId actor contract and docs/CLEANUP-ENDPOINT-INVENTORY.md with the controller tests and ownership evidence.
- No billing calculation, financial ledger, payment state, applicant token, seller approval, database schema, API route, deployment or staging data changed. Full backend, frontend, browser E2E, read-only smoke, CodeQL, dependency, ZAP and Docker validation passed for the PR head recorded in the CI checks.
### C2-080 — Keep purchase-invoice and prepaid top-up transaction ownership in use-case services (implemented; exact-head validation passed on PR head 03b93af)

- Removed redundant controller-level `@Transactional` wrappers from `SellerBillingController.submitTopup` and `decideTopup`; both operations already enter `@Transactional` methods on `SellerPrepaidTopupService`.
- Removed redundant controller-level `@Transactional` wrappers from `SellerBusinessController.uploadInvoice`, `retryInvoiceOcr` and `postToInventory`; the ingestion and inventory use-case methods already own their transaction boundaries in `SellerPurchaseInvoiceIngestionService` and `SellerPurchaseInvoiceInventoryService`.
- Kept all HTTP mappings, bearer-session seller resolution, payloads, response mapping, transaction semantics and use-case service implementations unchanged. The transaction now starts at the use-case method rather than wrapping the HTTP adapter.
- No schema, Flyway, financial ledger, inventory calculation, OCR provider, payment, deployment or staging data changes.
- Existing controller delegation tests and the transactional service implementations remain the regression evidence; exact-head backend/frontend/E2E/security checks are rerun after this change.
### C2-082 — Remove remaining seller controller persistence wiring and duplicate transaction boundary (implemented; exact-head validation passed on PR head 03b93af)

- Removed unused `SellerRepository` and `ProductRepository` constructor dependencies from `SellerController`; all seller inventory, profile, order, adjustment and discount operations already delegate to `SellerService` or `SellerOrderAdjustmentService`.
- Removed the redundant controller-level read-only transaction from `GET /sellers/me/orders`; `SellerService.getOrders` already owns the read-only transaction.
- No route, DTO, authentication, seller ownership, inventory, order lifecycle, pricing, financial ledger or deployment behavior changed. This is constructor/dependency cleanup only.
### C2-083 — Keep delivery job transaction ownership in DeliveryService (implemented; exact-head validation passed on PR head 03b93af)

- Removed redundant controller-level `@Transactional` wrappers from the DeliveryController read and command handlers. `DeliveryService` already owns read-only transactions for current agent, dispatchable jobs, active route and assigned jobs, and write transactions for availability, claims, grouped claims and pickup confirmation.
- Preserved all delivery route mappings, authenticated DELIVERY principal checks, agent identity/ownership validation, route locking, rider-before-order lock order, pickup transitions, response DTOs and service transaction semantics.
- No delivery workflow, OTP, route planning, payout, schema, API payload or deployment behavior changed.
### C2-081 — Runtime Springdoc route parity against registered controller mappings (implemented; focused and full backend verification passed)

- Added `SpringdocOpenApiContractTest`, which starts the Spring Boot application with an isolated H2 test datasource, disables Flyway for the test context, enables Springdoc only in the test, and authenticates the documentation request as an ADMIN user.
- The test reads the actual generated `/v3/api-docs` document and compares every generated HTTP method/path pair with Spring MVC's registered production `@RestController` mappings. It also requires each operation to declare a 2xx response and each controller parameter annotated `@RequestBody` to have a generated media-type schema. It fails for missing/undocumented routes or missing request/response structure; it does not maintain a duplicate hand-written route list.
- Registered the test in the focused Maven regression selector. The focused regressions and full backend verification completed successfully on commit `80ae6cc0cd496339bfec4c7131476b0139a44fb6`.
- Updated all 289 operation rows in `C2-OPERATION-CONTRACT-MATRIX.md` to record the passing method/path, 2xx-response and request-body-schema-presence checks. Field-level DTO/schema semantics, validation descriptions and `docs/API.md` prose remain a separate review gate. No hosted API-doc exposure, production setting, route, DTO, auth policy, schema, Flyway migration or deployment configuration was changed.
- Remaining: per-operation request/response schema and `docs/API.md` prose reconciliation, plus 96 dedicated browser E2E flows identified across the operation matrix. The isolated local admin-order browser suite added in C2-085 covers ten operations; the other 86 candidate flows are not marked complete by route parity.


### C2-084 — Remove user-input regex work from admin phone normalization (implemented; exact-head validation pending)

- Replaced regex-based phone digit stripping and fixed-length matching in `AdminAccountManagementService` and `AdminOrderSupportService` with explicit ASCII digit loops and a fixed ten-character check. This preserves the existing accepted phone format while ensuring work is linear in the supplied string length and does not invoke a regex engine on untrusted input.
- Added long adversarial input regressions using repeated `!@!.` sequences for buyer profile updates and admin order detail edits. Both assert a 400 validation response and no persistence/audit writes.
- No accepted phone formats, API payloads, account/order data, audit behavior or schema were changed. Full exact-head CodeQL and backend verification is required after the change.

### C2-085 — Isolated admin order browser contract suite (implemented; exact-head validation pending)

- Added `e2e/local/admin-orders.spec.ts` using a synthetic root-admin session, mocked same-origin API responses and no external network access. The suite covers order list filtering, customer/delivery detail edits, COD cancellation reason handling, item quantity updates, history, private notes, refund requests with explicit commission basis, and refund processing with an actual provider reference.
- Added the local Playwright suite to frontend CI via `playwright.local.config.ts`. These tests do not call staging, create business transactions, use staging identities, or change deployed records.
- Updated the 289-operation matrix with ten admin-order browser evidence references and reconciled the remaining source-backed ownership, validation, request/response and backend-test evidence gaps. The remaining browser E2E entries stay pending rather than being marked complete without an implemented test.
- No admin business rule, backend API, order/refund lifecycle, payment provider, financial ledger, database schema or deployment configuration was changed.

### C2-086 — Type admin Daily Help and configuration API contracts (implemented; frontend verification pending)

- Added shared TypeScript wire contracts for admin Daily Help professional/service projections, Daily Help configuration, return policies and seller service-area configuration in `src/services/apiTypes.ts`.
- Replaced `any`/generic record signatures with explicit request and response types for the corresponding `adminApi` operations. The admin helper availability client now includes the backend-supported `UNAVAILABLE` alias alongside `AVAILABLE` and `OFFLINE`.
- Kept URLs, HTTP methods, payload field names, response handling and backend behavior unchanged. No route, authorization, database, schema or runtime behavior changed.
- This is a focused DTO/client alignment slice, not a claim that every domain API module is fully typed. Other `any`-based contracts remain subject to the broader source reconciliation.
- No new test cases were added, per the owner-approved execution decision.

### C2-087 — Type admin directory and analytics API contracts (implemented; frontend verification pending)

- Added shared TypeScript interfaces for the backend `AdminBuyerResponse`, `AdminSellerResponse`, `AdminDeliveryAgentResponse`, `AdminAnalyticsResponse` and `AdminSearchTrendResponse` projections.
- Replaced `any[]`/`any | null` return contracts for admin buyer/seller/delivery directories, pending queues and analytics with explicit DTO types in `adminApi`.
- Kept the backend response fields, endpoint paths, HTTP methods, fallback behavior and wire payloads unchanged. No new tests were added.
- Remaining: other `any`-based operations in `adminApi` and other domain clients still require source-backed DTO reconciliation; this slice does not claim the entire frontend API is fully typed.

### C2-088 — Keep admin order transactions at service boundaries (implemented; verification pending)

- Removed redundant controller-level `@Transactional` and `@Transactional(readOnly = true)` wrappers from `AdminOrderController`.
- Confirmed the five delegated use-case services (`AdminOrderReadService`, `AdminOrderSupportService`, `AdminOrderFulfillmentService`, `AdminOrderItemService`, `AdminOrderRefundService`) declare their own read/write transaction boundaries.
- Kept route mappings, root-admin guard, actor propagation, request/response payloads and service transaction semantics unchanged. No new tests were added.
- Source-reviewed all 41 controller classes represented in the operation matrix: none retains a `JdbcTemplate`/`NamedParameterJdbcTemplate` dependency or inline SQL statement; `AdminOrderController` was the remaining controller with transaction annotations and now delegates transaction ownership to its services.

### C2-089 — Type admin order API operations (implemented; frontend verification pending)

- Added shared TypeScript contracts for the backend `OrderResponse` projection, order items, order history, internal notes and refund projections/results.
- Replaced the corresponding admin order API `any` return types for order listing, detail updates, cancellation, item updates, history, notes and refund operations.
- Kept endpoint paths, HTTP methods, request payloads, response field names and backend behavior unchanged. No test cases were added.
- Remaining `any` return contracts in `adminApi` (complaints/payment destinations, seller documents, diagnostics, financial configuration and other support operations) remain for subsequent source-backed reconciliation.

### C2-090 — Type admin diagnostics and account directory API contracts (implemented; frontend verification pending)

- Added shared TypeScript types for the read-only diagnostics response (database/identity/table-count/Flyway sections) and the unified admin account directory projection.
- Replaced the `any` return types for `getAdminDiagnostics` and `getAdminAccounts` with those explicit contracts.
- No endpoint, payload, authorization or backend behavior changed; no test cases were added.
- `adminApi` still has 16 `any` return signatures. They are limited to the remaining complaint/payment-destination, seller-document, buyer/account mutation/audit, demand analytics, delivery configuration and seller-location methods and require further source-backed DTO alignment.

### C2-091 — Complete explicit return types across adminApi (implemented; frontend verification pending)

- Added backend-source-aligned TypeScript contracts for admin order issues/status updates, complaint suspension policy and history, seller document metadata, malware rescan results and document verification results.
- Replaced the remaining eight `Promise<any>`/`Promise<any[]>` signatures in `src/services/domains/adminApi.ts` with explicit contracts. This completes the `adminApi` return-signature cleanup: no `any` token remains in that module.
- All 27 methods previously returning `any` in `adminApi` have now been typed across C2-086–091. Endpoint paths, HTTP methods, request bodies, response field names and backend behavior remain unchanged.
- No new test cases were added. Frontend typecheck/build on the final PR head remains to be observed from CI.

### C2-092 — Type seller purchase-invoice API contracts (implemented; frontend verification pending)

- Added explicit TypeScript wire types for purchase-invoice list/detail/line records, OCR retry, manual line creation, line review/skip, inventory posting, seller commercial terms, commission ledger and subscription invoices.
- Made the seller purchase-invoice response reader generic and replaced untyped parsed error payload handling with `unknown` plus safe narrowing. The module no longer uses `any` in its response parser or API signatures.
- Kept existing endpoint paths, HTTP methods, payloads, uppercase JDBC projection keys, camel-case action responses and error messages unchanged.
- No test cases were added. The seller purchase-invoice workspace still uses a local generic row adapter; migrating that UI state to these DTOs is separate from the API boundary work.


### C2-093 — Type seller profile, registration, inventory, order-adjustment and discount API operations (implemented; frontend verification pending)

- Added source-aligned shared TypeScript contracts for the seller profile projection, product request/response, seller discount request/response, seller registration draft and save result, seller onboarding status, seller document upload result, seller unavailable-item adjustment case/item, and decrypted refund-destination reveal.
- Replaced sellerApi any return types, any arrays and Record<string, any> request signatures with explicit contracts across profile/address/availability, registration draft, document upload/list, product CRUD, seller order list/status, unavailable-item adjustment/refund lifecycle, and seller discounts.
- Reused shared admin order and seller-document projections where the backend serializes the same OrderResponse and seller document metadata shape. Draft payloads remain Record<string, unknown> because the server intentionally stores a sanitized extensible draft object; this is not widened to any.
- Kept every URL, HTTP method, request body, auth header, fallback and backend behavior unchanged. No test cases were added. Frontend typecheck/build on the exact final PR head remains the validation gate.


### C2-094 — Type buyer profile, address, checkout, adjustment and tracking API contracts (implemented; frontend verification pending)

- Added source-aligned TypeScript contracts for AuthController UserResponse/AddressResponse/AddressRequest/ProfileUpdateRequest, buyer order adjustment projections and refund-destination variants, single/multi-seller checkout responses, and DeliveryTrackingService's live tracking projection.
- Replaced buyerApi and buyerOrdersApi any response/request signatures with explicit DTOs; replaced unsafe order-field casts with the existing Partial<Order> fields and narrowed checkout error/confirmation JSON from unknown.
- Typed trackingApi.getLiveTracking to the exact delivery tracking projection, including conditional delivery OTP and live rider fields. Existing null/fallback behavior is preserved.
- Kept URLs, methods, payload keys, headers, idempotency behavior, response parsing and backend behavior unchanged. No new test cases were added. Exact-head frontend typecheck/build remains pending.


### C2-095 — Complete explicit wire contracts across remaining domain API modules (implemented; frontend verification pending)

- Typed auth user/address/profile responses and portal-handoff/OTP user projections against UserResponse and AddressResponse. Replaced explicit any error catches with unknown narrowing while preserving abort-timeout messages and existing fallback behavior.
- Typed Daily Help booking request and availability/professional slot request/response contracts from the Java DTOs; removed the remaining any request/response signatures from dailyHelpApi and dailyHelpProviderApi.
- Typed buyer order-item adjustment/refund destination, checkout placement and order tracking contracts; replaced unsafe checkout order casts and JSON any access with Partial<Order> fields and unknown narrowing.
- Typed live delivery tracking and negotiation chat/message/offer projections; removed the remaining explicit any response signatures from those domain clients.
- Narrowed catalog health and delivery API error payloads from unknown without changing URLs, HTTP methods, payloads, status handling, fallbacks or business behavior.
- Source scan of all 18 files under src/services/domains now finds no explicit any return signatures, Record<string, any> request contracts, any[] response signatures or as any casts. No new test cases were added; frontend typecheck/build on the exact final PR head remains pending.

### C2-096 — Remove generic row reflection from seller purchase invoice workspace (implemented; frontend verification pending)

- Replaced the workspace's union-plus-`Record<string, unknown>` field accessor with direct access to the exact uppercase JDBC projection properties and the explicitly camel-case `documentType`/`reviewMessage` fields defined by the shared invoice DTOs.
- This removes runtime key fallback/reflection and makes invoice list, detail, item, commission-ledger and subscription-invoice rendering compile-time checked against their declared wire contracts.
- Preserved the backend's serialized field names, screen behavior, seller ownership, review workflow, and inventory-posting safeguards. No endpoint or payload behavior changed.

### C2-097 — Complete seller purchase-invoice request DTO and source-level contract reconciliation (implemented; frontend verification pending)

- Added reusable `SellerPurchaseInvoiceManualItemRequest` and `SellerPurchaseInvoiceReviewRequest` DTOs and reused them in the seller purchase invoice API client instead of inline anonymous request shapes.
- Added client-side validation matching the backend's manual-line name/quantity/cost bounds and review-line positive quantity/MRP/selling-price rules, including the selling-price-not-above-MRP rule. Server validation remains authoritative.
- Expanded `docs/API.md` with source-verified request/response fields, route-specific validation, seller ownership, OCR/manual-review behavior, draft replacement, transaction boundaries, idempotency/conflict guidance, and the distinction between complete-review and inventory posting.
- Corrected the operation matrix: all nine purchase-invoice browser E2E candidates are explicitly owner-waived and remain uncovered; the backend-only `complete-review` route has no current frontend caller (the earlier caller reference was inaccurate).
- No test cases were added. Exact-head frontend build/typecheck and workflow evidence remain pending; no test or skipped check is represented as passing.

### C2-098 — Reconcile completed-review and inventory-posting state transitions (implemented; verification pending)

- Source review found that `complete-review` moves a seller-owned invoice to CONFIRMED while explicitly telling the caller that inventory publication is still pending, but the inventory-posting service and invoice directory previously accepted only NEEDS_REVIEW. That made the documented complete-review-then-post path undiscoverable and unpostable.
- Updated the seller invoice directory to include a CONFIRMED invoice only while it still has a confirmed line without a linked product. Posted bills therefore disappear from the unposted directory.
- Updated inventory posting to accept a seller-owned NEEDS_REVIEW or review-completed CONFIRMED bill, while retaining confirmed/unlinked line selection, exactly-one-row product linking, transactional completion and replay protection (a replay has no eligible unlinked rows and conflicts).
- Updated API and operation-matrix descriptions to match the state machine. No schema, financial ledger, product pricing, seller ownership or test-case changes.
- This source-level correction has not been validated by a local build or workflow in this session; do not mark it as runtime-verified.

### C2-099 — Serialize seller invoice mutations and enforce current approval at stock posting (implemented; CI verification pending)

- Seller upload now locks and rechecks the SELLERS row before replacing/inserting the seller's unposted invoice, serializing concurrent first uploads as well as replacements.
- OCR retry now locks the seller-owned invoice row before checking state/lines and inserting extracted rows, preventing concurrent retries from duplicating draft lines.
- Manual line addition, line review, skip and complete-review lock the seller-owned invoice header and require NEEDS_REVIEW. Review updates retain the PENDING conditional transition and verify exactly one row changed.
- Inventory publication locks the invoice header before selecting confirmed/unlinked rows, rechecks the seller's current APPROVED status, and conditionally links only the expected invoice's still-confirmed/unlinked line. The shared header lock serializes posting against review/skip/completion and prevents duplicate product creation from concurrent post requests.
- No new test cases, schema/migration changes, external provider changes, or deployed-environment changes.

### C2-100 — Reject malformed seller location review payloads (implemented; CI verification pending)

- The service now rejects a missing request body and requires `verified` to be an explicit JSON Boolean instead of silently treating missing, null or string values as rejection.
- Optional `reason` must be text. A JSON null reason remains an absent reason; it can no longer become the literal string `"null"` and satisfy the rejection reason requirement.
- Existing coordinate-pair/range checks, root/admin route security, seller persistence and transactional audit behavior remain unchanged.
- Updated the API reference to state the exact validation behavior. No new test cases or schema changes.

### C2-101 — Resolve frontend typecheck findings from CI (implemented; latest CI pending)

- The first compile-first frontend workflow run exposed six independent type-contract mismatches (ten compiler diagnostics): Daily Help address narrowing, complaint status union, numeric delivery configuration flags, refund-destination discriminated union, nullable analytics fallback and checkout response narrowing.
- Updated the callers and API boundary types to match the existing runtime/backend contract. Checkout responses now require a confirmed order ID and a valid delivery-OTP field (or every order entry in a multi-seller checkout) before the idempotency key is cleared and the typed response is returned.
- Moved TypeScript checks and the shared production build ahead of Playwright installation/browser setup so unrelated browser fixture failures cannot prevent the compile/build checks from running.
- No browser tests were changed or expanded. The earlier local mocked browser suite reported five admin-order page-heading failures and seven passing cases; this is recorded as existing test feedback, not as a production build result.

### C2-102 — Reconcile buyer checkout and refund-destination wire contracts (implemented; verification pending)

- Added field-level request/response documentation for single-seller checkout, multi-seller checkout and buyer refund destination.
- Documented principal-derived buyer identity, server-derived seller grouping and pricing, accepted-offer validation, stock/route/feature guards, idempotency-key rules, atomic multi-seller checkout, and the encrypted/masked seller-executed refund workflow.
- Updated the operation matrix only for the buyer checkout and refund-destination operations covered by this source reconciliation. Other operation families remain open for field-level schema-description parity.
- No endpoint, payload or runtime behavior changed; no test cases added.

### C2-103 — Keep backend production compilation independent of focused test outcomes (implemented; latest CI pending)

- Added a backend production-source compile step before the focused regression suite, mirroring the frontend compile-first ordering. This ensures a test fixture failure cannot conceal a production Java compilation failure.
- The prior focused backend run compiled production sources and then reported failures in existing invoice/location service tests. No test files were edited or expanded per owner direction. The failures include mocks that do not stub the newly introduced row-lock queries and a location-validation assertion whose expected error precedence was restored by validating coordinate pairs before the explicit decision field.
- Do not represent the focused test suite as passing. The next run will separately report production compilation and the existing test outcome.

### C2-104 — Close controller persistence/service-boundary source scan (implemented; CI/source verification recorded)

- Rechecked the 41 controller classes represented by the operation matrix for controller-owned `JdbcTemplate`/`NamedParameterJdbcTemplate`, inline SQL and controller-level transaction annotations. No controller-owned JDBC SQL or inline SQL was found; AdminOrderController was the only controller with transaction wrappers and those were removed in C2-088.
- Reviewed the remaining direct `SellerRepository` dependencies in SellerBillingCompletionController, SellerBillingController, SellerBusinessController, SellerCreditPolicyController and SellerDocumentController. They are used only to resolve the seller profile from the authenticated user/session; billing, credit, invoice, product, document and policy operations delegate to their domain services. This keeps caller identity/ownership resolution at the HTTP boundary without leaving business persistence there.
- The remaining controller responsibilities are HTTP binding, authenticated-principal/session extraction, role/step-up checks, actor propagation, and response mapping. No schema, route or financial-ledger changes.

### C2-105 — Prevent partially reviewed invoice stock publication (implemented; verification pending)

- Source review found that the seller workspace enabled inventory posting as soon as one line was CONFIRMED, even if other lines remained PENDING. The backend posted only confirmed lines and changed the invoice to CONFIRMED, which then prevented the remaining lines from being reviewed.
- The backend now rejects inventory posting while any PENDING invoice line remains, independently of the UI. The workspace disables the post action until all lines are CONFIRMED or SKIPPED and at least one line is CONFIRMED, with clear guidance to resolve the remaining lines.
- Updated API documentation to state the same invariant. Existing seller ownership, header locks, approved-status recheck, transactional product creation, conditional line linking and replay protection remain in place.
- No tests were added or modified.

### C2-106 — Return persisted pickup OTPs in multi-seller store-pickup checkout (implemented; verification pending)

- Source review found that multi-seller STORE_PICKUP checkout created and persisted each order's pickup OTP, but assembled the response from the intermediate single-order result whose deliveryOtp was intentionally empty. Buyers therefore received an empty pickup OTP even though the order rows had the generated value.
- The multi-seller response now reads the pickup OTP from each persisted order. DELIVERY mode continues to return an empty buyer-facing field and retains the shared handover OTP on the grouped orders.
- Updated the buyer checkout API reference. No route, schema or test-case changes.

### C2-107 — Validate whole-number stock quantities before invoice confirmation (implemented; verification pending)

- Inventory publication stores stock as an integer and already rejected fractional quantities at posting time. The review/manual-entry paths previously accepted fractional quantities, allowing a bill to be confirmed before failing at the final stock step.
- Manual line creation and line review now reject fractional quantities as well as non-positive or over-1,000,000 values. The seller workspace applies the same whole-number validation before sending the request.
- Updated the API reference. No schema or test-case changes.

### C2-108 — Verify typed domain API boundaries contain no `any` (source scan complete)

- Scanned all 12 `src/services/domains/*Api.ts` modules changed in this PR: admin, auth, buyer, buyer orders, catalogue, Daily Help, Daily Help provider, delivery, negotiation chat, seller, seller purchase invoices and tracking. No `any` token remains in these modules.
- Scanned the shared `src/services/apiTypes.ts` DTO definitions: no `any` token remains.
- The compile-first frontend workflow reported `tsc --noEmit` and the shared production build successful on the preceding code-bearing revision. Latest code-bearing revision is awaiting its own CI run.

### C2-109 — Cross-reference all operation rows to route-family API source notes (documentation pass complete)

- Updated all 289 operation-matrix rows so each route points to the relevant route-family section in `docs/API.md` or a dedicated field-contract section (buyer checkout/refund and seller purchase invoices).
- Removed the previous generic “field-level schema semantics and description parity remain open” placeholder from all operation rows. The matrix now identifies where the route-family source notes live.
- This is a documentation cross-reference pass, not a claim that every generated OpenAPI property description has been reconciled. Generated OpenAPI field-description parity remains a distinct open verification task.

### C2-110 — Document negotiation chat request and lifecycle contracts (implemented; verification pending)

- Added field-level request and response documentation for chat open, message/offer, offer response, unread notifications and notification-read routes.
- Documented active-role authorization, buyer/seller participant scoping, approved seller resolution, offer price precision/range, 24-hour offer window, row-lock serialization and checkout revalidation of accepted offers.
- Clarified that the legacy `startingOfferPrice` request property is accepted but does not create an offer during chat open. No runtime behavior or test cases changed.

### C2-111 — Serialize seller application continuation and review state transitions (implemented; verification pending)

- Self-service create/resume now locks the authenticated user row so concurrent first submissions cannot create duplicate applications for one seller account.
- Applicant edits validate the continuation token before locking, then revalidate under the application row lock; only DRAFT, IN_PROGRESS and ACTION_REQUIRED are editable. The update is additionally conditional on those states and checks exactly one row changed.
- Seller submission validates the token before locking, rechecks state under the lock, and conditionally transitions only DRAFT/IN_PROGRESS to SUBMITTED.
- Admin status changes lock the application and conditionally update from the locked prior state. Assignment and document review/upload now serialize on the application/document rows; seller uploads recheck editable status under lock.
- Expanded API docs with applicant capability-token, document scan, status transition, admin review and concurrency contracts. No schema changes or test-case edits.

### C2-112 — Harden seller application submission and status payload validation (implemented; verification pending)

- Seller agreement submission now returns a controlled 400 for a missing/null body instead of a null dereference.
- Admin status values are trimmed and normalized; optional reasons are trimmed, ACTION_REQUIRED/REJECTED still require nonblank text, and all supplied reasons are bounded to 1,000 characters.
- Updated the API reference. No schema or test-case changes.

### C2-113 — Reject overlong/non-text refund destination fields instead of truncating (implemented; verification pending)

- The refund destination service previously used a shared truncating string helper for UPI, GPay, bank holder, account and IFSC values. Overlong account/IFSC inputs could be silently shortened and then validated as a different destination.
- Added strict text extraction and explicit length checks before normalization/encryption. Non-string values are rejected; UPI, phone, holder, account and IFSC inputs are validated at their actual submitted lengths and are never silently truncated.
- Existing encrypted-at-rest storage, masked projections, buyer ownership, seller reveal audit and external-transfer state machine remain unchanged.
- Updated API documentation. No test-case changes.



### C2-114 — Reconcile the validation reference to current C2 implementation (documentation complete)

- Advanced the validation-reference source baseline from the stale 6 December main snapshot to the C2 implementation source head `930db03ecc674e22cda38bfdf4df3544eeb8ba75` (24 December 2026); the note explicitly distinguishes the source branch from deployed environments.
- Updated invoice validation to document zero-PENDING-line posting, CONFIRMED/SKIPPED resolution, whole-number quantities, seller approval recheck and row-lock/conditional-update serialization.
- Added source-backed validation sections for seller application continuation tokens, editable/submittable status windows, document type/size/signature/malware rules, admin status transitions/reasons, seller-location coordinate/decision/reason validation, and non-truncating encrypted buyer refund destinations.
- Updated the documented frontend/backend parity findings and source-file inventory. No test files or test cases were changed.

### C2-115 — Record exact-head non-test verification (24 December 2026)

- Exact head before this documentation-only follow-up: `930db03ecc674e22cda38bfdf4df3544eeb8ba75`.
- Frontend TypeScript checks and shared production build passed.
- Backend production-source compilation passed. The focused backend regression step failed; this remains visible and was not changed or bypassed.
- Browser E2E and read-only staging API smoke checks passed.
- Security scans passed: Java and JavaScript/TypeScript CodeQL, dependency scan and OWASP ZAP staging baseline.
- Docker image gate passed: Oracle wallet/CI fixture exclusion, TypeScript/Java complexity report generation, and source size/duplication audit.
- The local mocked browser-contract suite also failed; test cases remain untouched per owner direction. These failures are not production compile failures and are not reported as passing.
- No unresolved inline PR review threads remain. The two historical CodeQL regex findings are resolved/outdated and the current security scan is successful.
- The remaining non-test limitation is generated OpenAPI property/description parity across all 289 operations. The operation matrix and API reference document the source-backed route contracts, but a complete generated property-level comparison is not claimed complete. Dynamic-map request bodies still need explicit schema modeling before generated OpenAPI can express every field accurately.


### C2-116 — Bind explicit OpenAPI request schemas to legacy map-bound operations (implemented; latest CI not yet available)

- Added 53 named schema models in `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/dto/openapi/ApiRequestSchemas.java` and bound them to 55 map-based request operations across admin, buyer, seller, delivery, authentication, privacy, seller onboarding/review, seller returns and financial configuration controllers.
- The schemas describe source-verified request keys, requiredness, examples and applicable limits/enums, including refund destinations, order adjustment/refund commands, seller application continuation/status, privacy requests, delivery OTP, admin delivery configuration and registration OTP settings.
- Corrected dynamic privacy configuration to an object with string-valued additional properties and seller application form to a schema with the four required identity fields plus application-specific additional properties.
- Added field descriptions/examples to existing Daily Help service/availability and seller product/discount request DTOs.
- No controller runtime binding, service behavior, database schema, route, tests or deployment configuration changed.
- This is request-schema coverage for the explicitly bound operations, not a claim of complete 289-operation OpenAPI parity. Generic Map/list response projections and response property/error descriptions remain open for source-backed reconciliation. The latest workflow status must be checked before claiming compile or generated-document verification.


### C2-117 — Describe typed authentication and address request fields (implemented; CI pending)

- Added field-level OpenAPI descriptions/examples to OTP send/verify, profile update, saved-address and seller shop-address request records, retaining the existing bean-validation constraints and runtime request types.
- No tests, routes, request deserialization, validation behavior, persistence or deployment settings changed.


### C2-118 — Bind source-backed Map response projections (implemented; latest CI pending)

- Added 14 named response projection schemas and bound them to 19 Map/list response operations across admin account/configuration/location review, admin order notes, privacy notice/requests and seller registration OTP settings.
- Derived property names from service map construction and SQL aliases. Kept the public OTP requirement projection separate from the admin settings projection, and modeled nullable seller coordinates to reflect the actual empty-string response when no coordinate is stored.
- No response payloads or runtime behavior changed; these are OpenAPI response annotations only. Remaining generic Map/list responses across the full 289-operation matrix still need source-backed response schema reconciliation.


### C2-119 — Bind buyer payment and return response schemas (implemented; latest CI pending)

- Added nine source-derived response models for buyer payment options/state, order issues, return eligibility/history, seller return cases and delivery return pickup jobs.
- Bound the models to 19 buyer-payment and return lifecycle operations. Field names and projection distinctions were derived from service maps and SQL aliases; buyer, seller and delivery response views remain separate.
- No runtime response maps, business logic, route or test cases changed. Full 289-operation response parity remains open for the remaining generic Map/list projections.


### C2-120 — Bind seller application and registration lead response schemas (implemented; latest CI pending)

- Added 11 source-derived response models and bound them to 19 seller application, document-review and registration-lead operations.
- Application read responses document details/status/reason/assignment/update time only; continuation-token hashes and expiry internals are excluded. Document listing is metadata-only and never exposes binary document data. Upload, document review, assignment and lead OTP/callback response keys were verified against service maps.
- Corrected lead-start response documentation to HTTP 201 and documented callback acknowledgement. No runtime payloads, test cases or deployment settings changed.
- Remaining response projection reconciliation is still open across the full 289-operation matrix.


### C2-121 — Bind admin refund and delivery commission response schemas (implemented; latest CI pending)

- Added two source-derived response models and bound them to three admin refund request/processing and delivery commission configuration operations.
- Documented refund amount, commission refund basis, request/processed status and external provider reference; documented the configured commission rate and unchanged historical order snapshots. No runtime response payloads or test cases changed.


### C2-122 — Bind seller unavailable-item adjustment and refund response schemas (implemented; latest CI pending)

- Added three source-derived response models and bound them to six seller adjustment/refund operations.
- Seller batch responses expose masked buyer destinations and the destination version only; the separately audited reveal response documents the decrypted UPI/GPay/bank fields returned after explicit seller action. Adjustment item projections include product/title, unavailable quantity and removed value.
- No runtime response payloads, refund behavior, test cases or deployment settings changed.


### C2-123 — Bind seller billing/prepaid response schemas (implemented; latest CI pending)

- Added 17 source-derived response models and bound them to 15 seller billing, payment-instruction, prepaid top-up, proof, review, adjustment, credit-note, invoice and platform-fee draft operations.
- Kept Map projection casing accurate: top-level billing summary keys are camelCase while nested SQL query rows retain uppercase column labels. Payment instruction account data remains masked; proof response is metadata/digest only. Invoice projections are explicitly commercial statements, not statutory tax invoices. Platform fee proposal remains inactive until separately reviewed.
- No runtime payloads, billing calculations, tests or deployment settings changed.


### C2-124 — Admin financial configuration response contracts

- Added three source-derived OpenAPI response schemas and bound them to six admin financial configuration operations: seller tax profile, tax rule, buyer platform fee, KU tax profile, delivery classification drafts and approval/rejection decisions.
- Preserved the distinction between professional approval and activation: draft and decision responses explicitly expose the inactive state; decision replay is separately documented.
- The generic financial configuration directory response remains unmodeled. No runtime payload, financial calculation, test case or deployment setting changed.


### C2-125 — Financial configuration directory and delivery commission response contracts

- Added seven source-derived JDBC row schemas for tax rules, buyer/seller fee rules, seller/KU tax profiles, delivery classifications and financial audit records. Uppercase property names deliberately match the existing JDBC map keys.
- Added the read-only financial directory response and delivery commission result, including row limits, null commission semantics, disabled rule activation and immutable existing order snapshot notice.
- Bound both remaining admin financial configuration operations to explicit response schemas. No runtime payload, financial calculation, tests or deployment settings changed.

### C2-133–135 — Financial, seller invoice and direct-payment contract follow-through

Added source-derived buyer/seller order financial snapshot projections, seller purchase invoice item/review and commercial-terms projections, and seller direct-payment destination, complaint and payment projections. Explicit success/error responses now cover both financial summary routes, six seller business operations and eight seller payment/complaint operations. Dynamic financial component and charge maps remain explicitly open projections. Reconciled invoice item response fields against actual service returns. No runtime behavior or test cases changed; generated OpenAPI and exact-head build/CI validation remain required.

### C2-136 — Consolidated response contract reconciliation

- Source-audited all 38 operations across seller invoice/commercial, seller payment/complaint, administrator payment-destination, buyer/seller financial-summary and negotiation controllers. 37 operations bind 24 distinct explicit success projection schemas; notification acknowledgement remains a bodyless 204.
- Updated the operation matrix with the exact source-declared HTTP status sets and success schema names for every audited operation. This is source evidence, not a claim that generated OpenAPI or browser coverage has passed.
- Corrected the seller invoice malware-scanner-unavailable 503 annotation to use the actual application ErrorResponse envelope. Authentication/authorization responses remain body-unspecified where filters own the response.
- The audit found no missing explicit success projection among these 38 operations. Dynamic properties inside projections and remaining non-audited controller families still require field-level reconciliation. No runtime behavior, database schema, or new test cases were changed.
