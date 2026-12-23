package com.kuraliupdates.bazaar.dto.openapi;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Source-derived response projections for endpoints that retain Map-based service results. */
public final class ApiResponseSchemas {
    private ApiResponseSchemas() {}

    @Schema(name = "AdminAccountDirectoryItem", description = "Unified account directory row returned to root administrators.")
    public static class AdminAccountDirectoryItem {
        @Schema(description = "User identifier") public String userId;
        @Schema(description = "Display name") public String name;
        @Schema(description = "Email address") public String email;
        @Schema(description = "Mobile number") public String phone;
        @Schema(description = "Locality") public String locality;
        @Schema(description = "Roles associated with the account") public List<String> roles;
        @Schema(description = "ACTIVE, SUSPENDED or REVOKED") public String accountStatus;
        @Schema(description = "Reason for the current account status") public String statusReason;
        @Schema(description = "When the account status last changed") public LocalDateTime statusUpdatedAt;
        @Schema(description = "Account creation timestamp") public LocalDateTime createdAt;
        @Schema(description = "Most recent successful login timestamp") public LocalDateTime lastLogin;
    }

    @Schema(name = "AdminAccountStatusResult", description = "Result of an account status change.")
    public static class AdminAccountStatusResult {
        @Schema(description = "User identifier") public String userId;
        @Schema(description = "Updated account status") public String accountStatus;
        @Schema(description = "Reason for the current account status") public String statusReason;
        @Schema(description = "Status update timestamp") public LocalDateTime statusUpdatedAt;
        @Schema(description = "Whether existing sessions were revoked") public Boolean sessionsRevoked;
    }

    @Schema(name = "AdminAccountAuditEntry", description = "Audited account-management event.")
    public static class AdminAccountAuditEntry {
        @Schema(description = "Audit event identifier") public String auditId;
        @Schema(description = "Administrator user identifier") public String actorUserId;
        @Schema(description = "Administrator email") public String actorEmail;
        @Schema(description = "Target account identifier") public String targetUserId;
        @Schema(description = "Target account email") public String targetEmail;
        @Schema(description = "Audited action") public String action;
        @Schema(description = "Status before the action") public String previousStatus;
        @Schema(description = "Status after the action") public String newStatus;
        @Schema(description = "Audit reason/details") public String reason;
        @Schema(description = "Audit event timestamp") public LocalDateTime occurredAt;
    }

    @Schema(name = "AdminSellerLocationReviewResult", description = "Persisted seller coordinates and location-review state.")
    public static class AdminSellerLocationReviewResult {
        @Schema(description = "Seller identifier") public String sellerId;
        @Schema(description = "Persisted latitude; empty string when no coordinate is stored") public Object latitude;
        @Schema(description = "Persisted longitude; empty string when no coordinate is stored") public Object longitude;
        @Schema(description = "Whether seller location is verified") public Boolean locationVerified;
        @Schema(description = "APPROVED or REJECTED") public String reviewStatus;
    }

    @Schema(name = "AdminDeliveryConfigurationView", description = "Current admin delivery radius, batching, pricing, payout and route settings.")
    public static class AdminDeliveryConfigurationView {
        @Schema(description = "Configured nearby seller radius in kilometres") public BigDecimal nearbyRadiusKm;
        @Schema(description = "Maximum sellers in one batch") public Integer maxSellersPerBatch;
        @Schema(description = "Maximum route length in kilometres") public BigDecimal maxRouteKm;
        @Schema(description = "Customer base delivery fee") public BigDecimal customerBaseFee;
        @Schema(description = "Customer per-kilometre fee") public BigDecimal customerPerKmFee;
        @Schema(description = "Rider base payout") public BigDecimal riderBasePayout;
        @Schema(description = "Rider per-kilometre payout") public BigDecimal riderPerKmPayout;
        @Schema(description = "Maximum rider wait in minutes") public Integer maxWaitMinutes;
        @Schema(description = "Numeric 0/1 delivery batching flag") public Integer batchEnabled;
        @Schema(description = "Numeric 0/1 flexible fallback flag") public Integer flexibleFallback;
        @Schema(description = "Numeric 0/1 store-pickup flag") public Integer storePickupEnabled;
        @Schema(description = "OTP resend timeout in seconds") public Integer otpResendTimeoutSeconds;
        @Schema(description = "Estimated delivery minutes; null when no ETA is configured") public Integer estimatedDeliveryMins;
        @Schema(description = "Maximum active rider orders") public Integer maxActiveOrders;
        @Schema(description = "Maximum pickup stops") public Integer maxPickupStops;
        @Schema(description = "Maximum route detour in kilometres") public BigDecimal maxRouteDetourKm;
        @Schema(description = "Numeric 0/1 multi-order batching flag") public Integer multiOrderBatchingEnabled;
        @Schema(description = "Numeric 0/1 independent-checkout batching flag") public Integer independentCheckoutBatchingEnabled;
        @Schema(description = "Numeric 0/1 add-orders-after-start flag") public Integer addOrdersAfterRouteStartEnabled;
        @Schema(description = "Maximum delivery-window gap in minutes") public Integer maxDeliveryWindowGapMins;
        @Schema(description = "Last configuration update timestamp") public LocalDateTime updatedAt;
    }

