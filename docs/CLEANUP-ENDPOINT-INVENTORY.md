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
| `SellerController` | Seller catalogue/orders | Legacy direct registration route removed in C1; remaining routes are live seller capabilities |
| `SellerCreditPolicyController` | Seller credit | Keep V76 policy, notice and OFF/WARN_ONLY/ENFORCE gate |
| `SellerDocumentController` | Seller/admin documents | Keep private-document access, scan and verification permissions |
| `SellerOnboardingLeadController` | Seller lead capture | Trace current registration entry and admin lead workflows |
| `SellerPaymentController` | Seller payment/refund | Keep seller-direct payment/refund semantics and ledger ownership |
| `SellerRegistrationDraftController` | Seller onboarding draft | Trace registration draft save/resume/delete flow |
| `SellerRegistrationOtpConfigController` | Admin onboarding configuration | Keep OTP security and operational configuration |
| `SellerReturnController` | Seller returns | Keep distinct return and pickup lifecycle |
| `SellerServiceAreaController` | Seller service area | Trace buyer discovery, delivery radius and seller configuration |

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

**Evidence SHA:** `a077f30bb8d799a60910919097eab6753bcb9de5` (C1 branch CI, frontend inventory guard).

The following 289 operations were emitted by `scripts/cleanup-inventory-audit.mjs` from the 41 production controller source files. This is a source annotation manifest, not proof of Spring runtime registration, authorization or a client contract. Each operation still requires the caller/test/role/documentation crosswalk described in section 5.

