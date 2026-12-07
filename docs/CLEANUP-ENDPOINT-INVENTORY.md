# C1 backend endpoint and dependency inventory

**Branch:** `cleanup/c1-inventory-and-safe-removals`  
**Base SHA:** `b4f67e0f42dfd4aee6f85b08581a8c0acf0e7edc`  
**Status:** Initial inventory checkpoint. The API route catalogue and controller class list are enumerated; exact annotation-expanded method/path extraction and consumer/role reconciliation remain open gates. Do not use this document as permission to remove a route.

## 1. Inventory counts and interpretation

| Inventory | Count | Evidence / interpretation |
|---|---:|---|
| Route-table rows in `docs/API.md` | 210 | Counted across the complete 744-line file, including later source-refresh and V76 sections |
| GET route-table rows | 91 | Documentation rows, not necessarily one unique path per row |
| POST route-table rows | 94 | Documentation rows, not necessarily one unique path per row |
| PUT route-table rows | 17 | Documentation rows |
| PATCH route-table rows | 5 | Documentation rows |
| DELETE route-table rows | 3 | Documentation rows |
| Production `@RestController` classes | 41 | Repository code search returned 43 matches: 41 production controller files, plus GlobalExceptionHandler and a SecurityConfig test |
| Java DTO files | 48 | Current API.md source-refresh note; must be independently recounted from tree |
| Domain frontend API modules | 18 | API.md lists the current domain modules |
| Flyway migrations | 64 | Current target: 12 Java + 52 SQL, through V76; independently recount filenames before C3 |
| Controller mapping annotation declarations | 288 | Counted from all 41 production controller source files; one declaration may expose multiple paths |
| Expanded method/path operations | 290 | Includes class-level prefixes and array-valued paths; HealthController and SellerRegistrationOtpConfigController each contribute one additional path |

The API reference itself states that it is a source index, not a complete OpenAPI export or runtime verification. Therefore the 210 documentation rows are a coverage baseline only.

## 2. Production controller class inventory

The following 41 production files were returned by the repository search for `@RestController` on the current main baseline. This list includes product, admin, health and E2E-support controllers. It is a class inventory, not a route count.

| Controller | Initial classification | Required follow-up |
|---|---|---|
| `AuthController` | Product / identity | Expand all mappings; trace authApi, tests, security matchers and portal handoff |
| `BuyerController` | Buyer | Trace buyerApi, buyerOrdersApi, E2E and ownership policy |
| `BuyerPaymentController` | Buyer payments | Trace buyerPaymentsApi, idempotency and seller-direct payment state |
| `DailyHelpController` | Daily Help | Trace dailyHelpApi, provider API, scheduling and OTP |
| `DeliveryController` | Delivery | Trace deliveryApi, route lifecycle, locking and payout |
| `DeliveryTrackingController` | Delivery tracking | Trace trackingApi and buyer/seller tracking readers |
| `HealthController` | Operational health | Keep pending exact health probes and deployment/monitoring consumers |
| `E2eAuthController` | E2E-only support | Confirm profile/environment guards and workflow consumers; do not classify as product API |
| `E2eFixtureController` | E2E-only support | Confirm isolated synthetic-fixture use and cleanup |
| `E2eOtpController` | E2E-only support | Confirm OTP test capture/readiness and workflow consumers |
| `E2eRunCleanupController` | E2E-only support | Confirm run-scoped cleanup and isolation before any removal |
| `AdminController` | Admin | Trace adminApi, UI and role/permission guards |
| `AdminDiagnosticsController` | Operational diagnostics | Needs owner decision; inspect Flyway history, health and deployment consumers |
| `AdminFinancialConfigurationController` | Admin finance | Keep all draft/approval/audit boundaries; trace admin UI and financial configuration tests |
| `AdminMfaController` | Admin security | Keep MFA/step-up and audit; trace admin UI and security tests |
| `AdminOrderController` | Admin order/refund | Keep authorization, idempotency, immutable snapshot and refund workflow |
| `AdminSellerBillingDebitNoteController` | Admin billing | Keep append-only financial note semantics |
| `AdminSellerBillingProofController` | Admin billing | Keep private proof access and audit controls |
| `AdminSellerCommercialController` | Admin seller commerce | Keep commercial terms and effective-dated rule semantics |
| `AdminSellerFinancialReconciliationController` | Admin finance | Keep read-only reconciliation; C3 removes only legacy historical fallbacks |
| `AdminSellerFinancialReportsController` | Admin finance | Keep snapshot-backed reporting; C3 removes only missing-snapshot fallback |
| `AdminSellerOnboardingController` | Admin onboarding | Trace application review and permissions |
| `AdminSellerPaymentController` | Admin seller payments | Trace seller top-up verification, proof and ledger idempotency |
| `NegotiationChatController` | Buyer/seller negotiation | Trace both domain clients, permissions and chat lifecycle |
| `OrderFinancialReadController` | Buyer/seller financial reads | Keep immutable snapshot-only access and ownership |
| `PrivacyComplianceController` | Privacy/compliance | Keep request/notice audit and admin controls |
| `SearchAnalyticsController` | Search analytics | Determine whether runtime analytics is product, operational or optional; inspect caller and retention |
| `SellerApplicationController` | Seller onboarding | Trace self-service applicant-token flow and tests |
| `SellerApplicationReviewController` | Admin onboarding | Trace review and status transition flows |
| `SellerBillingCompletionController` | Seller billing | Keep payment proof, invoice and append-only completion semantics |
| `SellerBillingController` | Seller billing | Keep seller-scoped billing, statements and prepaid ledger |
| `SellerBusinessController` | Seller profile/business | Trace sellerApi and ownership checks |
| `SellerController` | Seller catalogue/orders | Disabled `POST /sellers/register` candidate; other routes are live seller capabilities |
| `SellerCreditPolicyController` | Seller credit | Keep V76 policy, notice and OFF/WARN_ONLY/ENFORCE gate |
| `SellerDocumentController` | Seller/admin documents | Keep private-document access, scan and verification permissions |
| `SellerOnboardingLeadController` | Seller lead capture | Trace current registration entry and admin lead workflows |
| `SellerPaymentController` | Seller payment/refund | Keep seller-direct payment/refund semantics and ledger ownership |
| `SellerRegistrationDraftController` | Seller onboarding draft | Trace registration draft save/resume/delete flow |
| `SellerRegistrationOtpConfigController` | Admin onboarding configuration | Keep OTP security and operational configuration |
| `SellerReturnController` | Seller returns | Keep distinct return and pickup lifecycle |
| `SellerServiceAreaController` | Seller service area | Trace buyer discovery, delivery radius and seller configuration |