    @Schema(name = "DailyHelpConfigurationView", description = "Current Daily Help turnaround buffer.")
    public static class DailyHelpConfigurationView {
        @Schema(description = "Daily Help turnaround buffer in whole minutes") public Integer turnaroundBufferMinutes;
    }

    @Schema(name = "AdminOrderInternalNoteResult", description = "Created internal order support note.")
    public static class AdminOrderInternalNoteResult {
        @Schema(description = "Created note identifier") public String noteId;
        @Schema(description = "Internal support note text") public String note;
        @Schema(description = "Administrator email") public String createdBy;
        @Schema(description = "Note creation timestamp") public LocalDateTime createdAt;
    }

    @Schema(name = "PrivacyNoticeMetadata", description = "Published privacy notice version and contact metadata.")
    public static class PrivacyNoticeMetadata {
        @Schema(description = "Published privacy notice version") public String version;
        @Schema(description = "Privacy contact email or NOT_CONFIGURED") public String privacyContact;
        @Schema(description = "Grievance contact email or NOT_CONFIGURED") public String grievanceContact;
        @Schema(description = "Current notice publication/configuration status") public String publicationStatus;
    }

    @Schema(name = "PrivacyRequestView", description = "Privacy request visible to the authenticated data principal.")
    public static class PrivacyRequestView {
        @Schema(description = "Privacy request identifier") public String requestId;
        @Schema(description = "ACCESS, CORRECTION, ERASURE, WITHDRAW_CONSENT or GRIEVANCE") public String type;
        @Schema(description = "OPEN, IN_REVIEW, COMPLETED or REJECTED") public String status;
        @Schema(description = "Request creation timestamp") public LocalDateTime requestedAt;
        @Schema(description = "Thirty-day response due timestamp") public LocalDateTime dueAt;
        @Schema(description = "Resolution timestamp, if resolved") public LocalDateTime resolvedAt;
        @Schema(description = "Resolution note") public String resolutionNote;
    }

    @Schema(name = "PrivacyRequestQueueItem", description = "Admin queue projection for a privacy request.")
    public static class PrivacyRequestQueueItem {
        @Schema(description = "Privacy request identifier") public String requestId;
        @Schema(description = "Requesting user identifier") public String userId;
        @Schema(description = "Privacy request type") public String type;
        @Schema(description = "User-submitted request details") public String details;
        @Schema(description = "Current request status") public String status;
        @Schema(description = "Request creation timestamp") public LocalDateTime requestedAt;
        @Schema(description = "Response due timestamp") public LocalDateTime dueAt;
    }

    @Schema(name = "PrivacyRequestMutationResult", description = "Acknowledgement or state-transition result for a privacy request.")
    public static class PrivacyRequestMutationResult {
        @Schema(description = "Whether the request operation succeeded") public Boolean success;
        @Schema(description = "Privacy request identifier when applicable") public String requestId;
        @Schema(description = "Current request status when applicable") public String status;
        @Schema(description = "Request creation timestamp when applicable") public String requestedAt;
        @Schema(description = "Privacy notice version when acknowledging") public String version;
        @Schema(description = "Whether the privacy notice was acknowledged") public Boolean acknowledged;
    }