| HTTP method | Expanded path | Controller handler | Caller / role / test crosswalk |
|---|---|---|---|
| GET | `/admin/buyers` | `AdminController.getBuyers` | Pending method-level trace |
| GET | `/admin/sellers` | `AdminController.getAllSellers` | Pending method-level trace |
| PATCH | `/admin/sellers/{sellerId}` | `AdminController.updateSellerProfile` | Pending method-level trace |
| GET | `/admin/delivery` | `AdminController.getAllDeliveryAgents` | Pending method-level trace |
| GET | `/admin/analytics/demand-trends` | `AdminController.getDemandAnalytics` | Pending method-level trace |
| GET | `/admin/analytics/search-trends` | `AdminController.getSearchTrends` | Pending method-level trace |
| GET | `/admin/sellers/pending` | `AdminController.getPendingSellers` | Pending method-level trace |
| POST | `/admin/sellers/{sellerId}/approve` | `AdminController.approveSeller` | Pending method-level trace |
| POST | `/admin/sellers/{sellerId}/reject` | `AdminController.rejectSeller` | Pending method-level trace |
| GET | `/admin/delivery/pending` | `AdminController.getPendingDeliveryAgents` | Pending method-level trace |
| POST | `/admin/delivery/{agentId}/approve` | `AdminController.approveDeliveryAgent` | Pending method-level trace |
| POST | `/admin/delivery/{agentId}/reject` | `AdminController.rejectDeliveryAgent` | Pending method-level trace |
| GET | `/admin/daily-help/helpers` | `AdminController.getDailyHelpHelpers` | Pending method-level trace |
| POST | `/admin/daily-help/helpers/{professionalId}/verification` | `AdminController.updateDailyHelpProfessionalVerification` | Pending method-level trace |
| POST | `/admin/daily-help/helpers/{professionalId}/availability` | `AdminController.updateDailyHelpProfessionalAvailability` | Pending method-level trace |
| GET | `/admin/daily-help/configuration` | `AdminController.getDailyHelpConfiguration` | Pending method-level trace |
| PUT | `/admin/daily-help/configuration` | `AdminController.updateDailyHelpConfiguration` | Pending method-level trace |
| GET | `/admin/returns/policies` | `AdminController.getReturnPolicies` | Pending method-level trace |
| PUT | `/admin/returns/policies` | `AdminController.updateReturnPolicy` | Pending method-level trace |
| GET | `/admin/daily-help/services` | `AdminController.getDailyHelpServices` | Pending method-level trace |
| POST | `/admin/daily-help/services` | `AdminController.createDailyHelpService` | Pending method-level trace |
| PUT | `/admin/daily-help/services/{serviceId}` | `AdminController.updateDailyHelpService` | Pending method-level trace |
| GET | `/admin/accounts` | `AdminController.getAccountDirectory` | Pending method-level trace |
| PATCH | `/admin/buyers/{userId}` | `AdminController.updateBuyerDetails` | Pending method-level trace |
| POST | `/admin/accounts/{userId}/status` | `AdminController.updateAccountStatus` | Pending method-level trace |
| POST | `/admin/accounts/{userId}/revoke-sessions` | `AdminController.revokeAccountSessions` | Pending method-level trace |
| GET | `/admin/accounts/{userId}/audit` | `AdminController.getAccountAudit` | Pending method-level trace |
| GET | `/admin/delivery/configuration` | `AdminController.getDeliveryConfiguration` | Pending method-level trace |
| PUT | `/admin/delivery/configuration` | `AdminController.updateDeliveryConfiguration` | Pending method-level trace |
| POST | `/admin/sellers/{sellerId}/location` | `AdminController.verifySellerLocation` | Pending method-level trace |
| GET | `/admin/diagnostics` | `AdminDiagnosticsController.getDiagnostics` | Pending method-level trace |
| GET | `/admin/financial-configuration` | `AdminFinancialConfigurationController.list` | Pending method-level trace |
| POST | `/admin/financial-configuration/delivery-commission` | `AdminFinancialConfigurationController.configureDeliveryCommission` | Pending method-level trace |
| POST | `/admin/financial-configuration/seller-tax-profiles` | `AdminFinancialConfigurationController.createSellerTaxProfile` | Pending method-level trace |
| POST | `/admin/financial-configuration/tax-rules` | `AdminFinancialConfigurationController.createTaxRule` | Pending method-level trace |
| POST | `/admin/financial-configuration/buyer-platform-fee-rules` | `AdminFinancialConfigurationController.createBuyerFeeRule` | Pending method-level trace |
| POST | `/admin/financial-configuration/ku-tax-profiles` | `AdminFinancialConfigurationController.createKuTaxProfile` | Pending method-level trace |
| POST | `/admin/financial-configuration/delivery-classifications` | `AdminFinancialConfigurationController.createDeliveryClassification` | Pending method-level trace |
| POST | `/admin/financial-configuration/{configurationType}/{configurationId}/decision` | `AdminFinancialConfigurationController.decide` | Pending method-level trace |
| GET | `/admin/mfa/status` | `AdminMfaController.status` | Pending method-level trace |
| POST | `/admin/mfa/enroll` | `AdminMfaController.beginEnrollment` | Pending method-level trace |
| POST | `/admin/mfa/confirm` | `AdminMfaController.confirmEnrollment` | Pending method-level trace |
| POST | `/admin/mfa/verify` | `AdminMfaController.verifyStepUp` | Pending method-level trace |
| GET | `/admin/orders` | `AdminOrderController.list` | Pending method-level trace |
| PATCH | `/admin/orders/{orderId}` | `AdminOrderController.updateDetails` | Pending method-level trace |
| POST | `/admin/orders/{orderId}/cancel` | `AdminOrderController.cancel` | Pending method-level trace |
| PUT | `/admin/orders/{orderId}/items` | `AdminOrderController.updateItems` | Pending method-level trace |
| GET | `/admin/orders/{orderId}/history` | `AdminOrderController.history` | Pending method-level trace |
| GET | `/admin/orders/{orderId}/notes` | `AdminOrderController.notes` | Pending method-level trace |
| POST | `/admin/orders/{orderId}/notes` | `AdminOrderController.addNote` | Pending method-level trace |
| GET | `/admin/orders/{orderId}/refunds` | `AdminOrderController.refunds` | Pending method-level trace |
| POST | `/admin/orders/{orderId}/refunds` | `AdminOrderController.requestRefund` | Pending method-level trace |
| POST | `/admin/orders/{orderId}/refunds/{refundId}/processed` | `AdminOrderController.markRefundProcessed` | Pending method-level trace |
| POST | `/admin/seller-billing/invoices/{invoiceId}/debit-notes` | `AdminSellerBillingDebitNoteController.issue` | Pending method-level trace |
| GET | `/admin/seller-billing/topups/{topupId}/proofs` | `AdminSellerBillingProofController.listProofs` | Pending method-level trace |
| GET | `/admin/seller-billing/topups/{topupId}/proofs/{proofId}` | `AdminSellerBillingProofController.downloadProof` | Pending method-level trace |
| PUT | `/admin/sellers/{sellerId}/commercial-terms` | `AdminSellerCommercialController.updateTerms` | Pending method-level trace |
| POST | `/admin/sellers/subscription-invoices/generate` | `AdminSellerCommercialController.generateSubscriptionInvoices` | Pending method-level trace |
| GET | `/admin/sellers/subscription-invoices` | `AdminSellerCommercialController.subscriptionInvoices` | Pending method-level trace |
| POST | `/admin/sellers/{sellerId}/subscription-invoices/{invoiceId}/record-payment` | `AdminSellerCommercialController.recordSubscriptionPayment` | Pending method-level trace |
| GET | `/admin/seller-financial-reconciliation/sellers` | `AdminSellerFinancialReconciliationController.sellers` | Pending method-level trace |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders` | `AdminSellerFinancialReconciliationController.orders` | Pending method-level trace |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/summary` | `AdminSellerFinancialReconciliationController.summary` | Pending method-level trace |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/issues` | `AdminSellerFinancialReconciliationController.issues` | Pending method-level trace |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders/{orderId}` | `AdminSellerFinancialReconciliationController.orderDetail` | Pending method-level trace |
| GET | `/admin/seller-billing/sellers/{sellerId}/invoices/preview` | `AdminSellerFinancialReconciliationController.preview` | Pending method-level trace |
| POST | `/admin/seller-billing/sellers/{sellerId}/invoices` | `AdminSellerFinancialReconciliationController.generate` | Pending method-level trace |
| GET | `/admin/seller-billing/invoices/{invoiceId}/pdf` | `AdminSellerFinancialReconciliationController.invoicePdf` | Pending method-level trace |
| GET | `/admin/seller-billing/invoices/{invoiceId}/email-status` | `AdminSellerFinancialReconciliationController.emailStatus` | Pending method-level trace |
| GET | `/admin/seller-financial-reports/summary` | `AdminSellerFinancialReportsController.summary` | Pending method-level trace |
| GET | `/admin/seller-leads` | `AdminSellerOnboardingController.list` | Pending method-level trace |
| GET | `/admin/seller-leads/assignees` | `AdminSellerOnboardingController.assignees` | Pending method-level trace |
| GET | `/admin/seller-leads/summary` | `AdminSellerOnboardingController.summary` | Pending method-level trace |
| GET | `/admin/seller-leads/{leadId}/activity` | `AdminSellerOnboardingController.activity` | Pending method-level trace |
| POST | `/admin/seller-leads/{leadId}/resend-contact-otps` | `AdminSellerOnboardingController.resendContactOtps` | Pending method-level trace |
| PATCH | `/admin/seller-leads/{leadId}` | `AdminSellerOnboardingController.update` | Pending method-level trace |
| GET | `/admin/seller-leads/{leadId}/notes` | `AdminSellerOnboardingController.notes` | Pending method-level trace |
| POST | `/admin/seller-leads/{leadId}/notes` | `AdminSellerOnboardingController.addNote` | Pending method-level trace |
| GET | `/admin/payment-destinations` | `AdminSellerPaymentController.list` | Pending method-level trace |
| GET | `/admin/payment-destinations/order-issues` | `AdminSellerPaymentController.orderIssues` | Pending method-level trace |
| PATCH | `/admin/payment-destinations/order-issues/{issueId}` | `AdminSellerPaymentController.updateIssue` | Pending method-level trace |
| GET | `/admin/payment-destinations/complaint-suspension-policy` | `AdminSellerPaymentController.complaintSuspensionPolicy` | Pending method-level trace |
| GET | `/admin/payment-destinations/complaint-suspension-policy/history` | `AdminSellerPaymentController.complaintSuspensionPolicyHistory` | Pending method-level trace |
| PUT | `/admin/payment-destinations/complaint-suspension-policy` | `AdminSellerPaymentController.updateComplaintSuspensionPolicy` | Pending method-level trace |
| GET | `/admin/payment-destinations/cod-settings` | `AdminSellerPaymentController.codSettings` | Pending method-level trace |
| PUT | `/admin/payment-destinations/{sellerId}/cod` | `AdminSellerPaymentController.updateCod` | Pending method-level trace |
| PUT | `/admin/payment-destinations/{sellerId}/activation` | `AdminSellerPaymentController.setActivation` | Pending method-level trace |
| POST | `/admin/payment-destinations/{sellerId}/review` | `AdminSellerPaymentController.review` | Pending method-level trace |
| POST | `/auth/send-otp` | `AuthController.sendOtp` | Pending method-level trace |
| POST | `/auth/registration-check` | `AuthController.registrationCheck` | Pending method-level trace |
| GET | `/auth/csrf` | `AuthController.csrfBootstrap` | Pending method-level trace |
| POST | `/auth/verify-otp` | `AuthController.verifyOtp` | Pending method-level trace |
| POST | `/auth/refresh` | `AuthController.refreshSession` | Pending method-level trace |
| POST | `/auth/portal-handoff` | `AuthController.createPortalHandoff` | Pending method-level trace |
| POST | `/auth/portal-handoff/redeem` | `AuthController.redeemPortalHandoff` | Pending method-level trace |
| GET | `/auth/me/roles` | `AuthController.registeredRoles` | Pending method-level trace |
| GET | `/auth/onboarding-status` | `AuthController.onboardingStatus` | Pending method-level trace |
| GET | `/auth/me` | `AuthController.currentUser` | Pending method-level trace |
| PUT | `/auth/me` | `AuthController.updateCurrentUser` | Pending method-level trace |
| GET | `/auth/me/addresses` | `AuthController.getAddresses` | Pending method-level trace |
| POST | `/auth/me/addresses` | `AuthController.createAddress` | Pending method-level trace |
| PUT | `/auth/me/addresses/{addressId}` | `AuthController.updateAddress` | Pending method-level trace |
| PUT | `/auth/me/addresses/{addressId}/default` | `AuthController.setDefaultAddress` | Pending method-level trace |
| POST | `/auth/logout` | `AuthController.logout` | Pending method-level trace |
| GET | `/buyers/delivery-estimate` | `BuyerController.getBuyerDeliveryEstimate` | Pending method-level trace |
| GET | `/buyers/products/search` | `BuyerController.searchProducts` | Pending method-level trace |
| POST | `/buyers/orders` | `BuyerController.placeOrder` | Pending method-level trace |
| POST | `/buyers/orders/checkout` | `BuyerController.placeMultiSellerOrder` | Pending method-level trace |
| POST | `/buyers/orders/{orderId}/cancel` | `BuyerController.cancelOrder` | Pending method-level trace |
| POST | `/buyers/orders/{orderId}/confirm-pickup` | `BuyerController.confirmStorePickup` | Pending method-level trace |
| GET | `/buyers/me/orders` | `BuyerController.myOrders` | Pending method-level trace |
| GET | `/buyers/orders/{orderId}/item-adjustments` | `BuyerController.itemAdjustments` | Pending method-level trace |
| POST | `/buyers/order-adjustments/{batchId}/refund-destination` | `BuyerController.submitRefundDestination` | Pending method-level trace |
| GET | `/buyers/orders/{orderId}/track` | `BuyerController.trackOrder` | Pending method-level trace |
| GET | `/buyers/orders/sellers/{sellerId}/payment-options` | `BuyerPaymentController.paymentOptions` | Pending method-level trace |
| GET | `/buyers/orders/checkout-groups/{checkoutGroupId}/payments` | `BuyerPaymentController.groupPayments` | Pending method-level trace |
| GET | `/buyers/orders/{orderId}/payment` | `BuyerPaymentController.payment` | Pending method-level trace |
| POST | `/buyers/orders/{orderId}/payment/utr` | `BuyerPaymentController.submitUtr` | Pending method-level trace |
| POST | `/buyers/orders/{orderId}/payment/refund` | `BuyerPaymentController.requestRefund` | Pending method-level trace |
| GET | `/buyers/orders/issues` | `BuyerPaymentController.issues` | Pending method-level trace |
| POST | `/buyers/orders/{orderId}/issues` | `BuyerPaymentController.issue` | Pending method-level trace |
| GET | `/daily-help/services` | `DailyHelpController.services` | Pending method-level trace |
| POST | `/daily-help/bookings` | `DailyHelpController.createBooking` | Pending method-level trace |
| GET | `/daily-help/availability` | `DailyHelpController.availability` | Pending method-level trace |
| POST | `/daily-help/professionals/register` | `DailyHelpController.registerProfessional` | Pending method-level trace |
| GET | `/daily-help/professionals/by-phone/{phone}` | `DailyHelpController.professionalByPhone` | Pending method-level trace |
| POST | `/daily-help/professionals/{professionalId}/availability` | `DailyHelpController.availability` | Pending method-level trace |
| GET | `/daily-help/professionals/{professionalId}/slots` | `DailyHelpController.professionalSlots` | Pending method-level trace |
| POST | `/daily-help/professionals/{professionalId}/slots` | `DailyHelpController.createProfessionalSlot` | Pending method-level trace |
| DELETE | `/daily-help/professionals/{professionalId}/slots/{slotId}` | `DailyHelpController.cancelProfessionalSlot` | Pending method-level trace |
| GET | `/daily-help/professionals/{professionalId}/jobs/available` | `DailyHelpController.availableJobs` | Pending method-level trace |
| POST | `/daily-help/professionals/{professionalId}/jobs/{bookingId}/accept` | `DailyHelpController.acceptJob` | Pending method-level trace |
| GET | `/daily-help/professionals/{professionalId}/jobs` | `DailyHelpController.professionalJobs` | Pending method-level trace |
| GET | `/daily-help/professionals/{professionalId}/earnings` | `DailyHelpController.earnings` | Pending method-level trace |
| GET | `/daily-help/bookings` | `DailyHelpController.getBuyerBookings` | Pending method-level trace |
| GET | `/daily-help/bookings/latest` | `DailyHelpController.getLatestBooking` | Pending method-level trace |
| POST | `/daily-help/bookings/{bookingId}/cancel` | `DailyHelpController.cancelBuyerBooking` | Pending method-level trace |
| GET | `/daily-help/bookings/{bookingId}` | `DailyHelpController.getBooking` | Pending method-level trace |
| POST | `/daily-help/bookings/{bookingId}/status` | `DailyHelpController.updateStatus` | Pending method-level trace |
| POST | `/daily-help/bookings/{bookingId}/start` | `DailyHelpController.startBooking` | Pending method-level trace |
| POST | `/daily-help/bookings/{bookingId}/complete` | `DailyHelpController.completeBooking` | Pending method-level trace |
| GET | `/delivery/me` | `DeliveryController.currentAgent` | Pending method-level trace |
| PUT | `/delivery/me/availability` | `DeliveryController.updateAvailability` | Pending method-level trace |
| GET | `/delivery/jobs/available` | `DeliveryController.getAvailableJobs` | Pending method-level trace |
| GET | `/delivery/route` | `DeliveryController.getCurrentRoute` | Pending method-level trace |
| GET | `/delivery/jobs/mine` | `DeliveryController.getMyAssignedJobs` | Pending method-level trace |
| POST | `/delivery/jobs/{orderId}/claim` | `DeliveryController.claimJob` | Pending method-level trace |
| POST | `/delivery/jobs/checkout/{checkoutGroupId}/claim` | `DeliveryController.claimCheckoutGroup` | Pending method-level trace |
| POST | `/delivery/jobs/{orderId}/confirm-pickup` | `DeliveryController.confirmSellerPickup` | Pending method-level trace |
| POST | `/delivery/jobs/{orderId}/resend-otp` | `DeliveryController.resendDeliveryOtp` | Pending method-level trace |
| POST | `/delivery/jobs/{orderId}/verify-otp` | `DeliveryController.verifyDeliveryOtp` | Pending method-level trace |
| POST | `/tracking/delivery/{agentId}/location` | `DeliveryTrackingController.updateDeliveryLocation` | Pending method-level trace |
| GET | `/tracking/orders/{orderId}` | `DeliveryTrackingController.getOrderTracking` | Pending method-level trace |
| POST | `/e2e/auth/token` | `E2eAuthController.issueToken` | Pending method-level trace |
| POST | `/e2e/fixtures/prepare/{runId}` | `E2eFixtureController.prepare` | Pending method-level trace |
| POST | `/e2e/fixtures/portal-handoff-expiry-cleanup/{runId}` | `E2eFixtureController.cleanupExpiredPortalHandoffs` | Pending method-level trace |
| POST | `/e2e/fixtures/rate-limit-probe/{runId}` | `E2eFixtureController.verifyRateLimit` | Pending method-level trace |
| GET | `/e2e/otp/ready` | `E2eOtpController.ready` | Pending method-level trace |
| GET | `/e2e/otp/latest` | `E2eOtpController.latest` | Pending method-level trace |
| POST | `/e2e/cleanup/{runId}` | `E2eRunCleanupController.cleanup` | Pending method-level trace |
| GET | `/health/live` | `HealthController.checkLiveness` | Pending method-level trace |
| GET | `/health` | `HealthController.checkHealth` | Pending method-level trace |
| GET | `/health/ready` | `HealthController.checkHealth` | Pending method-level trace |
| GET | `/negotiations` | `NegotiationChatController.list` | Pending method-level trace |
| POST | `/negotiations` | `NegotiationChatController.open` | Pending method-level trace |
| GET | `/negotiations/notifications` | `NegotiationChatController.notifications` | Pending method-level trace |
| POST | `/negotiations/notifications/{notificationId}/read` | `NegotiationChatController.markNotificationRead` | Pending method-level trace |
| POST | `/negotiations/{chatId}/messages` | `NegotiationChatController.send` | Pending method-level trace |
| POST | `/negotiations/{chatId}/offers/{offerId}/respond` | `NegotiationChatController.respond` | Pending method-level trace |
| GET | `/buyers/orders/{orderId}/financial-summary` | `OrderFinancialReadController.buyerFinancialSummary` | Pending method-level trace |
| GET | `/sellers/me/orders/{orderId}/financial-summary` | `OrderFinancialReadController.sellerFinancialSummary` | Pending method-level trace |
| GET | `/privacy/notice-metadata` | `PrivacyComplianceController.noticeMetadata` | Pending method-level trace |
| POST | `/me/privacy/notice-acknowledgement` | `PrivacyComplianceController.acknowledge` | Pending method-level trace |
| POST | `/me/privacy/requests` | `PrivacyComplianceController.createRequest` | Pending method-level trace |
| GET | `/me/privacy/requests` | `PrivacyComplianceController.mine` | Pending method-level trace |
| GET | `/admin/privacy/requests` | `PrivacyComplianceController.queue` | Pending method-level trace |
| PUT | `/admin/privacy/requests/{id}` | `PrivacyComplianceController.update` | Pending method-level trace |
| GET | `/admin/compliance/requirements` | `PrivacyComplianceController.config` | Pending method-level trace |
| PUT | `/admin/compliance/requirements` | `PrivacyComplianceController.configure` | Pending method-level trace |
| POST | `/analytics/search` | `SearchAnalyticsController.recordSearch` | Pending method-level trace |
| POST | `/seller-applications/self` | `SellerApplicationController.createOrResumeSelf` | Pending method-level trace |
| GET | `/admin/seller-applications` | `SellerApplicationController.list` | Pending method-level trace |
| POST | `/admin/seller-applications` | `SellerApplicationController.create` | Pending method-level trace |
| GET | `/admin/seller-applications/{id}` | `SellerApplicationController.get` | Pending method-level trace |
| PUT | `/admin/seller-applications/{id}` | `SellerApplicationController.update` | Pending method-level trace |
| PUT | `/seller-applications/{id}` | `SellerApplicationController.sellerUpdate` | Pending method-level trace |
| GET | `/seller-applications/{id}` | `SellerApplicationController.sellerStatus` | Pending method-level trace |
| POST | `/admin/seller-applications/{id}/documents` | `SellerApplicationController.adminUpload` | Pending method-level trace |
| POST | `/seller-applications/{id}/documents` | `SellerApplicationController.sellerUpload` | Pending method-level trace |
| GET | `/admin/seller-applications/{id}/documents` | `SellerApplicationController.documents` | Pending method-level trace |
| GET | `/seller-applications/{id}/documents` | `SellerApplicationController.sellerDocuments` | Pending method-level trace |
| POST | `/admin/seller-applications/{id}/submit` | `SellerApplicationController.submit` | Pending method-level trace |
| POST | `/seller-applications/{id}/submit` | `SellerApplicationController.sellerSubmit` | Pending method-level trace |
| PATCH | `/admin/seller-applications/{id}/status` | `SellerApplicationController.status` | Pending method-level trace |
| GET | `/admin/seller-applications/{id}/audit` | `SellerApplicationReviewController.audit` | Pending method-level trace |
| PATCH | `/admin/seller-applications/{id}/assignment` | `SellerApplicationReviewController.assign` | Pending method-level trace |
| PATCH | `/admin/seller-applications/{id}/documents/{documentId}/review` | `SellerApplicationReviewController.reviewDocument` | Pending method-level trace |
| GET | `/admin/seller-applications/{id}/documents/{documentId}/download` | `SellerApplicationReviewController.download` | Pending method-level trace |
| GET | `/sellers/me/billing/payment-instructions` | `SellerBillingCompletionController.sellerInstructions` | Pending method-level trace |
| PUT | `/admin/seller-billing/payment-instructions` | `SellerBillingCompletionController.saveInstructions` | Pending method-level trace |
| POST | `/sellers/me/prepaid-topups/{topupId}/proof` | `SellerBillingCompletionController.uploadProof` | Pending method-level trace |
| POST | `/admin/seller-billing/topups/{topupId}/request-info` | `SellerBillingCompletionController.requestInfo` | Pending method-level trace |
| POST | `/sellers/me/prepaid-topups/{topupId}/resubmit` | `SellerBillingCompletionController.resubmit` | Pending method-level trace |
| POST | `/admin/seller-billing/sellers/{sellerId}/adjustments` | `SellerBillingCompletionController.adjustment` | Pending method-level trace |
| POST | `/admin/seller-billing/invoices/{invoiceId}/credit-notes` | `SellerBillingCompletionController.creditNote` | Pending method-level trace |
| GET | `/sellers/me/billing` | `SellerBillingController.sellerBilling` | Pending method-level trace |
| POST | `/sellers/me/prepaid-topups` | `SellerBillingController.submitTopup` | Pending method-level trace |
| GET | `/admin/seller-billing/topups` | `SellerBillingController.adminTopups` | Pending method-level trace |
| POST | `/admin/seller-billing/topups/{topupId}/decision` | `SellerBillingController.decideTopup` | Pending method-level trace |
| GET | `/sellers/me/billing/invoices` | `SellerBillingController.sellerInvoices` | Pending method-level trace |
| GET | `/sellers/me/billing/invoices/{invoiceId}` | `SellerBillingController.sellerInvoiceDetail` | Pending method-level trace |
| GET | `/sellers/me/billing/invoices/{invoiceId}/pdf` | `SellerBillingController.downloadInvoicePdf` | Pending method-level trace |
| POST | `/admin/seller-billing/invoices/generate` | `SellerBillingController.generateInvoices` | Pending method-level trace |
| PUT | `/admin/seller-billing/sellers/{sellerId}/platform-fee` | `SellerBillingController.configurePlatformFee` | Pending method-level trace |
| POST | `/sellers/me/purchase-invoices` | `SellerBusinessController.uploadInvoice` | Pending method-level trace |
| GET | `/sellers/me/purchase-invoices` | `SellerBusinessController.listInvoices` | Pending method-level trace |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/retry-ocr` | `SellerBusinessController.retryInvoiceOcr` | Pending method-level trace |
| GET | `/sellers/me/purchase-invoices/{invoiceId}` | `SellerBusinessController.getInvoice` | Pending method-level trace |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/items` | `SellerBusinessController.addManualItem` | Pending method-level trace |
| PUT | `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}` | `SellerBusinessController.reviewItem` | Pending method-level trace |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}/skip` | `SellerBusinessController.skipItem` | Pending method-level trace |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/post-to-inventory` | `SellerBusinessController.postToInventory` | Pending method-level trace |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/complete-review` | `SellerBusinessController.completeReview` | Pending method-level trace |
| GET | `/sellers/me/commercial-terms` | `SellerBusinessController.commercialTerms` | Pending method-level trace |
| GET | `/sellers/me/subscription-invoices` | `SellerBusinessController.subscriptionInvoices` | Pending method-level trace |
| GET | `/sellers/me/commission-ledger` | `SellerBusinessController.commissionLedger` | Pending method-level trace |
| GET | `/sellers/me` | `SellerController.getCurrentSeller` | Pending method-level trace |
| PUT | `/sellers/me/address` | `SellerController.updateMyAddress` | Pending method-level trace |
| PUT | `/sellers/me/availability` | `SellerController.updateStoreAvailability` | Pending method-level trace |
| GET | `/sellers/me/products` | `SellerController.getMyProducts` | Pending method-level trace |
| POST | `/sellers/me/products` | `SellerController.addMyProduct` | Pending method-level trace |
| PUT | `/sellers/me/products/{productId}` | `SellerController.updateMyProduct` | Pending method-level trace |
| DELETE | `/sellers/me/products/{productId}` | `SellerController.deleteMyProduct` | Pending method-level trace |
| GET | `/sellers/me/orders` | `SellerController.getMyOrders` | Pending method-level trace |
| GET | `/sellers/me/order-adjustments` | `SellerController.getMyOrderAdjustments` | Pending method-level trace |
| POST | `/sellers/me/orders/{orderId}/unavailable-items` | `SellerController.markOrderItemsUnavailable` | Pending method-level trace |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/destination` | `SellerController.revealOrderRefundDestination` | Pending method-level trace |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/start` | `SellerController.startExternalOrderRefund` | Pending method-level trace |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/complete` | `SellerController.completeExternalOrderRefund` | Pending method-level trace |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/failed` | `SellerController.failExternalOrderRefund` | Pending method-level trace |
| POST | `/sellers/me/orders/{orderId}/status` | `SellerController.updateMyOrderStatus` | Pending method-level trace |
| GET | `/sellers/me/discounts` | `SellerController.getMyDiscounts` | Pending method-level trace |
| POST | `/sellers/me/discounts` | `SellerController.addMyDiscount` | Pending method-level trace |
| DELETE | `/sellers/me/discounts/{ruleId}` | `SellerController.deleteMyDiscount` | Pending method-level trace |
| GET | `/admin/seller-credit/sellers/{sellerId}` | `SellerCreditPolicyController.getSellerPolicy` | Pending method-level trace |
| PUT | `/admin/seller-credit/sellers/{sellerId}` | `SellerCreditPolicyController.updateSellerPolicy` | Pending method-level trace |
| PUT | `/admin/seller-credit/enforcement` | `SellerCreditPolicyController.updateEnforcement` | Pending method-level trace |
| GET | `/sellers/me/credit-notices` | `SellerCreditPolicyController.sellerNotices` | Pending method-level trace |
| POST | `/sellers/me/credit-notices/{noticeId}/read` | `SellerCreditPolicyController.markNoticeRead` | Pending method-level trace |
| POST | `/sellers/me/documents` | `SellerDocumentController.upload` | Pending method-level trace |
| GET | `/sellers/me/documents` | `SellerDocumentController.mine` | Pending method-level trace |
| GET | `/admin/sellers/{sellerId}/documents` | `SellerDocumentController.adminList` | Pending method-level trace |
| GET | `/admin/sellers/{sellerId}/documents/{documentId}` | `SellerDocumentController.download` | Pending method-level trace |
| POST | `/admin/sellers/{sellerId}/documents/{documentId}/scan` | `SellerDocumentController.rescan` | Pending method-level trace |
| POST | `/admin/sellers/{sellerId}/documents/{documentId}/verification` | `SellerDocumentController.verify` | Pending method-level trace |
| POST | `/seller-registration/leads` | `SellerOnboardingLeadController.start` | Pending method-level trace |
| POST | `/seller-registration/leads/{leadId}/send-contact-otps` | `SellerOnboardingLeadController.sendContactOtps` | Pending method-level trace |
| POST | `/seller-registration/leads/{leadId}/verify-contact` | `SellerOnboardingLeadController.verifyContact` | Pending method-level trace |
| POST | `/seller-registration/leads/{leadId}/callback` | `SellerOnboardingLeadController.callback` | Pending method-level trace |
| GET | `/sellers/me/payment-destination` | `SellerPaymentController.destination` | Pending method-level trace |
| PUT | `/sellers/me/payment-destination` | `SellerPaymentController.saveDestination` | Pending method-level trace |
| GET | `/sellers/me/complaints` | `SellerPaymentController.complaints` | Pending method-level trace |
| GET | `/sellers/me/complaints/summary` | `SellerPaymentController.complaintSummary` | Pending method-level trace |
| POST | `/sellers/me/complaints/{issueId}/response` | `SellerPaymentController.respondToComplaint` | Pending method-level trace |
| GET | `/sellers/me/payments` | `SellerPaymentController.payments` | Pending method-level trace |
| POST | `/sellers/me/payments/{paymentId}/decision` | `SellerPaymentController.decide` | Pending method-level trace |
| POST | `/sellers/me/payments/{paymentId}/refund` | `SellerPaymentController.refund` | Pending method-level trace |
| GET | `/sellers/me/draft` | `SellerRegistrationDraftController.get` | Pending method-level trace |
| PUT | `/sellers/me/draft` | `SellerRegistrationDraftController.save` | Pending method-level trace |
| DELETE | `/sellers/me/draft` | `SellerRegistrationDraftController.delete` | Pending method-level trace |
| GET | `/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.publicSettings` | Pending method-level trace |
| GET | `/registration/otp-settings` | `SellerRegistrationOtpConfigController.publicSettings` | Pending method-level trace |
| GET | `/admin/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.adminSettings` | Pending method-level trace |
| GET | `/admin/seller-registration/otp-settings/history` | `SellerRegistrationOtpConfigController.adminHistory` | Pending method-level trace |
| PUT | `/admin/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.update` | Pending method-level trace |
| POST | `/buyers/orders/{orderId}/returns` | `SellerReturnController.request` | Pending method-level trace |
| GET | `/buyers/orders/{orderId}/return-eligibility` | `SellerReturnController.returnEligibility` | Pending method-level trace |
| GET | `/buyers/me/returns` | `SellerReturnController.buyerReturns` | Pending method-level trace |
| GET | `/sellers/me/returns` | `SellerReturnController.sellerReturns` | Pending method-level trace |
| POST | `/sellers/me/returns/{returnId}/decision` | `SellerReturnController.decision` | Pending method-level trace |
| POST | `/sellers/me/returns/{returnId}/receipt` | `SellerReturnController.receipt` | Pending method-level trace |
| POST | `/sellers/me/returns/{returnId}/refund` | `SellerReturnController.refund` | Pending method-level trace |
| GET | `/delivery/returns/available` | `SellerReturnController.available` | Pending method-level trace |
| GET | `/delivery/returns/mine` | `SellerReturnController.assigned` | Pending method-level trace |
| POST | `/delivery/returns/{returnId}/claim` | `SellerReturnController.claim` | Pending method-level trace |
| POST | `/delivery/returns/{returnId}/pickup` | `SellerReturnController.pickup` | Pending method-level trace |
| POST | `/delivery/returns/{returnId}/handover` | `SellerReturnController.handover` | Pending method-level trace |
| GET | `/seller-service-area` | `SellerServiceAreaController.getConfiguration` | Pending method-level trace |
| PUT | `/seller-service-area` | `SellerServiceAreaController.updateConfiguration` | Pending method-level trace |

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
| `HealthController` | 3 | catalogApi (health probe) | Public, read-only liveness/readiness probes | HealthControllerTest | scripts/production-smoke.mjs; deployment health/readiness procedure | KEEP — no removal proposed without method-level negative proof |
| `E2eAuthController` | 1 | No browser domain API; E2E-only | Outer `/e2e/**` matcher is permitAll; controller must validate staging/shared run token | No controller-specific test found; E2E-only endpoint must retain run-token guard | e2e/login.spec.ts; staging role-fixture workflows | KEEP — no removal proposed without method-level negative proof |
| `E2eFixtureController` | 3 | No browser domain API; E2E-only | Outer `/e2e/**` matcher is permitAll; controller must validate staging/shared run token | E2eFixtureServiceTest | e2e-login.yml; phase1-staging-transactional-e2e.yml; oracle-staging transaction workflows | KEEP — no removal proposed without method-level negative proof |
| `E2eOtpController` | 2 | No browser domain API; E2E-only | Outer `/e2e/**` matcher is permitAll; controller must validate staging/shared run token | E2eOtpControllerTest; E2eOtpCaptureServiceTest | e2e/login.spec.ts; staging OTP capture | KEEP — no removal proposed without method-level negative proof |
| `E2eRunCleanupController` | 1 | No browser domain API; E2E-only | Outer `/e2e/**` matcher is permitAll; controller must validate staging/shared run token | E2eRunCleanupServiceTest | e2e-login.yml; run-scoped cleanup workflows | KEEP — no removal proposed without method-level negative proof |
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
| `OrderFinancialReadController` | 2 | buyerOrdersApi; sellerApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | OrderFinancialReadServiceTest | buyerRevenueUx.test.ts; sellerBilling.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `PrivacyComplianceController` | 8 | No direct domain API module path located; backend contract retained | Public notice metadata; user-scoped session for self requests; ROLE_ADMIN for queue/config | No controller-specific test found; retained and flagged for coverage | No browser E2E located; retain legal/privacy API and flag coverage | KEEP — no removal proposed without method-level negative proof |
| `SearchAnalyticsController` | 1 | catalogApi; adminApi | Public search event endpoint; must not expose user/private data | SearchAnalyticsControllerTest | buyerSearch.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerApplicationController` | 14 | sellerOnboardingApi | Seller-session self-service; application-token continuation; admin review paths require ROLE_ADMIN | SellerOnboardingLeadServiceTest; no controller-specific test found | sellerRegistrationValidation.test.ts | KEEP — no removal proposed without method-level negative proof |
| `SellerApplicationReviewController` | 4 | adminApi (admin review) | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | No controller-specific test found; retained and flagged for coverage | No dedicated browser E2E located; retain admin review | KEEP — no removal proposed without method-level negative proof |
| `SellerBillingCompletionController` | 7 | sellerApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerBillingInvoiceServiceTest; SellerBillingDebitNoteServiceTest; no controller-specific test found | sellerBillingCompletion.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerBillingController` | 9 | sellerApi; adminApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerBillingInvoiceServiceTest; SellerBillingDebitNoteServiceTest; SellerBillingCreditNoteTest | sellerBilling.test.mjs; sellerBillingUx.test.ts | KEEP — no removal proposed without method-level negative proof |
| `SellerBusinessController` | 12 | sellerPurchaseInvoiceApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerInvoiceOcrServiceTest; SellerInvoiceLineParserTest | sellerBusinessManagement.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerController` | 18 | sellerApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerControllerAuthorizationTest; SellerServiceTest | sellerPortalOperations.test.mjs; sellerProduct.test.ts | KEEP — no removal proposed without method-level negative proof |
| `SellerCreditPolicyController` | 5 | sellerApi; adminApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerCreditPolicyServiceTest | sellerCreditPolicyUi.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerDocumentController` | 6 | sellerApi; adminApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerDocumentControllerTest; ClamAvMalwareScannerTest | sellerBusinessManagement.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerOnboardingLeadController` | 4 | sellerOnboardingApi | Public lead/contact-OTP entry points; preserve OTP, abuse and callback controls | SellerOnboardingLeadControllerTest; SellerOnboardingLeadServiceTest | sellerRegistrationValidation.test.ts | KEEP — no removal proposed without method-level negative proof |
| `SellerPaymentController` | 8 | sellerPaymentsApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerDirectPaymentServiceTest; no controller-specific test found | sellerBilling.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerRegistrationDraftController` | 3 | sellerApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerRegistrationDraftControllerSecurityTest; SellerRegistrationDraftServiceTest | sellerRegistrationValidation.test.ts | KEEP — no removal proposed without method-level negative proof |
| `SellerRegistrationOtpConfigController` | 5 | authApi; adminApi | Public GET settings; admin GET/PUT routes require ROLE_ADMIN | SellerRegistrationOtpConfigControllerSecurityTest; SellerRegistrationOtpConfigControllerTest; SellerRegistrationOtpConfigServiceTest | sellerRegistrationValidation.test.ts | KEEP — no removal proposed without method-level negative proof |
| `SellerReturnController` | 12 | buyerReturnsApi; sellerReturnsApi; deliveryReturnsApi | Authenticated session by default; role and record ownership must be enforced by handler/service for each operation | SellerReturnServiceTest; SellerReturnServiceOwnershipTest; SellerReturnServiceRefundGuardTest | sellerReturnLifecycleIsolation.test.mjs | KEEP — no removal proposed without method-level negative proof |
| `SellerServiceAreaController` | 2 | adminApi (service-area config) | Public GET service area; PUT explicitly requires ROLE_ADMIN | No controller-specific test found; retained and flagged for coverage | checkoutDeliveryLocation.test.ts; savedAddress.test.ts | KEEP — no removal proposed without method-level negative proof |

### Crosswalk interpretation and follow-up

- The 18 domain API modules were scanned for literal/template path references. Module names above identify the domain owner or operational caller family; the CI lexical path report is a candidate map, not an AST call graph or proof of method/verb alignment.
- Security boundaries are summarized from `SecurityConfig` and controller/service behavior. The outer `/admin/**` matcher, public allowlists, application-token paths and E2E run-token guards must not be generalized across methods in the same controller.
- Backend and browser test filenames are coverage evidence at file/workflow level only. Tests marked absent remain gaps; they are not silently treated as passed coverage.
- `HealthController.checkHealth` exposes both `/health` and `/health/ready`; `catalogApi.checkHealth` calls `/health`. `checkLiveness` exposes `/health/live`. Keep all three mappings because hosting probes and application health reads use them.
- `PrivacyComplianceController`, seller application review and several seller-finance controllers have no controller-named tests in the current backend tree. Their routes remain KEEP; add direct authorization/contract tests before any future route removal.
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


## Manifest synchronization change

- The 289 source operations are persisted in section 2B from the CI-generated route summary at source SHA `a077f30bb8d799a60910919097eab6753bcb9de5`.
- `scripts/cleanup-inventory-audit.mjs` now compares each persisted method/path/handler row with the current parsed source order and fails on missing, extra, reordered or changed rows.
- `tests/cleanupInventoryAudit.test.mjs` asserts 289 unique method/path rows.
- Independent source inspection parsed all 41 controller files and confirmed 287 mapping declarations, 289 expanded operations, zero unresolved handler names and no method-level `@RequestMapping`. The persisted-manifest comparison and regression test are newer changes and still require exact-head CI evidence.

## 8. C1 completion work still open

1. Enumerate every source controller and parse every route annotation with its class prefix.
2. Reconcile each expanded route against all frontend clients, backend tests, E2E, scripts, OpenAPI and scheduled jobs.
3. Inspect `SecurityConfig`, controller authorization and service ownership checks for every route.
4. Reconcile documented and generated OpenAPI operations; record drift.
5. Confirm all diagnostics and health dependencies with source references; request owner decisions only where removal is proposed.
6. Validate the parser against all 41 production controllers, including path arrays, empty method paths and class-level prefixes; exact-head CI must pass after the retired direct seller route is removed.
7. Update `docs/API.md` and this inventory in the same PR as every route change.
