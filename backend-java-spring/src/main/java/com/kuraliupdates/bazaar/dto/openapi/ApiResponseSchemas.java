package com.kuraliupdates.bazaar.dto.openapi;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
        public String sellerId;
        public Boolean codEnabled;
        public Boolean upiEnabled;
    }

    @Schema(name = "BuyerPaymentView", description = "Buyer-visible seller-direct payment state and instructions.")
    public static class BuyerPaymentView {
        public String paymentId;
        public String orderId;
        public String checkoutGroupId;
        public BigDecimal expectedAmount;
        public String currency;
        public String upiId;
        public String upiIntentUri;
        public String payeeName;
        public String paymentStatus;
        public String utrReference;
        public LocalDateTime buyerSubmittedAt;
        public LocalDateTime expiresAt;
        public String refundStatus;
        public String refundReason;
        public BigDecimal refundAmount;
        public String refundReference;
        public String notice;
    }

    @Schema(name = "BuyerOrderIssueView", description = "Buyer-visible order issue and escalation deadlines.")
    public static class BuyerOrderIssueView {
        public String issueId;
        public String orderId;
        public String issueType;
        public String description;
        public String status;
        public String priority;
        public LocalDateTime firstResponseDueAt;
        public LocalDateTime escalationDueAt;
        public LocalDateTime escalatedAt;
        public String sellerResponse;
        public LocalDateTime sellerRespondedAt;
        public LocalDateTime createdAt;
        public LocalDateTime updatedAt;
    }

    @Schema(name = "BuyerOrderIssueCreated", description = "Created buyer order issue.")
    public static class BuyerOrderIssueCreated {
        public String issueId;
        public String orderId;
        public String issueType;
        public String status;
    }

    @Schema(name = "BuyerReturnEligibilityItem", description = "Return eligibility and remaining quantity for one delivered order item.")
    public static class BuyerReturnEligibilityItem {
        public String itemId;
        public String productId;
        public String category;
        public Integer quantity;
        public Boolean returnable;
        public Boolean policyReturnable;
        public Integer returnWindowDays;
        public Integer remainingQuantity;
        public LocalDateTime deliveredAt;
        public LocalDateTime returnDeadline;
        public String reason;
    }

    @Schema(name = "BuyerReturnCaseView", description = "Return case summary returned after buyer submission.")
    public static class BuyerReturnCaseView {
        public String returnId;
        public String orderId;
        public String itemId;
        public Integer quantity;
        public BigDecimal returnAmount;
        public String originalPaymentMethod;
        public String status;
        public String reason;
    }

    @Schema(name = "BuyerReturnHistoryItem", description = "Buyer return history including seller receipt and external refund references.")
    public static class BuyerReturnHistoryItem {
        public String returnId;
        public String orderId;
        public String itemId;
        public Integer quantity;
        public BigDecimal returnAmount;
        public String originalPaymentMethod;
        public String reason;
        public String sellerDecisionReason;
        public String status;
        public String pickupReference;
        public String sellerReceiptReference;
        public Integer acceptedQuantity;
        public String sellerCondition;
        public String sellerReceiptNote;
        public String refundMethod;
        public String refundReference;
        public LocalDateTime createdAt;
        public LocalDateTime updatedAt;
    }

    @Schema(name = "SellerReturnCaseView", description = "Seller return case with decision, receipt and refund lifecycle details.")
    public static class SellerReturnCaseView {
        public String returnId;
        public String orderId;
        public String itemId;
        public String buyerUserId;
        public Integer quantity;
        public BigDecimal returnAmount;
        public String originalPaymentMethod;
        public String reason;
        public String sellerDecisionReason;
        public String status;
        public String deliveryAgentId;
        public String pickupReference;
        public String sellerReceiptReference;
        public Integer acceptedQuantity;
        public String sellerCondition;
        public String sellerReceiptNote;
        public String refundMethod;
        public String refundReference;
        public LocalDateTime createdAt;
    }

    @Schema(name = "DeliveryReturnJobView", description = "Return pickup job assigned or available to the authenticated delivery partner.")
    public static class DeliveryReturnJobView {
        public String returnId;
        public String orderId;
        public String sellerId;
        public Integer quantity;
        public BigDecimal returnAmount;
        public String reason;
        public String status;
        public String pickupReference;
    }

}