    @Schema(name = "SellerRegistrationOtpSettingsView", description = "Current seller registration OTP channel settings and audit metadata.")
    public static class SellerRegistrationOtpSettingsView {
        @Schema(description = "Whether email OTP verification is enabled") public Boolean emailOtpEnabled;
        @Schema(description = "Whether mobile OTP verification is enabled") public Boolean mobileOtpEnabled;
        @Schema(description = "Administrator identifier who last changed the settings") public String updatedBy;
        @Schema(description = "Last settings update timestamp") public LocalDateTime updatedAt;
    }

    @Schema(name = "BuyerProfileUpdateResult", description = "Buyer profile fields returned after root-admin update.")
    public static class BuyerProfileUpdateResult {
        @Schema(description = "Buyer user identifier") public String userId;
        @Schema(description = "Buyer display name") public String name;
        @Schema(description = "Buyer email") public String email;
        @Schema(description = "Buyer mobile number") public String phone;
        @Schema(description = "Buyer locality") public String locality;
        @Schema(description = "Buyer postal address") public String address;
        @Schema(description = "Buyer formatted address") public String formattedAddress;
    }

    @Schema(name = "SellerRegistrationOtpPublicRequirements", description = "Public registration OTP channel requirements.")
    public static class SellerRegistrationOtpPublicRequirements {
        @Schema(description = "Whether public seller registration requires email OTP") public Boolean emailOtpRequired;
        @Schema(description = "Whether public seller registration requires mobile OTP") public Boolean mobileOtpRequired;
    }


    @Schema(name = "BuyerPaymentOptionsView", description = "Seller payment methods currently available to the buyer at checkout.")
    public static class BuyerPaymentOptionsView {
        @Schema(description = "Seller identifier") public String sellerId;
        @Schema(description = "Whether cash-on-delivery is available") public Boolean codEnabled;
        @Schema(description = "Whether seller-direct UPI is available") public Boolean upiEnabled;
    }

    @Schema(name = "BuyerPaymentView", description = "Buyer-visible seller-direct payment state and instructions.")
    public static class BuyerPaymentView {
        @Schema(description = "Payment record identifier") public String paymentId;
        @Schema(description = "Order identifier") public String orderId;
        @Schema(description = "Multi-seller checkout group identifier") public String checkoutGroupId;
        @Schema(description = "Amount payable directly to the seller") public BigDecimal expectedAmount;
        @Schema(description = "Payment currency") public String currency;
        @Schema(description = "Seller UPI payee identifier") public String upiId;
        @Schema(description = "UPI intent URI for the payment app") public String upiIntentUri;
        @Schema(description = "Seller payee name") public String payeeName;
        @Schema(description = "Payment lifecycle status") public String paymentStatus;
        @Schema(description = "Buyer-submitted UTR/reference") public String utrReference;
        @Schema(description = "Time buyer submitted the UTR") public LocalDateTime buyerSubmittedAt;
        @Schema(description = "Payment request expiry timestamp") public LocalDateTime expiresAt;
        @Schema(description = "Refund lifecycle status") public String refundStatus;
        @Schema(description = "Refund reason") public String refundReason;
        @Schema(description = "Refund amount") public BigDecimal refundAmount;
        @Schema(description = "External refund transfer reference") public String refundReference;
        @Schema(description = "Buyer-facing payment safety notice") public String notice;
    }

    @Schema(name = "BuyerOrderIssueView", description = "Buyer-visible order issue and escalation deadlines.")
    public static class BuyerOrderIssueView {
        @Schema(description = "Issue identifier") public String issueId;
        @Schema(description = "Order identifier") public String orderId;
        @Schema(description = "Issue category") public String issueType;
        @Schema(description = "Buyer issue description") public String description;
        @Schema(description = "Issue workflow status") public String status;
        @Schema(description = "Issue priority") public String priority;
        @Schema(description = "First response SLA deadline") public LocalDateTime firstResponseDueAt;
        @Schema(description = "Escalation deadline") public LocalDateTime escalationDueAt;
        @Schema(description = "Escalation timestamp") public LocalDateTime escalatedAt;
        @Schema(description = "Seller response text") public String sellerResponse;
        @Schema(description = "Seller response timestamp") public LocalDateTime sellerRespondedAt;
        @Schema(description = "Issue creation timestamp") public LocalDateTime createdAt;
        @Schema(description = "Last issue update timestamp") public LocalDateTime updatedAt;
    }

