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
        public String userId;
        public String accountStatus;
        public String statusReason;
        public LocalDateTime statusUpdatedAt;
        public Boolean sessionsRevoked;
    }

    @Schema(name = "AdminAccountAuditEntry", description = "Audited account-management event.")
    public static class AdminAccountAuditEntry {
        public String auditId;
        public String actorUserId;
        public String actorEmail;
        public String targetUserId;
        public String targetEmail;
        public String action;
        public String previousStatus;
        public String newStatus;
        public String reason;
        public LocalDateTime occurredAt;
    }

    @Schema(name = "AdminSellerLocationReviewResult", description = "Persisted seller coordinates and location-review state.")
    public static class AdminSellerLocationReviewResult {
        public String sellerId;
        public Object latitude;
        public Object longitude;
        public Boolean locationVerified;
        public String reviewStatus;
    }

    @Schema(name = "AdminDeliveryConfigurationView", description = "Current admin delivery radius, batching, pricing, payout and route settings.")
    public static class AdminDeliveryConfigurationView {
        public BigDecimal nearbyRadiusKm;
        public Integer maxSellersPerBatch;
        public BigDecimal maxRouteKm;
        public BigDecimal customerBaseFee;
        public BigDecimal customerPerKmFee;
        public BigDecimal riderBasePayout;
        public BigDecimal riderPerKmPayout;
        public Integer maxWaitMinutes;
        public Boolean batchEnabled;
        public Boolean flexibleFallback;
        public Boolean storePickupEnabled;
        public Integer otpResendTimeoutSeconds;
        public Integer estimatedDeliveryMins;
        public Integer maxActiveOrders;
        public Integer maxPickupStops;
        public BigDecimal maxRouteDetourKm;
        public Boolean multiOrderBatchingEnabled;
        public Boolean independentCheckoutBatchingEnabled;
        public Boolean addOrdersAfterRouteStartEnabled;
        public Integer maxDeliveryWindowGapMins;
        public LocalDateTime updatedAt;
    }

    @Schema(name = "DailyHelpConfigurationView", description = "Current Daily Help turnaround buffer.")
    public static class DailyHelpConfigurationView {
        public Integer turnaroundBufferMinutes;
    }

    @Schema(name = "AdminOrderInternalNoteResult", description = "Created internal order support note.")
    public static class AdminOrderInternalNoteResult {
        public String noteId;
        public String note;
        public String createdBy;
        public LocalDateTime createdAt;
    }

    @Schema(name = "PrivacyNoticeMetadata", description = "Published privacy notice version and contact metadata.")
    public static class PrivacyNoticeMetadata {
        public String version;
        public String privacyContact;
        public String grievanceContact;
        public String publicationStatus;
    }

    @Schema(name = "PrivacyRequestView", description = "Privacy request visible to the authenticated data principal.")
    public static class PrivacyRequestView {
        public String requestId;
        public String type;
        public String status;
        public LocalDateTime requestedAt;
        public LocalDateTime dueAt;
        public LocalDateTime resolvedAt;
        public String resolutionNote;
    }

    @Schema(name = "PrivacyRequestQueueItem", description = "Admin queue projection for a privacy request.")
    public static class PrivacyRequestQueueItem {
        public String requestId;
        public String userId;
        public String type;
        public String details;
        public String status;
        public LocalDateTime requestedAt;
        public LocalDateTime dueAt;
    }

    @Schema(name = "PrivacyRequestMutationResult", description = "Acknowledgement or state-transition result for a privacy request.")
    public static class PrivacyRequestMutationResult {
        public Boolean success;
        public String requestId;
        public String status;
        public String requestedAt;
        public String version;
        public Boolean acknowledged;
    }

    @Schema(name = "SellerRegistrationOtpSettingsView", description = "Current seller registration OTP channel settings and audit metadata.")
    public static class SellerRegistrationOtpSettingsView {
        public Boolean emailOtpEnabled;
        public Boolean mobileOtpEnabled;
        public String updatedBy;
        public LocalDateTime updatedAt;
    }

    @Schema(name = "BuyerProfileUpdateResult", description = "Buyer profile fields returned after root-admin update.")
    public static class BuyerProfileUpdateResult {
        public String userId;
        public String name;
        public String email;
        public String phone;
        public String locality;
        public String address;
        public String formattedAddress;
    }

    @Schema(name = "SellerRegistrationOtpPublicRequirements", description = "Public registration OTP channel requirements.")
    public static class SellerRegistrationOtpPublicRequirements {
        public Boolean emailOtpRequired;
        public Boolean mobileOtpRequired;
    }

}