**Generated route manifest:** `scripts/cleanup-inventory-audit.mjs` now expands the 288 method-level mapping declarations into 290 method/path operations, combining class-level `@RequestMapping` prefixes and array-valued paths. It emits the complete source-level method/path/controller-handler table in the CI job summary and fails on method-level `@RequestMapping` until explicit parser support is added. This is not yet the full contract matrix: each operation still needs a verified frontend caller, auth mode, role/permission/ownership boundary, backend test, browser E2E, script/workflow/scheduled-job reference, and API/OpenAPI documentation entry.


## 2A. Mapping annotation count by controller

Mapping declarations count method-level `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping` and `@DeleteMapping` annotations. Expanded operations multiply each method's declared paths by its class-level `@RequestMapping` prefixes. The 290 count is the source-level method/path inventory, not proof of runtime registration or authorization.

| Controller | Mapping declarations | Expanded method/path operations |
|---|---:|
| AuthController | 16 | 16 |
| BuyerController | 10 | 10 |
| BuyerPaymentController | 7 | 7 |
| DailyHelpController | 20 | 20 |
| DeliveryController | 10 | 10 |
| DeliveryTrackingController | 2 | 2 |
| HealthController | 2 | 3 |
| E2eAuthController | 1 | 1 |
| E2eFixtureController | 3 | 3 |
| E2eOtpController | 2 | 2 |
| E2eRunCleanupController | 1 | 1 |
| AdminController | 30 | 30 |
| AdminDiagnosticsController | 1 | 1 |
| AdminFinancialConfigurationController | 8 | 8 |
| AdminMfaController | 4 | 4 |
| AdminOrderController | 10 | 10 |
| AdminSellerBillingDebitNoteController | 1 | 1 |
| AdminSellerBillingProofController | 2 | 2 |
| AdminSellerCommercialController | 4 | 4 |
| AdminSellerFinancialReconciliationController | 9 | 9 |
| AdminSellerFinancialReportsController | 1 | 1 |
| AdminSellerOnboardingController | 8 | 8 |
| AdminSellerPaymentController | 10 | 10 |
| NegotiationChatController | 6 | 6 |
| OrderFinancialReadController | 2 | 2 |
| PrivacyComplianceController | 8 | 8 |
| SearchAnalyticsController | 1 | 1 |
| SellerApplicationController | 14 | 14 |
| SellerApplicationReviewController | 4 | 4 |
| SellerBillingCompletionController | 7 | 7 |
| SellerBillingController | 9 | 9 |
| SellerBusinessController | 12 | 12 |
| SellerController | 19 | 19 |
| SellerCreditPolicyController | 5 | 5 |
| SellerDocumentController | 6 | 6 |
| SellerOnboardingLeadController | 4 | 4 |
| SellerPaymentController | 8 | 8 |
| SellerRegistrationDraftController | 3 | 3 |
| SellerRegistrationOtpConfigController | 4 | 5 |
| SellerReturnController | 12 | 12 |
| SellerServiceAreaController | 2 | 2 |
| **Total** | **288** | **290** |