    @Schema(name = "BuyerOrderIssueCreated", description = "Created buyer order issue.")
    public static class BuyerOrderIssueCreated {
        @Schema(description = "Created issue identifier") public String issueId;
        @Schema(description = "Order identifier") public String orderId;
        @Schema(description = "Issue category") public String issueType;
        @Schema(description = "Initial issue status") public String status;
    }

    @Schema(name = "BuyerReturnEligibilityItem", description = "Return eligibility and remaining quantity for one delivered order item.")
    public static class BuyerReturnEligibilityItem {
        @Schema(description = "Order item identifier") public String itemId;
        @Schema(description = "Product identifier") public String productId;
        @Schema(description = "Product category") public String category;
        @Schema(description = "Original ordered quantity") public Integer quantity;
        @Schema(description = "Whether a return can be requested now") public Boolean returnable;
        @Schema(description = "Whether category/product policy allows returns") public Boolean policyReturnable;
        @Schema(description = "Configured return window in days") public Integer returnWindowDays;
        @Schema(description = "Quantity remaining after previous returns and unavailable-item adjustments") public Integer remainingQuantity;
        @Schema(description = "Order delivery timestamp") public LocalDateTime deliveredAt;
        @Schema(description = "Last eligible return timestamp") public LocalDateTime returnDeadline;
        @Schema(description = "Eligibility explanation") public String reason;
    }

    @Schema(name = "BuyerReturnCaseView", description = "Return case summary returned after buyer submission.")
    public static class BuyerReturnCaseView {
        @Schema(description = "Created return case identifier") public String returnId;
        @Schema(description = "Order identifier") public String orderId;
        @Schema(description = "Order item identifier") public String itemId;
        @Schema(description = "Quantity requested for return") public Integer quantity;
        @Schema(description = "Calculated return amount") public BigDecimal returnAmount;
        @Schema(description = "Original payment method") public String originalPaymentMethod;
        @Schema(description = "Return lifecycle status") public String status;
        @Schema(description = "Buyer return reason") public String reason;
    }

    @Schema(name = "BuyerReturnHistoryItem", description = "Buyer return history including seller receipt and external refund references.")
    public static class BuyerReturnHistoryItem {
        @Schema(description = "Return case identifier") public String returnId;
        @Schema(description = "Order identifier") public String orderId;
        @Schema(description = "Order item identifier") public String itemId;
        @Schema(description = "Quantity requested for return") public Integer quantity;
        @Schema(description = "Return amount") public BigDecimal returnAmount;
        @Schema(description = "Original payment method") public String originalPaymentMethod;
        @Schema(description = "Buyer return reason") public String reason;
        @Schema(description = "Seller decision reason") public String sellerDecisionReason;
        @Schema(description = "Return lifecycle status") public String status;
        @Schema(description = "Delivery pickup proof reference") public String pickupReference;
        @Schema(description = "Seller handover proof reference") public String sellerReceiptReference;
        @Schema(description = "Quantity accepted after seller inspection") public Integer acceptedQuantity;
        @Schema(description = "Seller inspection condition") public String sellerCondition;
        @Schema(description = "Seller inspection note") public String sellerReceiptNote;
        @Schema(description = "External refund method") public String refundMethod;
        @Schema(description = "External refund reference") public String refundReference;
        @Schema(description = "Return request timestamp") public LocalDateTime createdAt;
        @Schema(description = "Last return update timestamp") public LocalDateTime updatedAt;
    }

    @Schema(name = "SellerReturnCaseView", description = "Seller return case with decision, receipt and refund lifecycle details.")
    public static class SellerReturnCaseView {
        @Schema(description = "Return case identifier") public String returnId;
        @Schema(description = "Order identifier") public String orderId;
        @Schema(description = "Order item identifier") public String itemId;
        @Schema(description = "Buyer account identifier") public String buyerUserId;
        @Schema(description = "Requested return quantity") public Integer quantity;
        @Schema(description = "Current return amount") public BigDecimal returnAmount;
        @Schema(description = "Original payment method") public String originalPaymentMethod;
        @Schema(description = "Buyer return reason") public String reason;
        @Schema(description = "Seller decision reason") public String sellerDecisionReason;
        @Schema(description = "Return lifecycle status") public String status;
        @Schema(description = "Assigned delivery partner identifier") public String deliveryAgentId;
        @Schema(description = "Pickup proof reference") public String pickupReference;
        @Schema(description = "Seller handover proof reference") public String sellerReceiptReference;
        @Schema(description = "Quantity accepted after inspection") public Integer acceptedQuantity;
        @Schema(description = "Inspection condition") public String sellerCondition;
        @Schema(description = "Inspection note") public String sellerReceiptNote;
        @Schema(description = "External refund method") public String refundMethod;
        @Schema(description = "External refund reference") public String refundReference;
        @Schema(description = "Return case creation timestamp") public LocalDateTime createdAt;
    }

