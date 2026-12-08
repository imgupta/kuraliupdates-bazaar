# C2 operation-level API contract matrix

**Source:** `docs/CLEANUP-ENDPOINT-INVENTORY.md` generated controller method/path manifest.  
**Baseline:** 289 expanded method/path operations across 41 production controllers.  
**Purpose:** Track the remaining C2 work per operation. The C1 controller-level crosswalk is not sufficient evidence for route-specific callers, permissions, ownership, DTOs, validation or tests.

## Evidence rules

- A row is not complete until every evidence column is backed by the actual controller/security configuration, frontend or operational caller, request/response DTO/serializer, backend test, browser E2E/workflow and API/OpenAPI source.
- `PENDING` means no operation-specific evidence has been reconciled in this matrix; it does not mean the route is unused or unsecured.
- “Service boundary extracted” records only the controller-to-service refactor. It does **not** imply that the route's complete contract/caller/security/test/OpenAPI crosswalk is done.
- Preserve protected security, ownership, transaction, idempotency and financial invariants. Do not consolidate a route based on similar naming alone.
- Update the source manifest and this matrix together whenever a controller mapping changes.

## Operation matrix

| Method | Full path | Controller handler | Consumer/caller evidence | Auth/role/permission | Resource ownership | Request/response contract | Validation evidence | Backend test evidence | Browser E2E/workflow evidence | C2 implementation status |
|---|---|---|---|---|---|---|---|---|---|---|
| GET | `/admin/buyers` | `AdminController.getBuyers` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/sellers` | `AdminController.getAllSellers` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| PATCH | `/admin/sellers/{sellerId}` | `AdminController.updateSellerProfile` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/delivery` | `AdminController.getAllDeliveryAgents` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/analytics/demand-trends` | `AdminController.getDemandAnalytics` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/analytics/search-trends` | `AdminController.getSearchTrends` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/sellers/pending` | `AdminController.getPendingSellers` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/sellers/{sellerId}/approve` | `AdminController.approveSeller` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/sellers/{sellerId}/reject` | `AdminController.rejectSeller` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/delivery/pending` | `AdminController.getPendingDeliveryAgents` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/delivery/{agentId}/approve` | `AdminController.approveDeliveryAgent` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/delivery/{agentId}/reject` | `AdminController.rejectDeliveryAgent` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/daily-help/helpers` | `AdminController.getDailyHelpHelpers` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/daily-help/helpers/{professionalId}/verification` | `AdminController.updateDailyHelpProfessionalVerification` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/daily-help/helpers/{professionalId}/availability` | `AdminController.updateDailyHelpProfessionalAvailability` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/daily-help/configuration` | `AdminController.getDailyHelpConfiguration` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| PUT | `/admin/daily-help/configuration` | `AdminController.updateDailyHelpConfiguration` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/returns/policies` | `AdminController.getReturnPolicies` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/returns/policies` | `AdminController.updateReturnPolicy` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/daily-help/services` | `AdminController.getDailyHelpServices` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/daily-help/services` | `AdminController.createDailyHelpService` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/daily-help/services/{serviceId}` | `AdminController.updateDailyHelpService` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/accounts` | `AdminController.getAccountDirectory` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| PATCH | `/admin/buyers/{userId}` | `AdminController.updateBuyerDetails` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/accounts/{userId}/status` | `AdminController.updateAccountStatus` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/accounts/{userId}/revoke-sessions` | `AdminController.revokeAccountSessions` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/accounts/{userId}/audit` | `AdminController.getAccountAudit` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/delivery/configuration` | `AdminController.getDeliveryConfiguration` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| PUT | `/admin/delivery/configuration` | `AdminController.updateDeliveryConfiguration` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/sellers/{sellerId}/location` | `AdminController.verifySellerLocation` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/diagnostics` | `AdminDiagnosticsController.getDiagnostics` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/financial-configuration` | `AdminFinancialConfigurationController.list` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/financial-configuration/delivery-commission` | `AdminFinancialConfigurationController.configureDeliveryCommission` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/financial-configuration/seller-tax-profiles` | `AdminFinancialConfigurationController.createSellerTaxProfile` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/financial-configuration/tax-rules` | `AdminFinancialConfigurationController.createTaxRule` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/financial-configuration/buyer-platform-fee-rules` | `AdminFinancialConfigurationController.createBuyerFeeRule` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/financial-configuration/ku-tax-profiles` | `AdminFinancialConfigurationController.createKuTaxProfile` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/financial-configuration/delivery-classifications` | `AdminFinancialConfigurationController.createDeliveryClassification` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/financial-configuration/{configurationType}/{configurationId}/decision` | `AdminFinancialConfigurationController.decide` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/mfa/status` | `AdminMfaController.status` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/mfa/enroll` | `AdminMfaController.beginEnrollment` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/mfa/confirm` | `AdminMfaController.confirmEnrollment` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/mfa/verify` | `AdminMfaController.verifyStepUp` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/orders` | `AdminOrderController.list` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| PATCH | `/admin/orders/{orderId}` | `AdminOrderController.updateDetails` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/orders/{orderId}/cancel` | `AdminOrderController.cancel` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/orders/{orderId}/items` | `AdminOrderController.updateItems` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/orders/{orderId}/history` | `AdminOrderController.history` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/orders/{orderId}/notes` | `AdminOrderController.notes` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/orders/{orderId}/notes` | `AdminOrderController.addNote` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| GET | `/admin/orders/{orderId}/refunds` | `AdminOrderController.refunds` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Service boundary extracted; operation-level proof pending |
| POST | `/admin/orders/{orderId}/refunds` | `AdminOrderController.requestRefund` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/orders/{orderId}/refunds/{refundId}/processed` | `AdminOrderController.markRefundProcessed` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-billing/invoices/{invoiceId}/debit-notes` | `AdminSellerBillingDebitNoteController.issue` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-billing/topups/{topupId}/proofs` | `AdminSellerBillingProofController.listProofs` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-billing/topups/{topupId}/proofs/{proofId}` | `AdminSellerBillingProofController.downloadProof` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/sellers/{sellerId}/commercial-terms` | `AdminSellerCommercialController.updateTerms` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/sellers/subscription-invoices/generate` | `AdminSellerCommercialController.generateSubscriptionInvoices` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/sellers/subscription-invoices` | `AdminSellerCommercialController.subscriptionInvoices` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/sellers/{sellerId}/subscription-invoices/{invoiceId}/record-payment` | `AdminSellerCommercialController.recordSubscriptionPayment` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-financial-reconciliation/sellers` | `AdminSellerFinancialReconciliationController.sellers` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders` | `AdminSellerFinancialReconciliationController.orders` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/summary` | `AdminSellerFinancialReconciliationController.summary` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/issues` | `AdminSellerFinancialReconciliationController.issues` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders/{orderId}` | `AdminSellerFinancialReconciliationController.orderDetail` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-billing/sellers/{sellerId}/invoices/preview` | `AdminSellerFinancialReconciliationController.preview` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-billing/sellers/{sellerId}/invoices` | `AdminSellerFinancialReconciliationController.generate` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-billing/invoices/{invoiceId}/pdf` | `AdminSellerFinancialReconciliationController.invoicePdf` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-billing/invoices/{invoiceId}/email-status` | `AdminSellerFinancialReconciliationController.emailStatus` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-financial-reports/summary` | `AdminSellerFinancialReportsController.summary` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-leads` | `AdminSellerOnboardingController.list` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-leads/assignees` | `AdminSellerOnboardingController.assignees` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-leads/summary` | `AdminSellerOnboardingController.summary` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-leads/{leadId}/activity` | `AdminSellerOnboardingController.activity` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-leads/{leadId}/resend-contact-otps` | `AdminSellerOnboardingController.resendContactOtps` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PATCH | `/admin/seller-leads/{leadId}` | `AdminSellerOnboardingController.update` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-leads/{leadId}/notes` | `AdminSellerOnboardingController.notes` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-leads/{leadId}/notes` | `AdminSellerOnboardingController.addNote` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/payment-destinations` | `AdminSellerPaymentController.list` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/payment-destinations/order-issues` | `AdminSellerPaymentController.orderIssues` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PATCH | `/admin/payment-destinations/order-issues/{issueId}` | `AdminSellerPaymentController.updateIssue` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/payment-destinations/complaint-suspension-policy` | `AdminSellerPaymentController.complaintSuspensionPolicy` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/payment-destinations/complaint-suspension-policy/history` | `AdminSellerPaymentController.complaintSuspensionPolicyHistory` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/payment-destinations/complaint-suspension-policy` | `AdminSellerPaymentController.updateComplaintSuspensionPolicy` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/payment-destinations/cod-settings` | `AdminSellerPaymentController.codSettings` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/payment-destinations/{sellerId}/cod` | `AdminSellerPaymentController.updateCod` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/payment-destinations/{sellerId}/activation` | `AdminSellerPaymentController.setActivation` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/payment-destinations/{sellerId}/review` | `AdminSellerPaymentController.review` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/auth/send-otp` | `AuthController.sendOtp` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/auth/registration-check` | `AuthController.registrationCheck` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/auth/csrf` | `AuthController.csrfBootstrap` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/auth/verify-otp` | `AuthController.verifyOtp` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/auth/refresh` | `AuthController.refreshSession` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/auth/portal-handoff` | `AuthController.createPortalHandoff` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/auth/portal-handoff/redeem` | `AuthController.redeemPortalHandoff` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/auth/me/roles` | `AuthController.registeredRoles` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/auth/onboarding-status` | `AuthController.onboardingStatus` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/auth/me` | `AuthController.currentUser` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/auth/me` | `AuthController.updateCurrentUser` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/auth/me/addresses` | `AuthController.getAddresses` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/auth/me/addresses` | `AuthController.createAddress` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/auth/me/addresses/{addressId}` | `AuthController.updateAddress` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/auth/me/addresses/{addressId}/default` | `AuthController.setDefaultAddress` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/auth/logout` | `AuthController.logout` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/delivery-estimate` | `BuyerController.getBuyerDeliveryEstimate` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/products/search` | `BuyerController.searchProducts` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/buyers/orders` | `BuyerController.placeOrder` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/buyers/orders/checkout` | `BuyerController.placeMultiSellerOrder` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/buyers/orders/{orderId}/cancel` | `BuyerController.cancelOrder` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/buyers/orders/{orderId}/confirm-pickup` | `BuyerController.confirmStorePickup` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/me/orders` | `BuyerController.myOrders` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/orders/{orderId}/item-adjustments` | `BuyerController.itemAdjustments` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/buyers/order-adjustments/{batchId}/refund-destination` | `BuyerController.submitRefundDestination` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/orders/{orderId}/track` | `BuyerController.trackOrder` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/orders/sellers/{sellerId}/payment-options` | `BuyerPaymentController.paymentOptions` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/orders/checkout-groups/{checkoutGroupId}/payments` | `BuyerPaymentController.groupPayments` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/orders/{orderId}/payment` | `BuyerPaymentController.payment` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/buyers/orders/{orderId}/payment/utr` | `BuyerPaymentController.submitUtr` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/buyers/orders/{orderId}/payment/refund` | `BuyerPaymentController.requestRefund` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/orders/issues` | `BuyerPaymentController.issues` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/buyers/orders/{orderId}/issues` | `BuyerPaymentController.issue` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/services` | `DailyHelpController.services` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/daily-help/bookings` | `DailyHelpController.createBooking` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/availability` | `DailyHelpController.availability` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/daily-help/professionals/register` | `DailyHelpController.registerProfessional` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/professionals/by-phone/{phone}` | `DailyHelpController.professionalByPhone` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/daily-help/professionals/{professionalId}/availability` | `DailyHelpController.availability` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/professionals/{professionalId}/slots` | `DailyHelpController.professionalSlots` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/daily-help/professionals/{professionalId}/slots` | `DailyHelpController.createProfessionalSlot` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| DELETE | `/daily-help/professionals/{professionalId}/slots/{slotId}` | `DailyHelpController.cancelProfessionalSlot` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/professionals/{professionalId}/jobs/available` | `DailyHelpController.availableJobs` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/daily-help/professionals/{professionalId}/jobs/{bookingId}/accept` | `DailyHelpController.acceptJob` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/professionals/{professionalId}/jobs` | `DailyHelpController.professionalJobs` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/professionals/{professionalId}/earnings` | `DailyHelpController.earnings` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/bookings` | `DailyHelpController.getBuyerBookings` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/bookings/latest` | `DailyHelpController.getLatestBooking` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/daily-help/bookings/{bookingId}/cancel` | `DailyHelpController.cancelBuyerBooking` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/daily-help/bookings/{bookingId}` | `DailyHelpController.getBooking` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/daily-help/bookings/{bookingId}/status` | `DailyHelpController.updateStatus` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/daily-help/bookings/{bookingId}/start` | `DailyHelpController.startBooking` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/daily-help/bookings/{bookingId}/complete` | `DailyHelpController.completeBooking` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/delivery/me` | `DeliveryController.currentAgent` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/delivery/me/availability` | `DeliveryController.updateAvailability` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/delivery/jobs/available` | `DeliveryController.getAvailableJobs` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/delivery/route` | `DeliveryController.getCurrentRoute` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/delivery/jobs/mine` | `DeliveryController.getMyAssignedJobs` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/delivery/jobs/{orderId}/claim` | `DeliveryController.claimJob` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/delivery/jobs/checkout/{checkoutGroupId}/claim` | `DeliveryController.claimCheckoutGroup` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/delivery/jobs/{orderId}/confirm-pickup` | `DeliveryController.confirmSellerPickup` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/delivery/jobs/{orderId}/resend-otp` | `DeliveryController.resendDeliveryOtp` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/delivery/jobs/{orderId}/verify-otp` | `DeliveryController.verifyDeliveryOtp` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/tracking/delivery/{agentId}/location` | `DeliveryTrackingController.updateDeliveryLocation` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/tracking/orders/{orderId}` | `DeliveryTrackingController.getOrderTracking` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/e2e/auth/token` | `E2eAuthController.issueToken` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/e2e/fixtures/prepare/{runId}` | `E2eFixtureController.prepare` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/e2e/fixtures/portal-handoff-expiry-cleanup/{runId}` | `E2eFixtureController.cleanupExpiredPortalHandoffs` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/e2e/fixtures/rate-limit-probe/{runId}` | `E2eFixtureController.verifyRateLimit` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/e2e/otp/ready` | `E2eOtpController.ready` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/e2e/otp/latest` | `E2eOtpController.latest` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/e2e/cleanup/{runId}` | `E2eRunCleanupController.cleanup` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/health/live` | `HealthController.checkLiveness` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/health` | `HealthController.checkHealth` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/health/ready` | `HealthController.checkHealth` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/negotiations` | `NegotiationChatController.list` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/negotiations` | `NegotiationChatController.open` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/negotiations/notifications` | `NegotiationChatController.notifications` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/negotiations/notifications/{notificationId}/read` | `NegotiationChatController.markNotificationRead` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/negotiations/{chatId}/messages` | `NegotiationChatController.send` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/negotiations/{chatId}/offers/{offerId}/respond` | `NegotiationChatController.respond` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/orders/{orderId}/financial-summary` | `OrderFinancialReadController.buyerFinancialSummary` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/orders/{orderId}/financial-summary` | `OrderFinancialReadController.sellerFinancialSummary` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/privacy/notice-metadata` | `PrivacyComplianceController.noticeMetadata` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/me/privacy/notice-acknowledgement` | `PrivacyComplianceController.acknowledge` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/me/privacy/requests` | `PrivacyComplianceController.createRequest` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/me/privacy/requests` | `PrivacyComplianceController.mine` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/privacy/requests` | `PrivacyComplianceController.queue` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/privacy/requests/{id}` | `PrivacyComplianceController.update` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/compliance/requirements` | `PrivacyComplianceController.config` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/compliance/requirements` | `PrivacyComplianceController.configure` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/analytics/search` | `SearchAnalyticsController.recordSearch` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/seller-applications/self` | `SellerApplicationController.createOrResumeSelf` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-applications` | `SellerApplicationController.list` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-applications` | `SellerApplicationController.create` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-applications/{id}` | `SellerApplicationController.get` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/seller-applications/{id}` | `SellerApplicationController.update` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/seller-applications/{id}` | `SellerApplicationController.sellerUpdate` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/seller-applications/{id}` | `SellerApplicationController.sellerStatus` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-applications/{id}/documents` | `SellerApplicationController.adminUpload` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/seller-applications/{id}/documents` | `SellerApplicationController.sellerUpload` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-applications/{id}/documents` | `SellerApplicationController.documents` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/seller-applications/{id}/documents` | `SellerApplicationController.sellerDocuments` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-applications/{id}/submit` | `SellerApplicationController.submit` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/seller-applications/{id}/submit` | `SellerApplicationController.sellerSubmit` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PATCH | `/admin/seller-applications/{id}/status` | `SellerApplicationController.status` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-applications/{id}/audit` | `SellerApplicationReviewController.audit` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PATCH | `/admin/seller-applications/{id}/assignment` | `SellerApplicationReviewController.assign` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PATCH | `/admin/seller-applications/{id}/documents/{documentId}/review` | `SellerApplicationReviewController.reviewDocument` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-applications/{id}/documents/{documentId}/download` | `SellerApplicationReviewController.download` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/billing/payment-instructions` | `SellerBillingCompletionController.sellerInstructions` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/seller-billing/payment-instructions` | `SellerBillingCompletionController.saveInstructions` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/prepaid-topups/{topupId}/proof` | `SellerBillingCompletionController.uploadProof` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-billing/topups/{topupId}/request-info` | `SellerBillingCompletionController.requestInfo` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/prepaid-topups/{topupId}/resubmit` | `SellerBillingCompletionController.resubmit` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-billing/sellers/{sellerId}/adjustments` | `SellerBillingCompletionController.adjustment` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-billing/invoices/{invoiceId}/credit-notes` | `SellerBillingCompletionController.creditNote` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/billing` | `SellerBillingController.sellerBilling` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/prepaid-topups` | `SellerBillingController.submitTopup` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-billing/topups` | `SellerBillingController.adminTopups` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-billing/topups/{topupId}/decision` | `SellerBillingController.decideTopup` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/billing/invoices` | `SellerBillingController.sellerInvoices` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/billing/invoices/{invoiceId}` | `SellerBillingController.sellerInvoiceDetail` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/billing/invoices/{invoiceId}/pdf` | `SellerBillingController.downloadInvoicePdf` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/seller-billing/invoices/generate` | `SellerBillingController.generateInvoices` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/seller-billing/sellers/{sellerId}/platform-fee` | `SellerBillingController.configurePlatformFee` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/purchase-invoices` | `SellerBusinessController.uploadInvoice` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/purchase-invoices` | `SellerBusinessController.listInvoices` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/retry-ocr` | `SellerBusinessController.retryInvoiceOcr` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/purchase-invoices/{invoiceId}` | `SellerBusinessController.getInvoice` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/items` | `SellerBusinessController.addManualItem` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}` | `SellerBusinessController.reviewItem` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}/skip` | `SellerBusinessController.skipItem` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/post-to-inventory` | `SellerBusinessController.postToInventory` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/complete-review` | `SellerBusinessController.completeReview` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/commercial-terms` | `SellerBusinessController.commercialTerms` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/subscription-invoices` | `SellerBusinessController.subscriptionInvoices` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/commission-ledger` | `SellerBusinessController.commissionLedger` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me` | `SellerController.getCurrentSeller` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/sellers/me/address` | `SellerController.updateMyAddress` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/sellers/me/availability` | `SellerController.updateStoreAvailability` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/products` | `SellerController.getMyProducts` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/products` | `SellerController.addMyProduct` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/sellers/me/products/{productId}` | `SellerController.updateMyProduct` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| DELETE | `/sellers/me/products/{productId}` | `SellerController.deleteMyProduct` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/orders` | `SellerController.getMyOrders` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/order-adjustments` | `SellerController.getMyOrderAdjustments` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/orders/{orderId}/unavailable-items` | `SellerController.markOrderItemsUnavailable` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/destination` | `SellerController.revealOrderRefundDestination` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/start` | `SellerController.startExternalOrderRefund` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/complete` | `SellerController.completeExternalOrderRefund` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/failed` | `SellerController.failExternalOrderRefund` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/orders/{orderId}/status` | `SellerController.updateMyOrderStatus` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/discounts` | `SellerController.getMyDiscounts` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/discounts` | `SellerController.addMyDiscount` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| DELETE | `/sellers/me/discounts/{ruleId}` | `SellerController.deleteMyDiscount` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-credit/sellers/{sellerId}` | `SellerCreditPolicyController.getSellerPolicy` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/seller-credit/sellers/{sellerId}` | `SellerCreditPolicyController.updateSellerPolicy` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/seller-credit/enforcement` | `SellerCreditPolicyController.updateEnforcement` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/credit-notices` | `SellerCreditPolicyController.sellerNotices` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/credit-notices/{noticeId}/read` | `SellerCreditPolicyController.markNoticeRead` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/documents` | `SellerDocumentController.upload` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/documents` | `SellerDocumentController.mine` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/sellers/{sellerId}/documents` | `SellerDocumentController.adminList` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/sellers/{sellerId}/documents/{documentId}` | `SellerDocumentController.download` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/sellers/{sellerId}/documents/{documentId}/scan` | `SellerDocumentController.rescan` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/admin/sellers/{sellerId}/documents/{documentId}/verification` | `SellerDocumentController.verify` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/seller-registration/leads` | `SellerOnboardingLeadController.start` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/seller-registration/leads/{leadId}/send-contact-otps` | `SellerOnboardingLeadController.sendContactOtps` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/seller-registration/leads/{leadId}/verify-contact` | `SellerOnboardingLeadController.verifyContact` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/seller-registration/leads/{leadId}/callback` | `SellerOnboardingLeadController.callback` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/payment-destination` | `SellerPaymentController.destination` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/sellers/me/payment-destination` | `SellerPaymentController.saveDestination` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/complaints` | `SellerPaymentController.complaints` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/complaints/summary` | `SellerPaymentController.complaintSummary` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/complaints/{issueId}/response` | `SellerPaymentController.respondToComplaint` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/payments` | `SellerPaymentController.payments` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/payments/{paymentId}/decision` | `SellerPaymentController.decide` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/payments/{paymentId}/refund` | `SellerPaymentController.refund` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/draft` | `SellerRegistrationDraftController.get` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/sellers/me/draft` | `SellerRegistrationDraftController.save` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| DELETE | `/sellers/me/draft` | `SellerRegistrationDraftController.delete` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.publicSettings` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/registration/otp-settings` | `SellerRegistrationOtpConfigController.publicSettings` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.adminSettings` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/admin/seller-registration/otp-settings/history` | `SellerRegistrationOtpConfigController.adminHistory` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/admin/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.update` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/buyers/orders/{orderId}/returns` | `SellerReturnController.request` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/orders/{orderId}/return-eligibility` | `SellerReturnController.returnEligibility` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/buyers/me/returns` | `SellerReturnController.buyerReturns` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/sellers/me/returns` | `SellerReturnController.sellerReturns` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/returns/{returnId}/decision` | `SellerReturnController.decision` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/returns/{returnId}/receipt` | `SellerReturnController.receipt` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/sellers/me/returns/{returnId}/refund` | `SellerReturnController.refund` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/delivery/returns/available` | `SellerReturnController.available` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/delivery/returns/mine` | `SellerReturnController.assigned` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/delivery/returns/{returnId}/claim` | `SellerReturnController.claim` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/delivery/returns/{returnId}/pickup` | `SellerReturnController.pickup` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| POST | `/delivery/returns/{returnId}/handover` | `SellerReturnController.handover` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| GET | `/seller-service-area` | `SellerServiceAreaController.getConfiguration` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |
| PUT | `/seller-service-area` | `SellerServiceAreaController.updateConfiguration` | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | PENDING | Pending implementation/review |

## Completion gate

- [ ] 289/289 operations have verified consumer/caller evidence (frontend, E2E, operations, workflow or scheduled job; explicitly record none where appropriate).
- [ ] 289/289 operations have explicit auth mode, role/permission and ownership evidence.
- [ ] 289/289 operations have request/response DTO, validation and error behavior reconciled to source.
- [ ] Backend assertions and browser/operational coverage are mapped per operation; gaps have tests added or are explicitly justified.
- [ ] API reference and generated OpenAPI are reconciled to source; no stale/undocumented routes remain.
- [ ] Duplicate-route candidates are either proven equivalent and consolidated or retained with evidence.
- [ ] All remaining controller persistence/business logic is moved behind services/repositories with focused tests, excluding any change that would violate protected lifecycle/financial invariants.
- [ ] Full final exact-head backend, frontend, E2E/read-only staging, CodeQL, dependency, OWASP ZAP and Docker security gates pass.
