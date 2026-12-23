# C1 backend endpoint and dependency inventory

**Branch:** `cleanup/c1-inventory-and-safe-removals`  
**Base SHA:** `b4f67e0f42dfd4aee6f85b08581a8c0acf0e7edc`  
**Source code baseline:** `0102813c7df5a566caa3aeaf27bc03fc94b58f38` (C1 branch).  
**Status:** C1 source inventory, 289-operation route manifest, 41-controller consumer/security/test crosswalk and safe-removal register are implemented on this branch. Exact-head CI is the remaining merge gate. The crosswalk is controller-level evidence, not a claim of per-method test assertions or runtime registration.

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
| Java DTO files | 49 | Recounted from the current `main` / C1 Git tree under `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/dto` |
| JPA entity source files | 22 | Recounted from the current Git tree under the backend entity package |
| Domain frontend API modules | 18 | Recounted from `src/services/domains` |
| Frontend TypeScript/JavaScript source files | 209 | Recounted from `src` (`.ts`, `.tsx`, `.js`, `.jsx`) |
| Backend production Java source files | 217 | Recounted from `backend-java-spring/src/main/java` |
| Flyway migrations | 64 | Current target: 12 Java + 52 SQL, through V76; independently recount filenames before C3 |
| Controller mapping annotation declarations | 287 | Counted from all 41 production controller source files; one declaration may expose multiple paths |
| Expanded method/path operations | 289 | Includes class-level prefixes and array-valued paths; HealthController and SellerRegistrationOtpConfigController each contribute one additional path |

The API reference itself states that it is a source index, not a complete OpenAPI export or runtime verification. Therefore the 210 documentation rows are a coverage baseline only.

## 2. Production controller class inventory

The following 41 production files were returned by the repository search for `@RestController` on the current main baseline. This list includes product, admin, health and E2E-support controllers. It is a class inventory, not a route count.