    @Schema(name = "DeliveryReturnJobView", description = "Return pickup job assigned or available to the authenticated delivery partner.")
    public static class DeliveryReturnJobView {
        @Schema(description = "Return case identifier") public String returnId;
        @Schema(description = "Order identifier") public String orderId;
        @Schema(description = "Seller identifier") public String sellerId;
        @Schema(description = "Return quantity") public Integer quantity;
        @Schema(description = "Return amount") public BigDecimal returnAmount;
        @Schema(description = "Buyer return reason") public String reason;
        @Schema(description = "Return pickup workflow status") public String status;
        @Schema(description = "Pickup proof reference") public String pickupReference;
    }


    @Schema(name = "SellerApplicationCommandResult", description = "Result of creating or resuming a seller application.")
    public static class SellerApplicationCommandResult {
        @Schema(description = "Seller application identifier") public String applicationId;
        @Schema(description = "Current application status") public String status;
        @Schema(description = "One-time-readable continuation token; only its hash is stored") public String sellerAccessToken;
        @Schema(description = "Optional creation guidance") public String message;
    }

    @Schema(name = "SellerApplicationView", description = "Seller application details and current review state. Details retains application-specific form properties.")
    public static class SellerApplicationView {
        @Schema(description = "Seller application identifier") public String applicationId;
        @Schema(description = "Application-specific seller form properties") public Map<String, Object> details;
        @Schema(description = "Current application status") public String status;
        @Schema(description = "Admin status reason") public String statusReason;
        @Schema(description = "Assigned administrator identifier") public String assignedTo;
        @Schema(description = "Last application update timestamp") public LocalDateTime updatedAt;
    }

    @Schema(name = "SellerApplicationDirectoryItem", description = "Admin seller application queue row.")
    public static class SellerApplicationDirectoryItem {
        @Schema(description = "Seller application identifier") public String applicationId;
        @Schema(description = "Applicant owner name") public String ownerName;
        @Schema(description = "Applicant email") public String email;
        @Schema(description = "Applicant phone") public String phone;
        @Schema(description = "Store name") public String shopName;
        @Schema(description = "Current application status") public String status;
        @Schema(description = "Assigned administrator identifier") public String assignedTo;
        @Schema(description = "Last application update timestamp") public LocalDateTime updatedAt;
    }

    @Schema(name = "SellerApplicationDocumentUploadResult", description = "Quarantined seller application document upload result.")
    public static class SellerApplicationDocumentUploadResult {
        @Schema(description = "Uploaded document identifier") public String documentId;
        @Schema(description = "Seller application document type") public String documentType;
        @Schema(description = "Malware scan state") public String scanStatus;
        @Schema(description = "Admin verification state") public String verificationStatus;
        @Schema(description = "Upload/quarantine status notice") public String message;
    }

    @Schema(name = "SellerApplicationDocumentView", description = "Seller application document metadata; binary content is never included in this list projection.")
    public static class SellerApplicationDocumentView {
        @Schema(description = "Document identifier") public String documentId;
        @Schema(description = "Document category") public String documentType;
        @Schema(description = "Sanitized uploaded file name") public String fileName;
        @Schema(description = "File size in bytes") public Long fileSize;
        @Schema(description = "Malware scan state") public String scanStatus;
        @Schema(description = "Admin verification state") public String verificationStatus;
        @Schema(description = "Admin rejection reason, if rejected") public String rejectionReason;
        @Schema(description = "Upload timestamp") public LocalDateTime uploadedAt;
    }

    @Schema(name = "SellerApplicationAssignmentResult", description = "Updated application administrator assignment.")
    public static class SellerApplicationAssignmentResult {
        @Schema(description = "Seller application identifier") public String applicationId;
        @Schema(description = "Assigned administrator identifier; null when cleared") public String assignedTo;
    }