The route annotations were read from current-main source. The full route matrix still needs the final annotation/path expansion and consumer, role, test, OpenAPI, script and scheduled-job joins before any route is classified as unused.

## 3. API client modules

The current API reference lists these 18 domain modules:

- `authApi`
- `adminApi`
- `buyerApi`
- `buyerOrdersApi`
- `buyerPaymentsApi`
- `buyerReturnsApi`
- `catalogApi`
- `dailyHelpApi`
- `dailyHelpProviderApi`
- `deliveryApi`
- `deliveryReturnsApi`
- `negotiationChatApi`
- `sellerApi`
- `sellerOnboardingApi`
- `sellerPaymentsApi`
- `sellerPurchaseInvoiceApi`
- `sellerReturnsApi`
- `trackingApi`

Shared transport/configuration is in `src/services/http/apiConfig.ts` and `src/services/http/secureApiFetch.ts`. The latter is actively installed from both `src/main.tsx` and `src/app/mountPortal.tsx`; it is a security boundary, not a candidate dead module.

## 4. Known route candidates and decisions

| Route / family | Initial decision | Why |
|---|---|---|
| `POST /sellers/register` | Remove now, synchronized in C2 | Handler is explicitly disabled and returns HTTP 410; canonical OTP-verified seller onboarding is separate. Full reference sweep still required. |
| Health live/readiness probes | Keep pending evidence | Deployment instructions and smoke probes consume them. |
| Admin diagnostics / Flyway history | Needs owner decision | Operationally sensitive; may support release and incident diagnosis. |
| E2E auth/OTP/fixture/cleanup | Keep pending isolation proof | Workflow support is not a public product capability; remove only if no current workflow depends on it. |
| Seller credit policy routes | Keep | V76 and PR #502/#504 introduce current product/admin behavior. |
| Financial reconciliation/report routes | Keep | Current admin product capability; remove only historical record fallback logic with C3. |
| Seller return routes | Keep | Return pickup is separate from forward-delivery routing. |

## 5. Required route-to-consumer matrix

C1 must generate one row per expanded HTTP method + full path, including class-level mapping prefixes and any composed annotations.

| Required column | Source of truth |
|---|---|
| Controller + method | Spring controller annotations and method body |
| HTTP method + fully expanded path | Class-level + method-level mapping annotations |
| Request/response DTO and fields | Method signature, DTO source and serialization |
| Auth mode | SecurityConfig, session filter, controller checks |
| Role/permission/ownership | Controller and service checks, security tests |
| Frontend caller | All 18 domain modules and portal feature call sites |
| Backend tests | Controller, service, repository and security tests |
| Browser E2E | `e2e/**`, Playwright specs and fixtures |
| Scripts/workflows | `scripts/**`, `.github/workflows/**`, package scripts |
| OpenAPI/docs | Annotations/generated spec, `docs/API.md` and portal docs |
| Scheduled jobs | Spring scheduling, GitHub schedules and provider tasks |
| Disposition | Remove now / Remove with baseline (C3) / Keep / Needs owner decision |
| Evidence | Exact file paths and commit SHA |

## 6. Security and money guardrails

- Do not treat a public SecurityConfig matcher as proof that all methods in a controller are public.
- Do not remove session, OTP, CSRF, MFA, rate-limit, role or ownership checks.
- A mutable email/phone match must never override a conflicting immutable `USER_ID`.
- Do not change buyer-to-seller direct payment or refund execution semantics.
- Do not change immutable financial snapshots, append-only ledgers, idempotency or locking.
- Seller billing statements remain commercial statements with tax `NOT_ASSESSED`; do not infer GST treatment.
- Keep seller credit gates OFF / WARN_ONLY / ENFORCE and their audit requirements.
- Preserve separate Daily Help, delivery return pickup and forward-delivery lifecycles.

## 7. C1 completion work still open

1. Enumerate every source controller and parse every route annotation with its class prefix.
2. Reconcile each expanded route against all frontend clients, backend tests, E2E, scripts, OpenAPI and scheduled jobs.
3. Inspect `SecurityConfig`, controller authorization and service ownership checks for every route.
4. Reconcile documented and generated OpenAPI operations; record drift.
5. Confirm all diagnostics and health dependencies with source references; request owner decisions only where removal is proposed.
6. Validate the parser against all 41 production controllers, including path arrays, empty method paths and class-level prefixes; the CI guard is added, but the latest parser revision still requires exact-head execution.
7. Update `docs/API.md` and this inventory in the same PR as every route change.