| Controller | Initial classification | Required follow-up |
|---|---|---|
| `AuthController` | Product / identity | Expand all mappings; trace authApi, tests, security matchers and portal handoff |
| `BuyerController` | Buyer | Trace buyerApi, buyerOrdersApi, E2E and ownership policy |
| `BuyerPaymentController` | 7 | `buyerPaymentsApi` | BUYER session identity; payment/order reads, UTR submission, refund and issue creation are buyer-scoped in `SellerDirectPaymentService`; non-BUYER and malformed principals rejected | `BuyerPaymentControllerTest`; `SellerDirectPaymentServiceTest`; `OrderBuyerAccessPolicyTest` | `buyerPaymentPanelActions.test.ts`; `orderComplaintsWorkflow.test.mjs` | KEEP — buyer identity and payment ownership regression tests present |
| `DailyHelpController` | Daily Help | Trace dailyHelpApi, provider API, scheduling and OTP |
| `DeliveryController` | Delivery | Trace deliveryApi, route lifecycle, locking and payout |
| `DeliveryTrackingController` | Delivery tracking | Trace trackingApi and buyer/seller tracking readers |
| `HealthController` | Operational health | Keep public process liveness and database readiness probes; liveness is datasource-free and readiness returns 503 on invalid/unavailable DB connection |
| `E2eAuthController` | E2E-only support | Keep staging-only shared-token and allowlisted-identity session issuance; never classify as product API |
| `E2eFixtureController` | E2E-only support | Keep run-token-guarded synthetic fixture, expired-handoff cleanup and rate-limit probe operations |
| `E2eOtpController` | E2E-only support | Keep separate staging OTP token, allowlisted capture/readiness and one-time OTP consumption |
| `E2eRunCleanupController` | E2E-only support | Keep run-token-protected cleanup with unsafe tagged-row preflight and run-scoped deletes |
| `AdminController` | Admin | Trace adminApi, UI and role/permission guards |
| `AdminDiagnosticsController` | Operational diagnostics | Needs owner decision; inspect Flyway history, health and deployment consumers |
| `AdminFinancialConfigurationController` | Admin finance | Keep all draft/approval/audit boundaries; trace admin UI and financial configuration tests |
| `AdminMfaController` | Admin security | Keep MFA/step-up and audit; trace admin UI and security tests |
| `AdminOrderController` | Admin order/refund | Keep authorization, idempotency, immutable snapshot and refund workflow |
| `AdminSellerBillingDebitNoteController` | 1 | `adminApi` (admin-only) | `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up; authenticated admin actor is passed to debit-note issuance | `AdminSellerBillingDebitNoteControllerTest`; `SellerBillingDebitNoteServiceTest` | `sellerBilling.test.mjs`; `sellerBillingCompletion.test.mjs` | KEEP — controller role/delegation and service validation covered |
| `AdminSellerBillingProofController` | 2 | `adminApi` (admin-only) | `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up; proof metadata/download remain top-up scoped | `AdminSellerBillingProofControllerTest`; `SellerBillingProofServiceTest` | `sellerBillingCompletion.test.mjs` | KEEP — metadata-only and top-up-scoped no-store download covered |
| `AdminSellerCommercialController` | Admin seller commerce | Keep commercial terms and effective-dated rule semantics |
| `AdminSellerFinancialReconciliationController` | 9 | `adminApi` | `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up; seller/order/invoice reads remain seller-scoped | `AdminSellerFinancialReconciliationControllerTest`; `SellerFinancialReconciliationReadServiceTest`; `SellerFinancialReportServiceTest` | No dedicated route-level E2E located; keep finance read paths | KEEP — controller delegation, range/pagination validation and ownership covered |
| `AdminSellerFinancialReportsController` | 1 | `adminApi` | `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up; report date range is bounded | `AdminSellerFinancialReportsControllerTest`; `SellerFinancialReportServiceTest` | No dedicated route-level E2E located; keep finance reports | KEEP — controller authorization and report-range validation covered |
| `AdminSellerOnboardingController` | Admin onboarding | Trace application review and permissions |
| `AdminSellerPaymentController` | 10 | `adminApi` | `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up; admin actor identity and payment/complaint scope remain service enforced | `AdminSellerPaymentControllerTest`; `SellerDirectPaymentServiceTest`; `SellerBillingInvoiceServiceTest` | `sellerBilling.test.mjs`; `sellerBillingCompletion.test.mjs` | KEEP — controller role, actor and service decision rules covered |
| `NegotiationChatController` | Buyer/seller negotiation | Trace both domain clients, permissions and chat lifecycle |
| `OrderFinancialReadController` | Buyer/seller financial reads | Keep immutable snapshot-only access, stable session role and order ownership; no current-rule recalculation |
| `PrivacyComplianceController` | Privacy/compliance | Keep public notice metadata, user-owned data-rights requests, admin queue/config and audit attribution |
| `SearchAnalyticsController` | Search analytics | Determine whether runtime analytics is product, operational or optional; inspect caller and retention |
| `SellerApplicationController` | 14 | `sellerOnboardingApi` | Seller self-service requires active SELLER session; application-token continuation is token-scoped; admin routes require ROLE_ADMIN plus authenticated `UserEntity` principal | `SellerApplicationControllerTest`; `SellerApplicationReviewControllerTest`; `SellerApplicationDirectoryServiceTest`; `SellerApplicationReadServiceTest`; `SellerApplicationSubmissionServiceTest`; `SellerApplicationStatusServiceTest`; `SellerApplicationCommandServiceTest`; `SellerApplicationReviewServiceTest` | `sellerRegistrationValidation.test.ts`; application-token and seller onboarding workflow tests | KEEP — seller token/role checks, admin identity and review upload paths covered |
| `SellerApplicationReviewController` | Admin onboarding | Trace review and status transition flows |
| `SellerBillingCompletionController` | 7 | `sellerApi` | Seller bearer session resolves seller profile from authenticated userId; admin routes require ROLE_ADMIN plus authenticated `UserEntity` principal; actor userId is never taken from request body | `SellerBillingCompletionControllerTest`; `SellerBillingInstructionsServiceTest`; `SellerPrepaidTopupReviewServiceTest`; `SellerPrepaidAdjustmentServiceTest`; `SellerPrepaidTopupProofServiceTest`; `SellerBillingCreditNoteTest` | `sellerBillingCompletion.test.mjs` | KEEP — seller owner scope, admin role and stable audit actor covered |
| `SellerBillingController` | Seller billing | Keep seller-scoped billing, statements and prepaid ledger |
| `SellerBusinessController` | Seller profile/business | Trace sellerApi and ownership checks |
| `SellerController` | Seller catalogue/orders | Legacy direct registration route removed in C1; remaining routes are live seller capabilities |
| `SellerCreditPolicyController` | Seller credit | Keep V76 policy, notice and OFF/WARN_ONLY/ENFORCE gate |
| `SellerDocumentController` | Seller/admin documents | Keep private-document access, scan and verification permissions |
| `SellerOnboardingLeadController` | Seller lead capture | Trace current registration entry and admin lead workflows |
| `SellerPaymentController` | Seller payment/refund | Keep seller-direct payment/refund semantics and ledger ownership |
| `SellerRegistrationDraftController` | Seller onboarding draft | Keep authenticated user-owned draft save/resume/delete; recursively strip credentials and file payloads; 4-step wizard and 100KB JSON cap |
| `SellerRegistrationOtpConfigController` | Global registration OTP policy | Public two-flag policy aliases; admin settings/history/update require ROLE_ADMIN + AdminMfaFilter step-up; changed values are audited transactionally |
| `SellerReturnController` | Seller returns | Keep distinct return and pickup lifecycle |
| `SellerServiceAreaController` | Seller registration service area | Public read feeds registration wizard/admin config; PUT has explicit ROLE_ADMIN controller guard, validates coordinates/radius and writes versioned history (path is outside AdminMfaFilter `/admin/**`) |

**Generated route manifest:** `scripts/cleanup-inventory-audit.mjs` now expands the 287 method-level mapping declarations into 289 method/path operations, combining class-level `@RequestMapping` prefixes and array-valued paths. It emits the complete source-level method/path/controller-handler table in the CI job summary and fails on method-level `@RequestMapping` until explicit parser support is added. This is not yet the full contract matrix: each operation still needs a verified frontend caller, auth mode, role/permission/ownership boundary, backend test, browser E2E, script/workflow/scheduled-job reference, and API/OpenAPI documentation entry.


## 2A. Mapping annotation count by controller

Mapping declarations count method-level `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping` and `@DeleteMapping` annotations. Expanded operations multiply each method's declared paths by its class-level `@RequestMapping` prefixes. The 289 count is the source-level method/path inventory, not proof of runtime registration or authorization.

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
| SellerController | 18 | 18 |
| SellerCreditPolicyController | 5 | 5 |
| SellerDocumentController | 6 | 6 |
| SellerOnboardingLeadController | 4 | 4 |
| SellerPaymentController | 8 | 8 |
| SellerRegistrationDraftController | 3 | 3 |
| SellerRegistrationOtpConfigController | 4 | 5 |
| SellerReturnController | 12 | 12 |
| SellerServiceAreaController | 2 | 2 |
| **Total** | **287** | **289** |

The route annotations were read from current-main source. The full route matrix still needs the final annotation/path expansion and consumer, role, test, OpenAPI, script and scheduled-job joins before any route is classified as unused.

## 2B. Generated controller method/path manifest

**Source baseline SHA:** `0102813c7df5a566caa3aeaf27bc03fc94b58f38`. The final manifest/crosswalk guard must pass on the exact PR head before merge.

The following 289 operations were emitted by `scripts/cleanup-inventory-audit.mjs` from the 41 production controller source files. This is a source annotation manifest, not proof of Spring runtime registration, authorization or a client contract. Each operation links to its controller-level consumer/security/test crosswalk in section 3A. That index is not a claim that a named test asserts every method or that every method shares the same permission; inspect the handler and service for method-specific DTO, role, ownership and transaction details.

| HTTP method | Expanded path | Controller handler | Caller / role / test crosswalk |
|---|---|---|---|
| GET | `/admin/buyers` | `AdminController.getBuyers` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/sellers` | `AdminController.getAllSellers` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| PATCH | `/admin/sellers/{sellerId}` | `AdminController.updateSellerProfile` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/delivery` | `AdminController.getAllDeliveryAgents` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/analytics/demand-trends` | `AdminController.getDemandAnalytics` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/analytics/search-trends` | `AdminController.getSearchTrends` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/sellers/pending` | `AdminController.getPendingSellers` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/sellers/{sellerId}/approve` | `AdminController.approveSeller` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/sellers/{sellerId}/reject` | `AdminController.rejectSeller` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/delivery/pending` | `AdminController.getPendingDeliveryAgents` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/delivery/{agentId}/approve` | `AdminController.approveDeliveryAgent` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/delivery/{agentId}/reject` | `AdminController.rejectDeliveryAgent` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/daily-help/helpers` | `AdminController.getDailyHelpHelpers` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/daily-help/helpers/{professionalId}/verification` | `AdminController.updateDailyHelpProfessionalVerification` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/daily-help/helpers/{professionalId}/availability` | `AdminController.updateDailyHelpProfessionalAvailability` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/daily-help/configuration` | `AdminController.getDailyHelpConfiguration` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/daily-help/configuration` | `AdminController.updateDailyHelpConfiguration` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/returns/policies` | `AdminController.getReturnPolicies` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/returns/policies` | `AdminController.updateReturnPolicy` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/daily-help/services` | `AdminController.getDailyHelpServices` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/daily-help/services` | `AdminController.createDailyHelpService` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/daily-help/services/{serviceId}` | `AdminController.updateDailyHelpService` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/accounts` | `AdminController.getAccountDirectory` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| PATCH | `/admin/buyers/{userId}` | `AdminController.updateBuyerDetails` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/accounts/{userId}/status` | `AdminController.updateAccountStatus` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/accounts/{userId}/revoke-sessions` | `AdminController.revokeAccountSessions` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/accounts/{userId}/audit` | `AdminController.getAccountAudit` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/delivery/configuration` | `AdminController.getDeliveryConfiguration` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/delivery/configuration` | `AdminController.updateDeliveryConfiguration` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/sellers/{sellerId}/location` | `AdminController.verifySellerLocation` | See `AdminController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/diagnostics` | `AdminDiagnosticsController.getDiagnostics` | See `AdminDiagnosticsController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/financial-configuration` | `AdminFinancialConfigurationController.list` | See `AdminFinancialConfigurationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/financial-configuration/delivery-commission` | `AdminFinancialConfigurationController.configureDeliveryCommission` | See `AdminFinancialConfigurationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/financial-configuration/seller-tax-profiles` | `AdminFinancialConfigurationController.createSellerTaxProfile` | See `AdminFinancialConfigurationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/financial-configuration/tax-rules` | `AdminFinancialConfigurationController.createTaxRule` | See `AdminFinancialConfigurationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/financial-configuration/buyer-platform-fee-rules` | `AdminFinancialConfigurationController.createBuyerFeeRule` | See `AdminFinancialConfigurationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/financial-configuration/ku-tax-profiles` | `AdminFinancialConfigurationController.createKuTaxProfile` | See `AdminFinancialConfigurationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/financial-configuration/delivery-classifications` | `AdminFinancialConfigurationController.createDeliveryClassification` | See `AdminFinancialConfigurationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/financial-configuration/{configurationType}/{configurationId}/decision` | `AdminFinancialConfigurationController.decide` | See `AdminFinancialConfigurationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/mfa/status` | `AdminMfaController.status` | See `AdminMfaController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/mfa/enroll` | `AdminMfaController.beginEnrollment` | See `AdminMfaController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/mfa/confirm` | `AdminMfaController.confirmEnrollment` | See `AdminMfaController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/mfa/verify` | `AdminMfaController.verifyStepUp` | See `AdminMfaController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/orders` | `AdminOrderController.list` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| PATCH | `/admin/orders/{orderId}` | `AdminOrderController.updateDetails` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/orders/{orderId}/cancel` | `AdminOrderController.cancel` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/orders/{orderId}/items` | `AdminOrderController.updateItems` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/orders/{orderId}/history` | `AdminOrderController.history` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/orders/{orderId}/notes` | `AdminOrderController.notes` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/orders/{orderId}/notes` | `AdminOrderController.addNote` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/orders/{orderId}/refunds` | `AdminOrderController.refunds` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/orders/{orderId}/refunds` | `AdminOrderController.requestRefund` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/orders/{orderId}/refunds/{refundId}/processed` | `AdminOrderController.markRefundProcessed` | See `AdminOrderController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-billing/invoices/{invoiceId}/debit-notes` | `AdminSellerBillingDebitNoteController.issue` | See `AdminSellerBillingDebitNoteController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-billing/topups/{topupId}/proofs` | `AdminSellerBillingProofController.listProofs` | See `AdminSellerBillingProofController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-billing/topups/{topupId}/proofs/{proofId}` | `AdminSellerBillingProofController.downloadProof` | See `AdminSellerBillingProofController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/sellers/{sellerId}/commercial-terms` | `AdminSellerCommercialController.updateTerms` | See `AdminSellerCommercialController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/sellers/subscription-invoices/generate` | `AdminSellerCommercialController.generateSubscriptionInvoices` | See `AdminSellerCommercialController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/sellers/subscription-invoices` | `AdminSellerCommercialController.subscriptionInvoices` | See `AdminSellerCommercialController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/sellers/{sellerId}/subscription-invoices/{invoiceId}/record-payment` | `AdminSellerCommercialController.recordSubscriptionPayment` | See `AdminSellerCommercialController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-financial-reconciliation/sellers` | `AdminSellerFinancialReconciliationController.sellers` | See `AdminSellerFinancialReconciliationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders` | `AdminSellerFinancialReconciliationController.orders` | See `AdminSellerFinancialReconciliationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/summary` | `AdminSellerFinancialReconciliationController.summary` | See `AdminSellerFinancialReconciliationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/issues` | `AdminSellerFinancialReconciliationController.issues` | See `AdminSellerFinancialReconciliationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders/{orderId}` | `AdminSellerFinancialReconciliationController.orderDetail` | See `AdminSellerFinancialReconciliationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-billing/sellers/{sellerId}/invoices/preview` | `AdminSellerFinancialReconciliationController.preview` | See `AdminSellerFinancialReconciliationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-billing/sellers/{sellerId}/invoices` | `AdminSellerFinancialReconciliationController.generate` | See `AdminSellerFinancialReconciliationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-billing/invoices/{invoiceId}/pdf` | `AdminSellerFinancialReconciliationController.invoicePdf` | See `AdminSellerFinancialReconciliationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-billing/invoices/{invoiceId}/email-status` | `AdminSellerFinancialReconciliationController.emailStatus` | See `AdminSellerFinancialReconciliationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-financial-reports/summary` | `AdminSellerFinancialReportsController.summary` | See `AdminSellerFinancialReportsController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-leads` | `AdminSellerOnboardingController.list` | See `AdminSellerOnboardingController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-leads/assignees` | `AdminSellerOnboardingController.assignees` | See `AdminSellerOnboardingController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-leads/summary` | `AdminSellerOnboardingController.summary` | See `AdminSellerOnboardingController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-leads/{leadId}/activity` | `AdminSellerOnboardingController.activity` | See `AdminSellerOnboardingController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-leads/{leadId}/resend-contact-otps` | `AdminSellerOnboardingController.resendContactOtps` | See `AdminSellerOnboardingController` crosswalk; KEEP — no route removal proposed |
| PATCH | `/admin/seller-leads/{leadId}` | `AdminSellerOnboardingController.update` | See `AdminSellerOnboardingController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-leads/{leadId}/notes` | `AdminSellerOnboardingController.notes` | See `AdminSellerOnboardingController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-leads/{leadId}/notes` | `AdminSellerOnboardingController.addNote` | See `AdminSellerOnboardingController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/payment-destinations` | `AdminSellerPaymentController.list` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/payment-destinations/order-issues` | `AdminSellerPaymentController.orderIssues` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| PATCH | `/admin/payment-destinations/order-issues/{issueId}` | `AdminSellerPaymentController.updateIssue` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/payment-destinations/complaint-suspension-policy` | `AdminSellerPaymentController.complaintSuspensionPolicy` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/payment-destinations/complaint-suspension-policy/history` | `AdminSellerPaymentController.complaintSuspensionPolicyHistory` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/payment-destinations/complaint-suspension-policy` | `AdminSellerPaymentController.updateComplaintSuspensionPolicy` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/payment-destinations/cod-settings` | `AdminSellerPaymentController.codSettings` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/payment-destinations/{sellerId}/cod` | `AdminSellerPaymentController.updateCod` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/payment-destinations/{sellerId}/activation` | `AdminSellerPaymentController.setActivation` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/payment-destinations/{sellerId}/review` | `AdminSellerPaymentController.review` | See `AdminSellerPaymentController` crosswalk; KEEP — no route removal proposed |
| POST | `/auth/send-otp` | `AuthController.sendOtp` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| POST | `/auth/registration-check` | `AuthController.registrationCheck` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| GET | `/auth/csrf` | `AuthController.csrfBootstrap` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| POST | `/auth/verify-otp` | `AuthController.verifyOtp` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| POST | `/auth/refresh` | `AuthController.refreshSession` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| POST | `/auth/portal-handoff` | `AuthController.createPortalHandoff` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| POST | `/auth/portal-handoff/redeem` | `AuthController.redeemPortalHandoff` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| GET | `/auth/me/roles` | `AuthController.registeredRoles` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| GET | `/auth/onboarding-status` | `AuthController.onboardingStatus` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| GET | `/auth/me` | `AuthController.currentUser` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| PUT | `/auth/me` | `AuthController.updateCurrentUser` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| GET | `/auth/me/addresses` | `AuthController.getAddresses` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| POST | `/auth/me/addresses` | `AuthController.createAddress` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| PUT | `/auth/me/addresses/{addressId}` | `AuthController.updateAddress` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| PUT | `/auth/me/addresses/{addressId}/default` | `AuthController.setDefaultAddress` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| POST | `/auth/logout` | `AuthController.logout` | See `AuthController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/delivery-estimate` | `BuyerController.getBuyerDeliveryEstimate` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/products/search` | `BuyerController.searchProducts` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| POST | `/buyers/orders` | `BuyerController.placeOrder` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| POST | `/buyers/orders/checkout` | `BuyerController.placeMultiSellerOrder` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| POST | `/buyers/orders/{orderId}/cancel` | `BuyerController.cancelOrder` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| POST | `/buyers/orders/{orderId}/confirm-pickup` | `BuyerController.confirmStorePickup` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/me/orders` | `BuyerController.myOrders` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/orders/{orderId}/item-adjustments` | `BuyerController.itemAdjustments` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| POST | `/buyers/order-adjustments/{batchId}/refund-destination` | `BuyerController.submitRefundDestination` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/orders/{orderId}/track` | `BuyerController.trackOrder` | See `BuyerController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/orders/sellers/{sellerId}/payment-options` | `BuyerPaymentController.paymentOptions` | See `BuyerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/orders/checkout-groups/{checkoutGroupId}/payments` | `BuyerPaymentController.groupPayments` | See `BuyerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/orders/{orderId}/payment` | `BuyerPaymentController.payment` | See `BuyerPaymentController` crosswalk; KEEP — no route removal proposed |
| POST | `/buyers/orders/{orderId}/payment/utr` | `BuyerPaymentController.submitUtr` | See `BuyerPaymentController` crosswalk; KEEP — no route removal proposed |
| POST | `/buyers/orders/{orderId}/payment/refund` | `BuyerPaymentController.requestRefund` | See `BuyerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/orders/issues` | `BuyerPaymentController.issues` | See `BuyerPaymentController` crosswalk; KEEP — no route removal proposed |
| POST | `/buyers/orders/{orderId}/issues` | `BuyerPaymentController.issue` | See `BuyerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/services` | `DailyHelpController.services` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| POST | `/daily-help/bookings` | `DailyHelpController.createBooking` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/availability` | `DailyHelpController.availability` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| POST | `/daily-help/professionals/register` | `DailyHelpController.registerProfessional` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/professionals/by-phone/{phone}` | `DailyHelpController.professionalByPhone` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| POST | `/daily-help/professionals/{professionalId}/availability` | `DailyHelpController.availability` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/professionals/{professionalId}/slots` | `DailyHelpController.professionalSlots` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| POST | `/daily-help/professionals/{professionalId}/slots` | `DailyHelpController.createProfessionalSlot` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| DELETE | `/daily-help/professionals/{professionalId}/slots/{slotId}` | `DailyHelpController.cancelProfessionalSlot` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/professionals/{professionalId}/jobs/available` | `DailyHelpController.availableJobs` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| POST | `/daily-help/professionals/{professionalId}/jobs/{bookingId}/accept` | `DailyHelpController.acceptJob` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/professionals/{professionalId}/jobs` | `DailyHelpController.professionalJobs` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/professionals/{professionalId}/earnings` | `DailyHelpController.earnings` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/bookings` | `DailyHelpController.getBuyerBookings` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/bookings/latest` | `DailyHelpController.getLatestBooking` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| POST | `/daily-help/bookings/{bookingId}/cancel` | `DailyHelpController.cancelBuyerBooking` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/daily-help/bookings/{bookingId}` | `DailyHelpController.getBooking` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| POST | `/daily-help/bookings/{bookingId}/status` | `DailyHelpController.updateStatus` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| POST | `/daily-help/bookings/{bookingId}/start` | `DailyHelpController.startBooking` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| POST | `/daily-help/bookings/{bookingId}/complete` | `DailyHelpController.completeBooking` | See `DailyHelpController` crosswalk; KEEP — no route removal proposed |
| GET | `/delivery/me` | `DeliveryController.currentAgent` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| PUT | `/delivery/me/availability` | `DeliveryController.updateAvailability` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| GET | `/delivery/jobs/available` | `DeliveryController.getAvailableJobs` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| GET | `/delivery/route` | `DeliveryController.getCurrentRoute` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| GET | `/delivery/jobs/mine` | `DeliveryController.getMyAssignedJobs` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| POST | `/delivery/jobs/{orderId}/claim` | `DeliveryController.claimJob` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| POST | `/delivery/jobs/checkout/{checkoutGroupId}/claim` | `DeliveryController.claimCheckoutGroup` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| POST | `/delivery/jobs/{orderId}/confirm-pickup` | `DeliveryController.confirmSellerPickup` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| POST | `/delivery/jobs/{orderId}/resend-otp` | `DeliveryController.resendDeliveryOtp` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| POST | `/delivery/jobs/{orderId}/verify-otp` | `DeliveryController.verifyDeliveryOtp` | See `DeliveryController` crosswalk; KEEP — no route removal proposed |
| POST | `/tracking/delivery/{agentId}/location` | `DeliveryTrackingController.updateDeliveryLocation` | See `DeliveryTrackingController` crosswalk; KEEP — no route removal proposed |
| GET | `/tracking/orders/{orderId}` | `DeliveryTrackingController.getOrderTracking` | See `DeliveryTrackingController` crosswalk; KEEP — no route removal proposed |
| POST | `/e2e/auth/token` | `E2eAuthController.issueToken` | See `E2eAuthController` crosswalk; KEEP — no route removal proposed |
| POST | `/e2e/fixtures/prepare/{runId}` | `E2eFixtureController.prepare` | See `E2eFixtureController` crosswalk; KEEP — no route removal proposed |
| POST | `/e2e/fixtures/portal-handoff-expiry-cleanup/{runId}` | `E2eFixtureController.cleanupExpiredPortalHandoffs` | See `E2eFixtureController` crosswalk; KEEP — no route removal proposed |
| POST | `/e2e/fixtures/rate-limit-probe/{runId}` | `E2eFixtureController.verifyRateLimit` | See `E2eFixtureController` crosswalk; KEEP — no route removal proposed |
| GET | `/e2e/otp/ready` | `E2eOtpController.ready` | See `E2eOtpController` crosswalk; KEEP — no route removal proposed |
| GET | `/e2e/otp/latest` | `E2eOtpController.latest` | See `E2eOtpController` crosswalk; KEEP — no route removal proposed |
| POST | `/e2e/cleanup/{runId}` | `E2eRunCleanupController.cleanup` | See `E2eRunCleanupController` crosswalk; KEEP — no route removal proposed |
| GET | `/health/live` | `HealthController.checkLiveness` | See `HealthController` crosswalk; KEEP — no route removal proposed |
| GET | `/health` | `HealthController.checkHealth` | See `HealthController` crosswalk; KEEP — no route removal proposed |
| GET | `/health/ready` | `HealthController.checkHealth` | See `HealthController` crosswalk; KEEP — no route removal proposed |
| GET | `/negotiations` | `NegotiationChatController.list` | See `NegotiationChatController` crosswalk; KEEP — no route removal proposed |
| POST | `/negotiations` | `NegotiationChatController.open` | See `NegotiationChatController` crosswalk; KEEP — no route removal proposed |
| GET | `/negotiations/notifications` | `NegotiationChatController.notifications` | See `NegotiationChatController` crosswalk; KEEP — no route removal proposed |
| POST | `/negotiations/notifications/{notificationId}/read` | `NegotiationChatController.markNotificationRead` | See `NegotiationChatController` crosswalk; KEEP — no route removal proposed |
| POST | `/negotiations/{chatId}/messages` | `NegotiationChatController.send` | See `NegotiationChatController` crosswalk; KEEP — no route removal proposed |
| POST | `/negotiations/{chatId}/offers/{offerId}/respond` | `NegotiationChatController.respond` | See `NegotiationChatController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/orders/{orderId}/financial-summary` | `OrderFinancialReadController.buyerFinancialSummary` | See `OrderFinancialReadController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/orders/{orderId}/financial-summary` | `OrderFinancialReadController.sellerFinancialSummary` | See `OrderFinancialReadController` crosswalk; KEEP — no route removal proposed |
| GET | `/privacy/notice-metadata` | `PrivacyComplianceController.noticeMetadata` | See `PrivacyComplianceController` crosswalk; KEEP — no route removal proposed |
| POST | `/me/privacy/notice-acknowledgement` | `PrivacyComplianceController.acknowledge` | See `PrivacyComplianceController` crosswalk; KEEP — no route removal proposed |
| POST | `/me/privacy/requests` | `PrivacyComplianceController.createRequest` | See `PrivacyComplianceController` crosswalk; KEEP — no route removal proposed |
| GET | `/me/privacy/requests` | `PrivacyComplianceController.mine` | See `PrivacyComplianceController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/privacy/requests` | `PrivacyComplianceController.queue` | See `PrivacyComplianceController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/privacy/requests/{id}` | `PrivacyComplianceController.update` | See `PrivacyComplianceController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/compliance/requirements` | `PrivacyComplianceController.config` | See `PrivacyComplianceController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/compliance/requirements` | `PrivacyComplianceController.configure` | See `PrivacyComplianceController` crosswalk; KEEP — no route removal proposed |
| POST | `/analytics/search` | `SearchAnalyticsController.recordSearch` | See `SearchAnalyticsController` crosswalk; KEEP — no route removal proposed |
| POST | `/seller-applications/self` | `SellerApplicationController.createOrResumeSelf` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-applications` | `SellerApplicationController.list` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-applications` | `SellerApplicationController.create` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-applications/{id}` | `SellerApplicationController.get` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/seller-applications/{id}` | `SellerApplicationController.update` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| PUT | `/seller-applications/{id}` | `SellerApplicationController.sellerUpdate` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| GET | `/seller-applications/{id}` | `SellerApplicationController.sellerStatus` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-applications/{id}/documents` | `SellerApplicationController.adminUpload` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| POST | `/seller-applications/{id}/documents` | `SellerApplicationController.sellerUpload` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-applications/{id}/documents` | `SellerApplicationController.documents` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| GET | `/seller-applications/{id}/documents` | `SellerApplicationController.sellerDocuments` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-applications/{id}/submit` | `SellerApplicationController.submit` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| POST | `/seller-applications/{id}/submit` | `SellerApplicationController.sellerSubmit` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| PATCH | `/admin/seller-applications/{id}/status` | `SellerApplicationController.status` | See `SellerApplicationController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-applications/{id}/audit` | `SellerApplicationReviewController.audit` | See `SellerApplicationReviewController` crosswalk; KEEP — no route removal proposed |
| PATCH | `/admin/seller-applications/{id}/assignment` | `SellerApplicationReviewController.assign` | See `SellerApplicationReviewController` crosswalk; KEEP — no route removal proposed |
| PATCH | `/admin/seller-applications/{id}/documents/{documentId}/review` | `SellerApplicationReviewController.reviewDocument` | See `SellerApplicationReviewController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-applications/{id}/documents/{documentId}/download` | `SellerApplicationReviewController.download` | See `SellerApplicationReviewController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/billing/payment-instructions` | `SellerBillingCompletionController.sellerInstructions` | See `SellerBillingCompletionController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/seller-billing/payment-instructions` | `SellerBillingCompletionController.saveInstructions` | See `SellerBillingCompletionController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/prepaid-topups/{topupId}/proof` | `SellerBillingCompletionController.uploadProof` | See `SellerBillingCompletionController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-billing/topups/{topupId}/request-info` | `SellerBillingCompletionController.requestInfo` | See `SellerBillingCompletionController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/prepaid-topups/{topupId}/resubmit` | `SellerBillingCompletionController.resubmit` | See `SellerBillingCompletionController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-billing/sellers/{sellerId}/adjustments` | `SellerBillingCompletionController.adjustment` | See `SellerBillingCompletionController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-billing/invoices/{invoiceId}/credit-notes` | `SellerBillingCompletionController.creditNote` | See `SellerBillingCompletionController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/billing` | `SellerBillingController.sellerBilling` | See `SellerBillingController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/prepaid-topups` | `SellerBillingController.submitTopup` | See `SellerBillingController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-billing/topups` | `SellerBillingController.adminTopups` | See `SellerBillingController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-billing/topups/{topupId}/decision` | `SellerBillingController.decideTopup` | See `SellerBillingController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/billing/invoices` | `SellerBillingController.sellerInvoices` | See `SellerBillingController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/billing/invoices/{invoiceId}` | `SellerBillingController.sellerInvoiceDetail` | See `SellerBillingController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/billing/invoices/{invoiceId}/pdf` | `SellerBillingController.downloadInvoicePdf` | See `SellerBillingController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/seller-billing/invoices/generate` | `SellerBillingController.generateInvoices` | See `SellerBillingController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/seller-billing/sellers/{sellerId}/platform-fee` | `SellerBillingController.configurePlatformFee` | See `SellerBillingController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/purchase-invoices` | `SellerBusinessController.uploadInvoice` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/purchase-invoices` | `SellerBusinessController.listInvoices` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/retry-ocr` | `SellerBusinessController.retryInvoiceOcr` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/purchase-invoices/{invoiceId}` | `SellerBusinessController.getInvoice` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/items` | `SellerBusinessController.addManualItem` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| PUT | `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}` | `SellerBusinessController.reviewItem` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}/skip` | `SellerBusinessController.skipItem` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/post-to-inventory` | `SellerBusinessController.postToInventory` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/complete-review` | `SellerBusinessController.completeReview` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/commercial-terms` | `SellerBusinessController.commercialTerms` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/subscription-invoices` | `SellerBusinessController.subscriptionInvoices` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/commission-ledger` | `SellerBusinessController.commissionLedger` | See `SellerBusinessController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me` | `SellerController.getCurrentSeller` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| PUT | `/sellers/me/address` | `SellerController.updateMyAddress` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| PUT | `/sellers/me/availability` | `SellerController.updateStoreAvailability` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/products` | `SellerController.getMyProducts` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/products` | `SellerController.addMyProduct` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| PUT | `/sellers/me/products/{productId}` | `SellerController.updateMyProduct` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| DELETE | `/sellers/me/products/{productId}` | `SellerController.deleteMyProduct` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/orders` | `SellerController.getMyOrders` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/order-adjustments` | `SellerController.getMyOrderAdjustments` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/orders/{orderId}/unavailable-items` | `SellerController.markOrderItemsUnavailable` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/destination` | `SellerController.revealOrderRefundDestination` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/start` | `SellerController.startExternalOrderRefund` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/complete` | `SellerController.completeExternalOrderRefund` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/failed` | `SellerController.failExternalOrderRefund` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/orders/{orderId}/status` | `SellerController.updateMyOrderStatus` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/discounts` | `SellerController.getMyDiscounts` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/discounts` | `SellerController.addMyDiscount` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| DELETE | `/sellers/me/discounts/{ruleId}` | `SellerController.deleteMyDiscount` | See `SellerController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-credit/sellers/{sellerId}` | `SellerCreditPolicyController.getSellerPolicy` | See `SellerCreditPolicyController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/seller-credit/sellers/{sellerId}` | `SellerCreditPolicyController.updateSellerPolicy` | See `SellerCreditPolicyController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/seller-credit/enforcement` | `SellerCreditPolicyController.updateEnforcement` | See `SellerCreditPolicyController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/credit-notices` | `SellerCreditPolicyController.sellerNotices` | See `SellerCreditPolicyController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/credit-notices/{noticeId}/read` | `SellerCreditPolicyController.markNoticeRead` | See `SellerCreditPolicyController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/documents` | `SellerDocumentController.upload` | See `SellerDocumentController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/documents` | `SellerDocumentController.mine` | See `SellerDocumentController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/sellers/{sellerId}/documents` | `SellerDocumentController.adminList` | See `SellerDocumentController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/sellers/{sellerId}/documents/{documentId}` | `SellerDocumentController.download` | See `SellerDocumentController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/sellers/{sellerId}/documents/{documentId}/scan` | `SellerDocumentController.rescan` | See `SellerDocumentController` crosswalk; KEEP — no route removal proposed |
| POST | `/admin/sellers/{sellerId}/documents/{documentId}/verification` | `SellerDocumentController.verify` | See `SellerDocumentController` crosswalk; KEEP — no route removal proposed |
| POST | `/seller-registration/leads` | `SellerOnboardingLeadController.start` | See `SellerOnboardingLeadController` crosswalk; KEEP — no route removal proposed |
| POST | `/seller-registration/leads/{leadId}/send-contact-otps` | `SellerOnboardingLeadController.sendContactOtps` | See `SellerOnboardingLeadController` crosswalk; KEEP — no route removal proposed |
| POST | `/seller-registration/leads/{leadId}/verify-contact` | `SellerOnboardingLeadController.verifyContact` | See `SellerOnboardingLeadController` crosswalk; KEEP — no route removal proposed |
| POST | `/seller-registration/leads/{leadId}/callback` | `SellerOnboardingLeadController.callback` | See `SellerOnboardingLeadController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/payment-destination` | `SellerPaymentController.destination` | See `SellerPaymentController` crosswalk; KEEP — no route removal proposed |
| PUT | `/sellers/me/payment-destination` | `SellerPaymentController.saveDestination` | See `SellerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/complaints` | `SellerPaymentController.complaints` | See `SellerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/complaints/summary` | `SellerPaymentController.complaintSummary` | See `SellerPaymentController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/complaints/{issueId}/response` | `SellerPaymentController.respondToComplaint` | See `SellerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/payments` | `SellerPaymentController.payments` | See `SellerPaymentController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/payments/{paymentId}/decision` | `SellerPaymentController.decide` | See `SellerPaymentController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/payments/{paymentId}/refund` | `SellerPaymentController.refund` | See `SellerPaymentController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/draft` | `SellerRegistrationDraftController.get` | See `SellerRegistrationDraftController` crosswalk; KEEP — no route removal proposed |
| PUT | `/sellers/me/draft` | `SellerRegistrationDraftController.save` | See `SellerRegistrationDraftController` crosswalk; KEEP — no route removal proposed |
| DELETE | `/sellers/me/draft` | `SellerRegistrationDraftController.delete` | See `SellerRegistrationDraftController` crosswalk; KEEP — no route removal proposed |
| GET | `/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.publicSettings` | See `SellerRegistrationOtpConfigController` crosswalk; KEEP — no route removal proposed |
| GET | `/registration/otp-settings` | `SellerRegistrationOtpConfigController.publicSettings` | See `SellerRegistrationOtpConfigController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.adminSettings` | See `SellerRegistrationOtpConfigController` crosswalk; KEEP — no route removal proposed |
| GET | `/admin/seller-registration/otp-settings/history` | `SellerRegistrationOtpConfigController.adminHistory` | See `SellerRegistrationOtpConfigController` crosswalk; KEEP — no route removal proposed |
| PUT | `/admin/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.update` | See `SellerRegistrationOtpConfigController` crosswalk; KEEP — no route removal proposed |
| POST | `/buyers/orders/{orderId}/returns` | `SellerReturnController.request` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/orders/{orderId}/return-eligibility` | `SellerReturnController.returnEligibility` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| GET | `/buyers/me/returns` | `SellerReturnController.buyerReturns` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| GET | `/sellers/me/returns` | `SellerReturnController.sellerReturns` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/returns/{returnId}/decision` | `SellerReturnController.decision` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/returns/{returnId}/receipt` | `SellerReturnController.receipt` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| POST | `/sellers/me/returns/{returnId}/refund` | `SellerReturnController.refund` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| GET | `/delivery/returns/available` | `SellerReturnController.available` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| GET | `/delivery/returns/mine` | `SellerReturnController.assigned` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| POST | `/delivery/returns/{returnId}/claim` | `SellerReturnController.claim` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| POST | `/delivery/returns/{returnId}/pickup` | `SellerReturnController.pickup` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| POST | `/delivery/returns/{returnId}/handover` | `SellerReturnController.handover` | See `SellerReturnController` crosswalk; KEEP — no route removal proposed |
| GET | `/seller-service-area` | `SellerServiceAreaController.getConfiguration` | See `SellerServiceAreaController` crosswalk; KEEP — no route removal proposed |
| PUT | `/seller-service-area` | `SellerServiceAreaController.updateConfiguration` | See `SellerServiceAreaController` crosswalk; KEEP — no route removal proposed |

### Manifest limitations

- The parser combines class-level `@RequestMapping` prefixes and literal path arrays for `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping` and `@DeleteMapping`.
- Method-level `@RequestMapping` is detected and fails the guard rather than silently omitted.
- Composed/custom mapping annotations, constant-derived paths, implicit mappings and Spring runtime registration are not independently resolved by this lexical parser.
- No endpoint is removable until each row has verified frontend or operational caller, auth mode, role/permission/ownership, backend test, E2E/workflow/script/scheduled-job reference and API/OpenAPI documentation disposition.

## 3A. Controller consumer, security and test crosswalk

**Scope:** All 41 production controller classes and all 289 remaining expanded operations. This is a controller-level traceability index; it does not claim that a named test asserts every method or that a candidate module proves a dynamic call. `No controller-specific test found` is an explicit coverage gap, not permission to delete the route.

| Controller | Operations | Frontend/domain or operational consumer | Security boundary to preserve | Backend test evidence | UI/E2E/operations evidence | Disposition |
|---|---:|---|---|---|---|---|
| `AuthController` | 16 | authApi | Public OTP/CSRF/handoff entry points plus authenticated session and role operations; CSRF/rate-limit checks apply | AuthControllerAddressTest; AuthControllerPortalHandoffTest; AuthServicePortalSessionTest; SessionAuthenticationFilterTest | e2e/login.spec.ts; e2e/order-daily-help-lifecycle.spec.ts | KEEP — no removal proposed without method-level negative proof |
| `BuyerController` | 10 | buyerApi, buyerOrdersApi, buyerPaymentsApi, buyerReturnsApi, catalogApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | BuyerControllerOrderAuthorizationTest; BuyerAddressServiceTest; OrderBuyerAccessPolicyTest | buyer checkout/order visibility, grouping and launch-readiness suites | KEEP — no removal proposed without method-level negative proof |
| `BuyerPaymentController` | 7 | buyerPaymentsApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | No controller-specific test found; retain pending method-level contract coverage | buyerPaymentPanelActions.test.ts; orderComplaintsWorkflow.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `DailyHelpController` | 20 | dailyHelpApi, dailyHelpProviderApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | DailyHelpControllerTest; DailyHelpServiceTest; DailyHelpSchedulingServiceTest; DailyHelpOtpGeneratorTest | e2e/order-daily-help-lifecycle.spec.ts; dailyHelpBuyerExperience.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `DeliveryController` | 10 | deliveryApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | DeliveryControllerTest; DeliveryControllerRoleTest; DeliveryServiceTest; DeliveryOtpResendGuardTest; DeliveryConfigurationServiceTest | deliveryApi.test.ts; deliveryRouteLifecycleInvariants.test.mjs; deliveryCompletionAuthority.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `DeliveryTrackingController` | 2 | trackingApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | DeliveryTrackingControllerSecurityTest; DeliveryTrackingServiceTest | deliveryApi.test.ts; buyerOrderTrackingPage.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `HealthController` | 3 | Render/container health probes; `scripts/production-smoke.mjs` | Public routes; `/health/live` does not touch DB; `/health` and `/health/ready` validate datasource connection | HealthControllerTest; HealthControllerRouteTest | scripts/production-smoke.mjs; deployment health/readiness procedure | KEEP — no removal proposed without method-level negative proof |
| `E2eAuthController` | 1 | No browser domain API; E2E-only | Outer `/e2e/**` permitAll; controller requires staging environment, 32+ char flow token and allowlisted identity; optional runId validated | E2eAuthControllerTest; E2eRunTaggingTest | e2e/login.spec.ts; staging buyer-token and role-fixture workflows | KEEP — no removal proposed without method-level negative proof |
| `E2eFixtureController` | 3 | No browser domain API; E2E-only | Outer `/e2e/**` permitAll; each route requires E2eRunTagging staging/strong-token/runId guard | E2eFixtureControllerTest; E2eFixtureServiceTest; E2eRunTaggingTest | e2e-login.yml; phase1-staging-transactional-e2e.yml; Oracle staging transaction workflows | KEEP — no removal proposed without method-level negative proof |
| `E2eOtpController` | 2 | No browser domain API; E2E-only | Outer `/e2e/**` permitAll; controller requires separate staging OTP token, safely configured capture and allowlisted identity | E2eOtpControllerTest; E2eOtpCaptureServiceTest | e2e/login.spec.ts; staging OTP capture | KEEP — no removal proposed without method-level negative proof |
| `E2eRunCleanupController` | 1 | No browser domain API; E2E-only | Outer `/e2e/**` permitAll; controller requires E2eRunTagging staging/strong-token/runId guard | E2eRunCleanupControllerTest; E2eRunCleanupServiceTest; E2eRunTaggingTest | e2e-login.yml; run-scoped cleanup workflows | KEEP — no removal proposed without method-level negative proof |
| `AdminController` | 30 | adminApi | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | AdminResponseDtoTest; AdminSecurityAuditInterceptorTest; admin endpoint UI regression suite | adminAccounts/adminBuyers/adminDailyHelp/adminDecisions/adminDirectory/adminOrders suites | KEEP — no removal proposed without method-level negative proof |
| `AdminDiagnosticsController` | 1 | adminApi | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | AdminDiagnosticsControllerTest | adminDiagnostics.test.ts; scripts/production-smoke.mjs | KEEP — no removal proposed without method-level negative proof |
| `AdminFinancialConfigurationController` | 8 | adminApi | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | AdminFinancialConfigurationControllerTest; AdminFinancialConfigurationServiceTest | adminFinancialConfiguration.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `AdminMfaController` | 4 | adminApi (admin-only) | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | AdminMfaFilterTest; AdminMfaServiceTest | No dedicated browser E2E located; keep MFA controls | KEEP — no removal proposed without method-level negative proof |
| `AdminOrderController` | 10 | adminApi | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | AdminOrderRefundCommissionBasisTest | adminOrders.test.ts; orderComplaintsWorkflow.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `AdminSellerBillingDebitNoteController` | 1 | adminApi (admin-only) | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | SellerBillingDebitNoteServiceTest; no controller-specific test found | sellerBilling.test.mjs; sellerBillingCompletion.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `AdminSellerBillingProofController` | 2 | adminApi (admin-only) | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | SellerDocumentControllerTest; no controller-specific test found | sellerBillingCompletion.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `AdminSellerCommercialController` | 4 | adminApi; sellerPurchaseInvoiceApi | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | SellerCommercialLedgerServiceTest; SellerSubscriptionBillingServiceTest | sellerBilling.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `AdminSellerFinancialReconciliationController` | 9 | adminApi | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | SellerFinancialReportServiceTest; OrderFinancialReadServiceTest; no controller-specific test found | No dedicated route-level E2E located; keep finance read paths | KEEP — no removal proposed without method-level negative proof |
| `AdminSellerFinancialReportsController` | 1 | adminApi | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | SellerFinancialReportServiceTest; no controller-specific test found | No dedicated route-level E2E located; keep finance reports | KEEP — no removal proposed without method-level negative proof |
| `AdminSellerOnboardingController` | 8 | adminApi | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | AdminSellerOnboardingControllerTest; AdminSellerOnboardingControllerSecurityTest | adminDecisions.test.ts; sellerRegistrationValidation.test.ts | KEEP — no removal proposed without method-level negative proof |
| `AdminSellerPaymentController` | 10 | adminApi | `/admin/**` requires ROLE_ADMIN; preserve finer permission, MFA/step-up and audit checks | SellerDirectPaymentServiceTest; SellerBillingInvoiceServiceTest; no controller-specific test found | sellerBilling.test.mjs; sellerBillingCompletion.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `NegotiationChatController` | 6 | negotiationChatApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | NegotiationChatControllerAuthorizationTest; NegotiationChatServiceTest | bargainCartTransition.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `OrderFinancialReadController` | 2 | `OrderFinancialBreakdown.tsx` buyer/seller views | Buyer route requires ROLE_BUYER; seller route requires Bearer session role SELLER and resolves seller by stable userId; both service queries scope order owner | OrderFinancialReadControllerTest; OrderFinancialReadServiceTest | buyerRevenueUx.test.ts; sellerBilling.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `PrivacyComplianceController` | 8 | `IndiaComplianceSettings.tsx` admin configuration/queue; no direct user self-service API module located | Public notice metadata; authenticated userId for self-service; `/admin/**` ROLE_ADMIN plus AdminMfaFilter step-up and controller admin guard for queue/config | PrivacyComplianceControllerTest; PrivacyComplianceServiceTest | IndiaComplianceSettings.tsx; no browser E2E for user privacy request API located | KEEP — no removal proposed without method-level negative proof |
| `SearchAnalyticsController` | 1 | catalogApi; adminApi | Public search event endpoint; must not expose user/private data | SearchAnalyticsControllerTest | buyerSearch.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerApplicationController` | 14 | sellerOnboardingApi | Seller-session self-service; application-token continuation; admin review paths require ROLE_ADMIN | SellerOnboardingLeadServiceTest; no controller-specific test found | sellerRegistrationValidation.test.ts | KEEP — no removal proposed without method-level negative proof |
| `SellerApplicationReviewController` | 4 | Admin seller application review UI; no separate domain API module located | `/admin/**` requires ROLE_ADMIN plus AdminMfaFilter session-bound step-up; application/document IDs are composite-scoped by service | SellerApplicationReviewControllerTest; SellerApplicationReviewServiceTest; AdminMfaFilterTest | No dedicated browser E2E located; admin review UI is the caller | KEEP — no removal proposed without method-level negative proof |
| `SellerBillingCompletionController` | 7 | sellerApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerBillingInvoiceServiceTest; SellerBillingDebitNoteServiceTest; no controller-specific test found | sellerBillingCompletion.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerBillingController` | 9 | seller billing invoice history/PDF, prepaid top-ups and admin billing controls | Seller routes require Bearer session role SELLER and seller profile by stable userId; `/admin/**` requires ROLE_ADMIN plus AdminMfaFilter step-up; admin actor IDs are stable UserEntity.userId | SellerBillingControllerContractTest; SellerBillingInvoiceServiceTest; AdminFinancialConfigurationServiceTest; SellerBillingDebitNoteServiceTest; SellerBillingCreditNoteTest | sellerBilling.test.mjs; sellerBillingUx.test.ts | KEEP — no removal proposed without method-level negative proof |
| `SellerBusinessController` | 12 | `sellerPurchaseInvoiceApi` purchase invoice, commercial terms, subscription invoice and commission ledger views | Every seller route requires Bearer session role SELLER and resolves sellerId from stable authenticated userId; invoice/item/document queries remain seller-scoped | SellerBusinessControllerContractTest; SellerSubscriptionBillingServiceTest; SellerInvoiceOcrServiceTest; SellerInvoiceLineParserTest; seller purchase-invoice service tests | sellerBusinessManagement.test.mjs; no dedicated subscription invoice browser E2E located | KEEP — no removal proposed without method-level negative proof |
| `SellerController` | 18 | sellerApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerControllerAuthorizationTest; SellerServiceTest | sellerPortalOperations.test.mjs; sellerProduct.test.ts | KEEP — no removal proposed without method-level negative proof |
| `SellerCreditPolicyController` | 5 | Seller credit notices and admin credit-policy/enforcement controls | Seller routes require Bearer role SELLER and stable userId-to-sellerId; `/admin/**` requires ROLE_ADMIN plus AdminMfaFilter step-up; admin actor is UserEntity.userId | SellerCreditPolicyControllerTest; SellerCreditPolicyServiceTest | sellerCreditPolicyUi.test.mjs; no dedicated browser E2E for admin policy update located | KEEP — no removal proposed without method-level negative proof |
| `SellerDocumentController` | 6 | Seller document upload/status and admin document review/scan/download | Seller routes require Bearer role SELLER and stable userId-to-sellerId; `/admin/**` requires ROLE_ADMIN plus AdminMfaFilter step-up; verification actor is UserEntity.userId | SellerDocumentControllerTest; SellerDocumentServiceTest; ClamAvMalwareScannerTest; AdminMfaFilterTest | sellerBusinessManagement.test.mjs; no dedicated browser E2E for admin document review located | KEEP — no removal proposed without method-level negative proof |
| `SellerOnboardingLeadController` | 4 | `sellerOnboardingApi` and SellerRegistrationWizard | Public unauthenticated routes explicitly permitted in SecurityConfig; normalized contact, per-contact/per-lead rate limits, UUID lead references, OTP channel verification and callback consent/state guards | SellerOnboardingLeadControllerTest; SellerOnboardingLeadServiceTest; SecurityConfigTest | sellerRegistrationValidation.test.ts; seller registration browser flow | KEEP — no removal proposed without method-level negative proof |
| `SellerPaymentController` | 8 | `sellerPaymentsApi` seller UPI destination, complaints, UTR decisions and seller-funded refunds | Every route resolves active SELLER bearer session via SellerService and scopes all payment/issue operations to sellerId; actor email comes from seller profile | SellerPaymentControllerTest; SellerDirectPaymentServiceTest | sellerBilling.test.mjs; orderComplaintsWorkflow.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerRegistrationDraftController` | 3 | `sellerApi` and SellerRegistrationWizard | Any authenticated role may prepare a seller application; all routes derive userId from bearer session; request userId is ignored | SellerRegistrationDraftControllerSecurityTest; SellerRegistrationDraftServiceTest | sellerRegistrationValidation.test.ts; SellerRegistrationWizard draft restore/save flow | KEEP — no removal proposed without method-level negative proof |
| `SellerRegistrationOtpConfigController` | 5 | `SellerRegistrationWizard.tsx` public policy bootstrap; `SellerRegistrationOtpConfig.tsx` admin settings/history | Public GET aliases return only required channel flags; admin GET/history/PUT require ROLE_ADMIN + AdminMfaFilter step-up; writes derive actor from session and preserve at least one channel | SellerRegistrationOtpConfigControllerSecurityTest; SellerRegistrationOtpConfigControllerTest; SellerRegistrationOtpConfigServiceTest | sellerRegistrationValidation.test.ts; SellerRegistrationOtpConfig.tsx | KEEP — no removal proposed without method-level negative proof |
| `SellerReturnController` | 12 | buyerReturnsApi; sellerReturnsApi; deliveryReturnsApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerReturnServiceTest; SellerReturnServiceOwnershipTest; SellerReturnServiceRefundGuardTest | sellerReturnLifecycleIsolation.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerServiceAreaController` | 2 | `SellerRegistrationWizard.tsx`; `adminApi` / `useAdminConfiguration.ts` | Public GET; PUT explicitly requires ROLE_ADMIN in controller; authenticated UserEntity supplies actor; path is outside AdminMfaFilter `/admin/**` | SellerServiceAreaControllerTest; SellerServiceAreaServiceTest; SecurityConfigTest | checkoutDeliveryLocation.test.ts; savedAddress.test.ts; seller registration wizard | KEEP — no removal proposed without method-level negative proof |

### Crosswalk interpretation and follow-up

- The 18 domain API modules were scanned for literal/template path references. Module names above identify the domain owner or operational caller family; the CI lexical path report is a candidate map, not an AST call graph or proof of method/verb alignment.
- Security boundaries are summarized from `SecurityConfig` and controller/service behavior. The outer `/admin/**` matcher, public allowlists, application-token paths and E2E run-token guards must not be generalized across methods in the same controller.
- Backend and browser test filenames are coverage evidence at file/workflow level only. Tests marked absent remain gaps; they are not silently treated as passed coverage.
- `HealthController.checkHealth` exposes both `/health` and `/health/ready`; `catalogApi.checkHealth` calls `/health`. `checkLiveness` exposes `/health/live`. Keep all three mappings because hosting probes and application health reads use them.
- Seller application review and several seller-finance controllers still have no controller-named tests in the current backend tree. Their routes remain KEEP; add direct authorization/contract tests before any future route removal.
- All remaining routes are retained. C1 removed only the disabled `POST /sellers/register` route after its 410 behavior, unused frontend adapter, public matcher and docs/test references were reconciled.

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

## 3B. Static dependency, export, configuration and comment inventory

The C1 static inventory is automated by `scripts/cleanup-static-inventory.mjs` and runs in CI through `bun run quality:cleanup:static`.

- TypeScript `any` usages are counted as AST `AnyKeyword` nodes, excluding comments and strings.
- Exported declarations are counted for inventory; this is not an unused-export detector.
- TODO/FIXME/HACK/XXX, PR-history, legacy, deprecated, fallback and compatibility markers are counted only inside recognized source comments.
- Direct `package.json` dependencies are compared with static import/require sites, CSS `@import` directives and known CLI invocations such as `node --import tsx`. A zero-import result is a manual-review candidate only; no package is automatically removed.
- `import.meta.env`, `process.env`, Java `System.getenv`, `System.getProperty` and Spring `@Value` references are inventoried; feature-flag-like keys are highlighted.
- The report includes file references and explicit scanner limitations. It cannot see provider-dashboard values, externally injected secrets, reflection, dynamic package names or external consumers.
- The exact counts are generated by the final CI run; do not copy historical counts from an earlier commit.

## 4. Known route candidates and decisions

| Route / family | Initial decision | Why |
|---|---|---|
| `POST /sellers/register` | Removed in C1 | The disabled HTTP 410 handler, public security matcher, obsolete API reference and direct controller test were removed together. Canonical OTP-verified seller onboarding remains through seller-registration leads and seller applications. |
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


## Manifest and crosswalk synchronization

- The 289 source operations are persisted in section 2B and each row points to its owning controller crosswalk in section 3A.
- `scripts/cleanup-inventory-audit.mjs` compares every persisted method/path/handler and controller-crosswalk row with the current parsed source order and route count.
- The same guard verifies 41 controller crosswalk rows, operation counts per controller and the exact 18-module frontend API inventory.
- `tests/cleanupInventoryAudit.test.mjs` asserts the 41/287/289 baseline, route uniqueness, absence of the retired route and 41/41, 289/289, 18/18 crosswalk coverage.
- `scripts/cleanup-static-inventory.mjs` and `tests/cleanupStaticInventory.test.mjs` inventory AST `any`, comment markers, exports, direct dependencies and source config references without auto-deleting candidates.
- Source inspection confirmed 41 controller classes, 287 mapping declarations, 289 expanded operations and no method-level `@RequestMapping`. Exact-head CI is still required to execute the newest guards.

## 8. C1 closure checklist and limitations

- [x] Enumerate all 41 production controllers and parse 287 method-level mapping declarations into 289 expanded method/path operations.
- [x] Persist the exact route manifest and cross-reference all 289 operations to their owning controller's consumer/security/test disposition.
- [x] Inventory all 18 frontend domain API modules and add a controller-level frontend/operational consumer map.
- [x] Record backend test files, browser E2E/UI suites, workflows and explicit coverage gaps; absent direct tests are not treated as proof of inactivity.
- [x] Record the security boundary by controller family, including public allowlists, ROLE_ADMIN, application-token and staging run-token boundaries.
- [x] Remove the disabled direct seller registration endpoint together with its public matcher, API entries and obsolete direct-handler test.
- [x] Retain health/readiness, admin diagnostics, E2E support, privacy, identity compatibility, financial and delivery controls where current or operational consumers exist.
- [x] Reconcile source route counts and docs/API.md; the API reference no longer lists the retired route.
- [x] Add CI guards for route-manifest/crosswalk drift and static dependency/config/comment metrics.
- [ ] Final exact-head CI must pass after the last code and documentation updates.
 
**Known limits (not deletion permission):** controller-level crosswalks summarize the boundary; per-method DTO fields, permission/ownership conditions, transaction/idempotency behavior and assertion-level test coverage remain in the cited handler/service/test source. No additional route is classified as unused. No live Oracle dictionary, runtime registration, external consumer or deployed hosting configuration was queried by C1.