    @Schema(name = "SellerApplicationDocumentReviewResult", description = "Updated seller application document verification state.")
    public static class SellerApplicationDocumentReviewResult {
        @Schema(description = "Document identifier") public String documentId;
        @Schema(description = "VERIFIED or REJECTED") public String verificationStatus;
        @Schema(description = "Reason supplied when rejected") public String rejectionReason;
    }

    @Schema(name = "SellerRegistrationLeadStartResult", description = "Public seller registration lead creation result.")
    public static class SellerRegistrationLeadStartResult {
        @Schema(description = "Whether the lead was started") public Boolean success;
        @Schema(description = "Seller registration lead identifier") public String leadId;
        @Schema(description = "Initial lead status") public String status;
    }

    @Schema(name = "SellerRegistrationOtpChallenge", description = "Contact verification channels and timing for seller registration.")
    public static class SellerRegistrationOtpChallenge {
        @Schema(description = "Whether OTP challenge was created") public Boolean success;
        @Schema(description = "Whether email verification is required") public Boolean emailOtpRequired;
        @Schema(description = "Whether mobile verification is required") public Boolean mobileOtpRequired;
        @Schema(description = "OTP validity period in seconds") public Integer expiresInSeconds;
        @Schema(description = "Minimum resend delay in seconds") public Integer resendAfterSeconds;
    }

    @Schema(name = "SellerRegistrationLeadVerificationResult", description = "Contact verification completion result.")
    public static class SellerRegistrationLeadVerificationResult {
        @Schema(description = "Whether contact verification succeeded") public Boolean success;
        @Schema(description = "Seller registration lead identifier") public String leadId;
        @Schema(description = "Updated lead status") public String status;
    }

    @Schema(name = "SellerRegistrationCallbackResult", description = "Callback request acknowledgement.")
    public static class SellerRegistrationCallbackResult {
        @Schema(description = "Whether callback consent was accepted") public Boolean success;
        @Schema(description = "Callback acknowledgement") public String message;
    }


    @Schema(name = "AdminOrderRefundResult", description = "Administrator refund request or processed-transfer result.")
    public static class AdminOrderRefundResult {
        @Schema(description = "Refund request identifier") public String refundId;
        @Schema(description = "Refund amount") public BigDecimal amount;
        @Schema(description = "Product commission refund basis excluding GST and delivery; may be UNKNOWN for legacy records after processing") public BigDecimal commissionRefundBasis;
        @Schema(description = "REQUESTED or PROCESSED") public String status;
        @Schema(description = "Payment-provider transaction reference when processed") public String transactionReference;
    }

    @Schema(name = "AdminDeliveryCommissionResult", description = "Configured delivery commission rate; the response includes the active state and an order-snapshot notice.")
    public static class AdminDeliveryCommissionResult {
        @Schema(description = "CONFIGURED when the rate is saved") public String status;
        @Schema(description = "Delivery commission percentage") public BigDecimal rate;
        @Schema(description = "Whether the configured rate is marked active") public Boolean active;
        @Schema(description = "Notice that existing order financial snapshots remain unchanged") public String notice;
    }


    @Schema(name = "SellerOrderAdjustmentItemView", description = "Unavailable order item and value removed from the order.")
    public static class SellerOrderAdjustmentItemView {
        @Schema(description = "Order item identifier") public String itemId;
        @Schema(description = "Product identifier") public String productId;
        @Schema(description = "Product title") public String title;
        @Schema(description = "Quantity marked unavailable by the seller") public Integer unavailableQuantity;
        @Schema(description = "Value removed from the payable order total") public BigDecimal itemValueRemoved;
    }

    @Schema(name = "SellerOrderAdjustmentBatchView", description = "Seller view of an unavailable-item adjustment and external refund lifecycle. Full buyer destination details are excluded from this projection.")
    public static class SellerOrderAdjustmentBatchView {
        @Schema(description = "Adjustment batch identifier") public String batchId;
        @Schema(description = "Order identifier") public String orderId;
        @Schema(description = "Buyer account identifier") public String buyerUserId;
        @Schema(description = "Adjustment/refund lifecycle status") public String status;
        @Schema(description = "Original order payment method") public String paymentMethod;
        @Schema(description = "Value removed for unavailable items") public BigDecimal itemValueRemoved;
        @Schema(description = "Delivery fee refund amount") public BigDecimal deliveryFeeRefund;
        @Schema(description = "Total external refund amount") public BigDecimal refundAmount;
        @Schema(description = "Adjusted order total after item removal") public BigDecimal adjustedTotalAmount;
        @Schema(description = "UPI, GPAY or BANK destination type") public String destinationType;
        @Schema(description = "Masked buyer refund destination") public String destinationMasked;
        @Schema(description = "Version of the buyer destination last revealed to the seller") public String destinationVersion;
        @Schema(description = "External refund transfer reference") public String refundReference;
        @Schema(description = "Seller unavailable-item reason") public String reason;
        @Schema(description = "Adjustment creation timestamp") public LocalDateTime createdAt;
        @Schema(description = "Last adjustment update timestamp") public LocalDateTime updatedAt;
        @Schema(description = "Unavailable order items and removed values") public List<SellerOrderAdjustmentItemView> items;
    }

    @Schema(name = "SellerRefundDestinationRevealView", description = "Sensitive buyer refund destination returned only after an authenticated seller explicitly opens the audited reveal endpoint.")
    public static class SellerRefundDestinationRevealView {
        @Schema(description = "Refund destination type: UPI, GPAY or BANK") public String type;
        @Schema(description = "Masked refund destination") public String masked;
        @Schema(description = "Buyer destination update timestamp") public LocalDateTime updatedAt;
        @Schema(description = "Version required to start the external refund") public String destinationVersion;
        @Schema(description = "Decrypted UPI ID when type is UPI") public String upiId;
        @Schema(description = "Decrypted mobile number when type is GPAY") public String mobileNumber;
        @Schema(description = "Decrypted bank account holder when type is BANK") public String accountHolderName;
        @Schema(description = "Decrypted bank account number when type is BANK") public String accountNumber;
        @Schema(description = "Decrypted IFSC when type is BANK") public String ifsc;
    }


    @Schema(name = "SellerBillingOrderChargeView", description = "Seller commission/platform charge row with its source order context.")
    public static class SellerBillingOrderChargeView {
        public String ledgerId;
        public String orderId;
        public String entryType;
        public BigDecimal basisAmount;
        public BigDecimal rate;
        public BigDecimal amount;
        public String description;
        public LocalDateTime createdAt;
        public BigDecimal subtotal;
        public BigDecimal deliveryFee;
        public BigDecimal totalAmount;
        public String paymentStatus;
    }

    @Schema(name = "SellerPrepaidTopupView", description = "Seller prepaid top-up submission and review state.")
    public static class SellerPrepaidTopupView {
        public String topupId;
        public String sellerId;
        public String storeName;
        public BigDecimal amount;
        public String paymentMethod;
        public String paymentReference;
        public String status;
        public String sellerNote;
        public String reviewNote;
        public String reviewState;
        public String infoRequestNote;
        public LocalDateTime submittedAt;
        public LocalDateTime reviewedAt;
    }

    @Schema(name = "SellerPrepaidLedgerEntryView", description = "Seller prepaid ledger credit/debit entry.")
    public static class SellerPrepaidLedgerEntryView {
        public String entryId;
        public String entryType;
        public BigDecimal amount;
        public String referenceId;
        public String description;
        public LocalDateTime createdAt;
    }

    @Schema(name = "SellerBillingInvoiceSummaryView", description = "Seller billing invoice summary with credit/debit note adjustments.")
    public static class SellerBillingInvoiceSummaryView {
        public String invoiceId;
        public LocalDate periodStart;
        public LocalDate periodEnd;
        public BigDecimal subtotal;
        public BigDecimal taxAmount;
        public BigDecimal totalAmount;
        public BigDecimal paidAmount;
        public BigDecimal creditNoteAmount;
        public BigDecimal debitNoteAmount;
        public BigDecimal outstandingAmount;
        public String documentType;
        public String taxStatus;
        public Integer statutoryEnabled;
        public String issuerType;
        public String status;
        public LocalDate dueDate;
        public LocalDateTime issuedAt;
    }

    @Schema(name = "SellerBillingInvoiceLineView", description = "Source-backed commercial statement line; it does not imply a statutory tax invoice.")
    public static class SellerBillingInvoiceLineView {
        public String sourceType;
        public String sourceId;
        public String orderId;
        public String description;
        public BigDecimal basisAmount;
        public BigDecimal rate;
        public BigDecimal lineAmount;
        public String taxCategoryCode;
        public String taxStatus;
        public BigDecimal taxableBasisAmount;
        public BigDecimal cgstAmount;
        public BigDecimal sgstAmount;
        public BigDecimal igstAmount;
        public BigDecimal cessAmount;
        public String taxRuleId;
    }

    @Schema(name = "SellerBillingSummaryView", description = "Seller billing balance, verified charges, prepaid ledger, top-ups and invoices.")
    public static class SellerBillingSummaryView {
        public String sellerId;
        public String currency;
        public BigDecimal prepaidBalance;
        public BigDecimal prepaidReceived;
        public BigDecimal prepaidCreditTotal;
        public BigDecimal prepaidRestored;
        public BigDecimal prepaidConsumed;
        public BigDecimal availableCredit;
        public BigDecimal outstandingAmount;
        public BigDecimal commissionNet;
        public BigDecimal subscriptionOutstanding;
        public BigDecimal grossDue;
        public List<SellerBillingOrderChargeView> orderCharges;
        public List<SellerPrepaidTopupView> topups;
        public List<SellerPrepaidLedgerEntryView> prepaidLedger;
        public List<SellerBillingInvoiceSummaryView> invoices;
        public String platformFeeStatus;
        public String notice;
    }

    @Schema(name = "SellerBillingInvoiceDetailView", description = "Seller invoice header and immutable commercial statement lines.")
    public static class SellerBillingInvoiceDetailView {
        public SellerBillingInvoiceSummaryView invoice;
        public List<SellerBillingInvoiceLineView> lines;
    }

    @Schema(name = "SellerBillingPaymentInstructionView", description = "Active admin-published seller payment instructions; account data is masked.")
    public static class SellerBillingPaymentInstructionView {
        public String instructionId;
        public String paymentMethod;
        public String displayLabel;
        public String payeeName;
        public String upiId;
        public String bankName;
        public String accountNumberMasked;
        public String ifsc;
        public String instructionText;
    }

    @Schema(name = "SellerBillingPaymentInstructionSaveResult", description = "Saved seller billing payment instruction.")
    public static class SellerBillingPaymentInstructionSaveResult {
        public String instructionId;
        public Boolean active;
    }

    @Schema(name = "SellerPrepaidTopupSubmitResult", description = "Submitted seller prepaid top-up; balance is not credited until admin verification.")
    public static class SellerPrepaidTopupSubmitResult {
        public String topupId;
        public String status;
        public String message;
    }

    @Schema(name = "SellerPrepaidTopupDecisionResult", description = "Admin top-up review result and prepaid credit outcome.")
    public static class SellerPrepaidTopupDecisionResult {
        public String topupId;
        public String status;
        public Boolean prepaidCredited;
        public String reviewNote;
    }

    @Schema(name = "SellerPrepaidTopupProofResult", description = "Uploaded top-up payment proof metadata.")
    public static class SellerPrepaidTopupProofResult {
        public String proofId;
        public String sha256;
        public Integer size;
        public String status;
    }

    @Schema(name = "SellerPrepaidTopupReviewStateResult", description = "Top-up information request or seller resubmission state.")
    public static class SellerPrepaidTopupReviewStateResult {
        public String topupId;
        public String reviewState;
    }

    @Schema(name = "SellerPrepaidAdjustmentResult", description = "Admin credit/debit adjustment written to the seller prepaid ledger.")
    public static class SellerPrepaidAdjustmentResult {
        public String adjustmentId;
        public String entryId;
        public String direction;
        public BigDecimal amount;
    }

    @Schema(name = "SellerBillingCreditNoteResult", description = "Issued credit note and resulting prepaid restoration/outstanding balance.")
    public static class SellerBillingCreditNoteResult {
        public String creditNoteId;
        public String invoiceId;
        public BigDecimal amount;
        public BigDecimal prepaidRestored;
        public BigDecimal outstandingAmount;
        public String status;
        public Boolean idempotentReplay;
        public String message;
    }

    @Schema(name = "SellerBillingInvoiceGenerationResult", description = "Monthly invoice generation counts and created invoice identifiers.")
    public static class SellerBillingInvoiceGenerationResult {
        public LocalDate periodStart;
        public LocalDate periodEnd;
        public Integer created;
        public Integer skipped;
        public List<String> invoiceIds;
    }

}
