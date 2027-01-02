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

    @Schema(name = "SellerApplicationAuditRow", description = "Administrator-only seller application audit event, ordered newest first.")
    public static class SellerApplicationAuditRow {
        @Schema(description = "Stored audit actor", nullable = true) public String actor;
        @Schema(description = "Audit action", nullable = true) public String action;
        @Schema(description = "Stored audit details", nullable = true) public String details;
        @Schema(description = "Database audit timestamp", nullable = true) public LocalDateTime createdAt;
    }


    @Schema(name = "SystemHealthProbe", description = "Process liveness or database readiness response; fields differ by probe.")
    public static class SystemHealthProbe {
        @Schema(description = "Service identifier", example = "kuraliupdates-bazaar-api") public String service;
        @Schema(description = "UP or DEGRADED", allowableValues = {"UP", "DEGRADED"}) public String status;
        @Schema(description = "Present only on the process liveness endpoint", example = "liveness") public String probe;
        @Schema(description = "Render deployment commit; present only on readiness endpoints") public String commit;
        @Schema(description = "Database readiness; omitted on liveness", allowableValues = {"UP", "UNAVAILABLE"}) public String database;
        @Schema(description = "Unix epoch milliseconds") public Long timestamp;
    }


    @Schema(name = "AdminDiagnosticsView", description = "Read-only database, identity, table-count and Flyway diagnostics.")
    public static class AdminDiagnosticsView {
        @Schema(description = "UTC ISO-8601 inspection timestamp") public String checkedAt;
        public DiagnosticDatabase database;
        @Schema(description = "identity check in the admin diagnostics view response") public DiagnosticIdentityCheck identityCheck;
        @Schema(description = "Table aliases mapped to individual count results; aliases follow the server's fixed diagnostics table allow-list.")
        public Map<String, DiagnosticTableCount> tableCounts;
        @Schema(description = "Table aliases whose count queries failed") public List<String> tableCountErrors;
        public DiagnosticMigrations migrations;
        @Schema(description = "Business records are read-only; preset queries append an audit event", example = "true") public Boolean readOnly;
        @Schema(description = "True only for a root administrator when staging workspace is enabled") public Boolean databaseWorkspaceEnabled;
        @Schema(description = "Present only when an allowlisted diagnostic preset is requested") public DiagnosticQueryResult queryResult;
    }
    @Schema(name = "DiagnosticQueryResult", description = "Bounded server-selected metadata or aggregate result, never arbitrary SQL or private record rows.")
    public static class DiagnosticQueryResult {
        public String preset;
        public List<String> columns;
        public List<List<Object>> rows;
        public Boolean truncated;
        public Integer limit;
        public Boolean readOnly;
        public String checkedAt;
    }
    @Schema(name = "DiagnosticDatabase", description = "Connectivity and current Oracle schema.")
    public static class DiagnosticDatabase {
        @Schema(description = "UP or DEGRADED") public String status;
        @Schema(description = "Current schema, or UNKNOWN when unavailable") public String schema;
    }
    @Schema(name = "DiagnosticIdentityCheck", description = "Current authenticated administrator account lookup.")
    public static class DiagnosticIdentityCheck {
        @Schema(description = "Boolean lookup result or UNKNOWN if the identity is absent or lookup fails", oneOf = {Boolean.class, String.class})
        public Object currentAdminAccountPresent;
    }
    @Schema(name = "DiagnosticTableCount", description = "Per-table count result.")
    public static class DiagnosticTableCount {
        @Schema(description = "OK or ERROR") public String status;
        @Schema(description = "Row count; null if the query failed", nullable = true) public Long count;
    }
    @Schema(name = "DiagnosticMigrations", description = "Recent Flyway history and version 13 status.")
    public static class DiagnosticMigrations {
        @Schema(description = "OK or ERROR") public String historyStatus;
        @Schema(description = "On error only: NOT_FOUND, SCHEMA_MISMATCH, AMBIGUOUS or READ_FAILED") public String historyReason;
        @Schema(description = "At most ten most recently installed migrations; empty if history is unavailable") public List<DiagnosticMigrationRow> latest;
        @Schema(description = "SUCCESS, FAILED, NOT_FOUND or UNKNOWN") public String v13Status;
    }
    @Schema(name = "DiagnosticMigrationRow", description = "Flyway migration metadata.")
    public static class DiagnosticMigrationRow {
        @Schema(description = "Flyway version; may be null for unversioned entries", nullable = true) public String version;
        @Schema(description = "Migration description", nullable = true) public String description;
        @Schema(description = "Flyway success flag", nullable = true) public Boolean success;
        @Schema(description = "UTC ISO-8601 installation timestamp", nullable = true) public String installedOn;
    }


    @Schema(name = "AuthOtpSendResult", description = "OTP delivery acknowledgement.")
    public static class AuthOtpSendResult {
        @Schema(description = "Whether the request succeeded") public Boolean success;
        @Schema(description = "Delivery acknowledgement") public String message;
        @Schema(description = "Normalized email or phone") public String identifier;
        @Schema(description = "OTP delivery channel") public String type;
        @Schema(description = "OTP expiry interval") public Long expiresInSeconds;
        @Schema(description = "Minimum resend interval") public Long resendAfterSeconds;
    }

    @Schema(name = "AuthRegistrationCheckResult", description = "Registration identity and requested-role availability.")
    public static class AuthRegistrationCheckResult {
        @Schema(description = "Whether the request succeeded") public Boolean success;
        @Schema(description = "Whether the requested profile can be registered") public Boolean available;
        @Schema(description = "Whether the identity matches an existing account") public Boolean existingAccount;
        @Schema(description = "Registration guidance") public String message;
    }

    @Schema(name = "AuthSuccessResult", description = "Simple authentication operation acknowledgement.")
    public static class AuthSuccessResult {
        @Schema(description = "Whether the request succeeded") public Boolean success;
    }

    @Schema(name = "AuthLogoutResult", description = "Session logout acknowledgement.")
    public static class AuthLogoutResult {
        @Schema(description = "Whether the request succeeded") public Boolean success;
        @Schema(description = "Logout confirmation") public String message;
    }

    @Schema(name = "AuthPortalHandoffResult", description = "Short-lived one-time role portal handoff.")
    public static class AuthPortalHandoffResult {
        @Schema(description = "Whether the request succeeded") public Boolean success;
        @Schema(description = "One-time handoff code") public String code;
        @Schema(description = "Authorized target role") public String role;
        @Schema(description = "Handoff expiry interval") public Long expiresInSeconds;
    }

    @Schema(name = "AuthRolesResult", description = "Registered account roles.")
    public static class AuthRolesResult {
        @Schema(description = "Whether the request succeeded") public Boolean success;
        @Schema(description = "Registered roles") public List<String> roles;
    }

    @Schema(name = "AuthOnboardingResult", description = "Onboarding status for the selected role.")
    public static class AuthOnboardingResult {
        @Schema(description = "Whether the request succeeded") public Boolean success;
        @Schema(description = "Selected role") public String role;
        @Schema(description = "Current onboarding status") public String status;
    }

    @Schema(name = "AuthSessionResult", description = "Authenticated session response. Token is omitted for first-party browser origins.")
    public static class AuthSessionResult {
        @Schema(description = "Whether the request succeeded") public Boolean success;
        @Schema(description = "Whether the session is authenticated") public Boolean authenticated;
        @Schema(description = "Legacy non-browser bearer token; omitted for first-party browser origins") public String token;
        @Schema(description = "Authenticated user profile") public com.kuraliupdates.bazaar.dto.auth.UserResponse user;
        @Schema(description = "Saved buyer addresses") public List<com.kuraliupdates.bazaar.dto.address.AddressResponse> addresses;
        @Schema(description = "Registered roles on handoff redemption") public List<String> roles;
        @Schema(description = "Redeemed target role") public String role;
        @Schema(description = "OTP authentication message") public String message;
    }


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
        @Schema(name = "LEDGER_ID", description = "Ledger entry identifier") public String ledgerId;
        @Schema(name = "ORDER_ID", description = "Source order identifier") public String orderId;
        @Schema(name = "ENTRY_TYPE", description = "COMMISSION, REVERSAL or charge type") public String entryType;
        @Schema(name = "BASIS_AMOUNT", description = "Commission or fee calculation basis") public BigDecimal basisAmount;
        @Schema(name = "RATE", description = "Applied fee rate, when percentage-based") public BigDecimal rate;
        @Schema(name = "AMOUNT", description = "Ledger/charge amount") public BigDecimal amount;
        @Schema(name = "DESCRIPTION", description = "Charge description") public String description;
        @Schema(name = "CREATED_AT", description = "Charge creation timestamp") public LocalDateTime createdAt;
        @Schema(name = "SUBTOTAL", description = "Order subtotal when the source is an order") public BigDecimal subtotal;
        @Schema(name = "DELIVERY_FEE", description = "Order delivery fee when the source is an order") public BigDecimal deliveryFee;
        @Schema(name = "TOTAL_AMOUNT", description = "Order total when the source is an order") public BigDecimal totalAmount;
        @Schema(name = "PAYMENT_STATUS", description = "Order payment state when available") public String paymentStatus;
    }

    @Schema(name = "SellerPrepaidTopupView", description = "Seller prepaid top-up submission and review state.")
    public static class SellerPrepaidTopupView {
        @Schema(name = "TOPUP_ID", description = "Top-up identifier") public String topupId;
        @Schema(name = "SELLER_ID", description = "Seller identifier") public String sellerId;
        @Schema(name = "STORE_NAME", description = "Seller store name") public String storeName;
        @Schema(name = "AMOUNT", description = "Submitted top-up amount") public BigDecimal amount;
        @Schema(name = "PAYMENT_METHOD", description = "UPI or bank transfer") public String paymentMethod;
        @Schema(name = "PAYMENT_REFERENCE", description = "Submitted UTR/transaction reference") public String paymentReference;
        @Schema(name = "STATUS", description = "PENDING, VERIFIED or REJECTED") public String status;
        @Schema(name = "SELLER_NOTE", description = "Seller note") public String sellerNote;
        @Schema(name = "REVIEW_NOTE", description = "Admin review note") public String reviewNote;
        @Schema(name = "REVIEW_STATE", description = "PENDING, INFO_REQUESTED or RESUBMITTED") public String reviewState;
        @Schema(name = "INFO_REQUEST_NOTE", description = "Requested clarification") public String infoRequestNote;
        @Schema(name = "SUBMITTED_AT", description = "Top-up submission timestamp") public LocalDateTime submittedAt;
        @Schema(name = "REVIEWED_AT", description = "Admin review timestamp") public LocalDateTime reviewedAt;
    }

    @Schema(name = "SellerPrepaidLedgerEntryView", description = "Seller prepaid ledger credit/debit entry.")
    public static class SellerPrepaidLedgerEntryView {
        @Schema(name = "ENTRY_ID", description = "Prepaid ledger entry identifier") public String entryId;
        @Schema(name = "ENTRY_TYPE", description = "CREDIT or DEBIT") public String entryType;
        @Schema(name = "AMOUNT", description = "Ledger amount") public BigDecimal amount;
        @Schema(name = "REFERENCE_ID", description = "Source reference") public String referenceId;
        @Schema(name = "DESCRIPTION", description = "Ledger description") public String description;
        @Schema(name = "CREATED_AT", description = "Ledger entry timestamp") public LocalDateTime createdAt;
    }

    @Schema(name = "SellerBillingInvoiceSummaryView", description = "Seller billing invoice summary with credit/debit note adjustments.")
    public static class SellerBillingInvoiceSummaryView {
        @Schema(name = "INVOICE_ID", description = "Invoice identifier") public String invoiceId;
        @Schema(name = "PERIOD_START", description = "Billing period start date") public LocalDate periodStart;
        @Schema(name = "PERIOD_END", description = "Billing period end date") public LocalDate periodEnd;
        @Schema(name = "SUBTOTAL", description = "Commercial statement subtotal") public BigDecimal subtotal;
        @Schema(name = "TAX_AMOUNT", description = "Tax amount; null where tax has not been assessed") public BigDecimal taxAmount;
        @Schema(name = "TOTAL_AMOUNT", description = "Statement total") public BigDecimal totalAmount;
        @Schema(name = "PAID_AMOUNT", description = "Amount allocated/paid") public BigDecimal paidAmount;
        @Schema(name = "CREDIT_NOTE_AMOUNT", description = "Issued credit note total") public BigDecimal creditNoteAmount;
        @Schema(name = "DEBIT_NOTE_AMOUNT", description = "Issued debit note total") public BigDecimal debitNoteAmount;
        @Schema(name = "OUTSTANDING_AMOUNT", description = "Outstanding after paid amount and issued notes") public BigDecimal outstandingAmount;
        @Schema(name = "DOCUMENT_TYPE", description = "COMMERCIAL_STATEMENT") public String documentType;
        @Schema(name = "TAX_STATUS", description = "Tax assessment state") public String taxStatus;
        @Schema(name = "STATUTORY_ENABLED", description = "Numeric statutory-document flag") public Integer statutoryEnabled;
        @Schema(name = "ISSUER_TYPE", description = "Issuer classification") public String issuerType;
        @Schema(name = "STATUS", description = "Invoice status") public String status;
        @Schema(name = "DUE_DATE", description = "Invoice due date") public LocalDate dueDate;
        @Schema(name = "ISSUED_AT", description = "Invoice issue timestamp") public LocalDateTime issuedAt;
    }

    @Schema(name = "SellerBillingInvoiceLineView", description = "Source-backed commercial statement line; it does not imply a statutory tax invoice.")
    public static class SellerBillingInvoiceLineView {
        @Schema(name = "SOURCE_TYPE", description = "Source ledger/charge category") public String sourceType;
        @Schema(name = "SOURCE_ID", description = "Source ledger/charge identifier") public String sourceId;
        @Schema(name = "ORDER_ID", description = "Related order identifier") public String orderId;
        @Schema(name = "DESCRIPTION", description = "Commercial statement line description") public String description;
        @Schema(name = "BASIS_AMOUNT", description = "Source fee/commission basis") public BigDecimal basisAmount;
        @Schema(name = "RATE", description = "Applied rate when applicable") public BigDecimal rate;
        @Schema(name = "LINE_AMOUNT", description = "Line amount") public BigDecimal lineAmount;
        @Schema(name = "TAX_CATEGORY_CODE", description = "Tax category code") public String taxCategoryCode;
        @Schema(name = "TAX_STATUS", description = "Tax assessment state") public String taxStatus;
        @Schema(name = "TAXABLE_BASIS_AMOUNT", description = "Taxable basis when assessed") public BigDecimal taxableBasisAmount;
        @Schema(name = "CGST_AMOUNT", description = "Central GST component") public BigDecimal cgstAmount;
        @Schema(name = "SGST_AMOUNT", description = "State GST component") public BigDecimal sgstAmount;
        @Schema(name = "IGST_AMOUNT", description = "Integrated GST component") public BigDecimal igstAmount;
        @Schema(name = "CESS_AMOUNT", description = "Cess component") public BigDecimal cessAmount;
        @Schema(name = "TAX_RULE_ID", description = "Applied tax rule identifier") public String taxRuleId;
    }

    @Schema(name = "SellerBillingSummaryView", description = "Seller billing balance, verified charges, prepaid ledger, top-ups and invoices.")
    public static class SellerBillingSummaryView {
        @Schema(description = "Seller account identifier") public String sellerId;
        @Schema(description = "Currency code, currently INR") public String currency;
        @Schema(description = "Available seller prepaid balance") public BigDecimal prepaidBalance;
        @Schema(description = "Verified top-up credits received") public BigDecimal prepaidReceived;
        @Schema(description = "Total prepaid ledger credits including restorations") public BigDecimal prepaidCreditTotal;
        @Schema(description = "Credits restored from issued credit notes") public BigDecimal prepaidRestored;
        @Schema(description = "Prepaid ledger debits consumed") public BigDecimal prepaidConsumed;
        @Schema(description = "Prepaid credit available after current platform charges") public BigDecimal availableCredit;
        @Schema(description = "Net amount still due after prepaid credit") public BigDecimal outstandingAmount;
        @Schema(description = "Net commission and reversal total") public BigDecimal commissionNet;
        @Schema(description = "Issued subscription invoice total") public BigDecimal subscriptionOutstanding;
        @Schema(description = "Gross commercial charges and invoice due before prepaid balance") public BigDecimal grossDue;
        @Schema(description = "Source order commission/reversal and platform fee ledger rows") public List<SellerBillingOrderChargeView> orderCharges;
        @Schema(description = "Seller prepaid top-up submissions and review state") public List<SellerPrepaidTopupView> topups;
        @Schema(description = "Recent prepaid ledger entries") public List<SellerPrepaidLedgerEntryView> prepaidLedger;
        @Schema(description = "Seller commercial statement invoices") public List<SellerBillingInvoiceSummaryView> invoices;
        @Schema(description = "CONFIGURED or NOT_CONFIGURED") public String platformFeeStatus;
        @Schema(description = "Billing safety and fee scope notice") public String notice;
    }

    @Schema(name = "SellerBillingInvoiceDetailView", description = "Seller invoice header and immutable commercial statement lines.")
    public static class SellerBillingInvoiceDetailView {
        @Schema(description = "Invoice header projection; SQL column labels are uppercase") public SellerBillingInvoiceSummaryView invoice;
        @Schema(description = "Source-derived commercial statement lines; SQL column labels are uppercase") public List<SellerBillingInvoiceLineView> lines;
    }

    @Schema(name = "SellerBillingPaymentInstructionView", description = "Active admin-published seller payment instructions; account data is masked.")
    public static class SellerBillingPaymentInstructionView {
        @Schema(name = "INSTRUCTION_ID", description = "Payment instruction identifier") public String instructionId;
        @Schema(name = "PAYMENT_METHOD", description = "UPI or BANK_TRANSFER") public String paymentMethod;
        @Schema(name = "DISPLAY_LABEL", description = "Buyer/seller-facing instruction label") public String displayLabel;
        @Schema(name = "PAYEE_NAME", description = "Payee name") public String payeeName;
        @Schema(name = "UPI_ID", description = "UPI payee ID when method is UPI") public String upiId;
        @Schema(name = "BANK_NAME", description = "Bank name when method is bank transfer") public String bankName;
        @Schema(name = "ACCOUNT_NUMBER_MASKED", description = "Masked account number") public String accountNumberMasked;
        @Schema(name = "IFSC", description = "Bank IFSC") public String ifsc;
        @Schema(name = "INSTRUCTION_TEXT", description = "Payment instruction text") public String instructionText;
    }

    @Schema(name = "SellerBillingPaymentInstructionSaveResult", description = "Saved seller billing payment instruction.")
    public static class SellerBillingPaymentInstructionSaveResult {
        @Schema(description = "Saved payment instruction identifier") public String instructionId;
        @Schema(description = "Whether the instruction is active") public Boolean active;
    }

    @Schema(name = "SellerPrepaidTopupSubmitResult", description = "Submitted seller prepaid top-up; balance is not credited until admin verification.")
    public static class SellerPrepaidTopupSubmitResult {
        @Schema(description = "Submitted top-up identifier") public String topupId;
        @Schema(description = "Initial top-up status; PENDING until admin verification") public String status;
        @Schema(description = "Buyer/seller-facing verification notice") public String message;
    }

    @Schema(name = "SellerPrepaidTopupDecisionResult", description = "Admin top-up review result and prepaid credit outcome.")
    public static class SellerPrepaidTopupDecisionResult {
        @Schema(description = "Reviewed top-up identifier") public String topupId;
        @Schema(description = "VERIFIED or REJECTED") public String status;
        @Schema(description = "Whether the verified amount was credited to the prepaid ledger") public Boolean prepaidCredited;
        @Schema(description = "Admin review note") public String reviewNote;
    }

    @Schema(name = "SellerPrepaidTopupProofResult", description = "Uploaded top-up payment proof metadata.")
    public static class SellerPrepaidTopupProofResult {
        @Schema(description = "Stored proof identifier") public String proofId;
        @Schema(description = "SHA-256 digest of the uploaded proof") public String sha256;
        @Schema(description = "Proof file size in bytes") public Integer size;
        @Schema(description = "UPLOAD state") public String status;
    }

    @Schema(name = "SellerPrepaidTopupReviewStateResult", description = "Top-up information request or seller resubmission state.")
    public static class SellerPrepaidTopupReviewStateResult {
        @Schema(description = "Top-up identifier") public String topupId;
        @Schema(description = "INFO_REQUESTED or RESUBMITTED") public String reviewState;
    }

    @Schema(name = "SellerPrepaidAdjustmentResult", description = "Admin credit/debit adjustment written to the seller prepaid ledger.")
    public static class SellerPrepaidAdjustmentResult {
        @Schema(description = "Admin adjustment identifier") public String adjustmentId;
        @Schema(description = "Prepaid ledger entry identifier") public String entryId;
        @Schema(description = "CREDIT or DEBIT") public String direction;
        @Schema(description = "Adjustment amount") public BigDecimal amount;
    }

    @Schema(name = "SellerBillingCreditNoteResult", description = "Issued credit note and resulting prepaid restoration/outstanding balance.")
    public static class SellerBillingCreditNoteResult {
        @Schema(description = "Issued credit note identifier") public String creditNoteId;
        @Schema(description = "Invoice identifier") public String invoiceId;
        @Schema(description = "Credit note amount") public BigDecimal amount;
        @Schema(description = "Amount restored to seller prepaid balance") public BigDecimal prepaidRestored;
        @Schema(description = "Invoice outstanding after credit note") public BigDecimal outstandingAmount;
        @Schema(description = "ISSUED") public String status;
        @Schema(description = "Whether the response represents a previously recorded idempotent request") public Boolean idempotentReplay;
        @Schema(description = "Credit note processing notice") public String message;
    }

    @Schema(name = "SellerBillingInvoiceGenerationResult", description = "Monthly invoice generation counts and created invoice identifiers.")
    public static class SellerBillingInvoiceGenerationResult {
        @Schema(description = "Billing period start") public LocalDate periodStart;
        @Schema(description = "Billing period end") public LocalDate periodEnd;
        @Schema(description = "Number of invoices created") public Integer created;
        @Schema(description = "Number of sellers skipped") public Integer skipped;
        @Schema(description = "Identifiers of invoices created in this run") public List<String> invoiceIds;
    }


    @Schema(name = "SellerPlatformFeeDraftResult", description = "Effective-dated seller platform-fee draft; remains inactive until separately reviewed.")
    public static class SellerPlatformFeeDraftResult {
        @Schema(description = "Seller identifier") public String sellerId;
        @Schema(description = "Effective-dated fee rule identifier") public String ruleId;
        @Schema(description = "FIXED or PERCENTAGE") public String model;
        @Schema(description = "Proposed fee amount or percentage") public BigDecimal value;
        @Schema(description = "Effective date") public LocalDate effectiveFrom;
        @Schema(description = "DRAFT until separately reviewed") public String reviewStatus;
        @Schema(description = "Whether the proposal is approved") public Boolean approved;
        @Schema(description = "Whether the rule is active") public Boolean active;
        @Schema(description = "Notice that draft remains inactive pending review") public String notice;
    }


    @Schema(name = "AdminFinancialDraftResult", description = "Inactive financial configuration draft; approval is separate from activation.")
    public static class AdminFinancialDraftResult {
        @Schema(description = "Draft identifier") public String configurationId;
        @Schema(description = "Financial configuration category") public String configurationType;
        @Schema(description = "DRAFT on creation") public String reviewStatus;
        @Schema(description = "Whether professional review approved the draft") public Boolean approved;
        @Schema(description = "Whether the configuration is active") public Boolean active;
    }

    @Schema(name = "AdminSellerTaxProfileDraftResult", description = "Inactive seller tax profile version; no tax treatment is activated by this response.")
    public static class AdminSellerTaxProfileDraftResult {
        @Schema(description = "Tax profile version identifier") public String profileVersionId;
        @Schema(description = "Seller identifier") public String sellerId;
        @Schema(description = "Requested seller tax regime") public String taxRegime;
        @Schema(description = "DRAFT on creation") public String reviewStatus;
        @Schema(description = "Approval state") public Boolean approved;
        @Schema(description = "Activation state") public Boolean active;
        @Schema(description = "Explanation of inactive draft behavior") public String notice;
    }

    @Schema(name = "AdminFinancialDecisionResult", description = "Financial draft review decision; approval does not activate rules.")
    public static class AdminFinancialDecisionResult {
        @Schema(description = "Reviewed draft identifier") public String configurationId;
        @Schema(description = "Financial configuration category") public String configurationType;
        @Schema(description = "APPROVED or REJECTED") public String reviewStatus;
        @Schema(description = "Approval state") public Boolean approved;
        @Schema(description = "Activation state; remains false") public Boolean active;
        @Schema(description = "True only when repeating an already recorded decision") public Boolean idempotentReplay;
        @Schema(description = "Inactive rule explanation on a new decision") public String notice;
    }


    @Schema(name = "AdminTaxRuleRow", description = "Uppercase JDBC column labels from the financial configuration directory.")
    public static class AdminTaxRuleRow {
        @Schema(description = "tax rule id") public String TAX_RULE_ID;
        @Schema(description = "tax category code") public String TAX_CATEGORY_CODE;
        @Schema(description = "charge code") public String CHARGE_CODE;
        @Schema(description = "component type") public String COMPONENT_TYPE;
        @Schema(description = "supply type") public String SUPPLY_TYPE;
        @Schema(description = "tax applicability") public String TAX_APPLICABILITY;
        @Schema(description = "tax rate") public BigDecimal TAX_RATE;
        @Schema(description = "price mode") public String PRICE_MODE;
        @Schema(description = "jurisdiction mode") public String JURISDICTION_MODE;
        @Schema(description = "effective from") public LocalDate EFFECTIVE_FROM;
        @Schema(description = "effective to") public LocalDate EFFECTIVE_TO;
        @Schema(description = "approved") public Integer APPROVED;
        @Schema(description = "active") public Integer ACTIVE;
        @Schema(description = "review status") public String REVIEW_STATUS;
        @Schema(description = "change reason") public String CHANGE_REASON;
        @Schema(description = "evidence reference") public String EVIDENCE_REFERENCE;
        @Schema(description = "approved by") public String APPROVED_BY;
        @Schema(description = "approved at") public LocalDateTime APPROVED_AT;
        @Schema(description = "created by") public String CREATED_BY;
        @Schema(description = "created at") public LocalDateTime CREATED_AT;
    }

    @Schema(name = "AdminBuyerFeeRuleRow", description = "Uppercase JDBC column labels from the financial configuration directory.")
    public static class AdminBuyerFeeRuleRow {
        @Schema(description = "rule id") public String RULE_ID;
        @Schema(description = "scope") public String SCOPE;
        @Schema(description = "scope reference") public String SCOPE_REFERENCE;
        @Schema(description = "fee model") public String FEE_MODEL;
        @Schema(description = "fee value") public BigDecimal FEE_VALUE;
        @Schema(description = "fee basis") public String FEE_BASIS;
        @Schema(description = "tax category code") public String TAX_CATEGORY_CODE;
        @Schema(description = "effective from") public LocalDate EFFECTIVE_FROM;
        @Schema(description = "effective to") public LocalDate EFFECTIVE_TO;
        @Schema(description = "approved") public Integer APPROVED;
        @Schema(description = "active") public Integer ACTIVE;
        @Schema(description = "review status") public String REVIEW_STATUS;
        @Schema(description = "change reason") public String CHANGE_REASON;
        @Schema(description = "evidence reference") public String EVIDENCE_REFERENCE;
        @Schema(description = "approved by") public String APPROVED_BY;
        @Schema(description = "approved at") public LocalDateTime APPROVED_AT;
        @Schema(description = "updated by") public String UPDATED_BY;
        @Schema(description = "updated at") public LocalDateTime UPDATED_AT;
    }

    @Schema(name = "AdminSellerFeeRuleRow", description = "Uppercase JDBC column labels from the financial configuration directory.")
    public static class AdminSellerFeeRuleRow {
        @Schema(description = "rule id") public String RULE_ID;
        @Schema(description = "seller id") public String SELLER_ID;
        @Schema(description = "fee model") public String FEE_MODEL;
        @Schema(description = "fee value") public BigDecimal FEE_VALUE;
        @Schema(description = "effective from") public LocalDate EFFECTIVE_FROM;
        @Schema(description = "active") public Integer ACTIVE;
        @Schema(description = "approved") public Integer APPROVED;
        @Schema(description = "review status") public String REVIEW_STATUS;
        @Schema(description = "change reason") public String CHANGE_REASON;
        @Schema(description = "evidence reference") public String EVIDENCE_REFERENCE;
        @Schema(description = "approved by") public String APPROVED_BY;
        @Schema(description = "approved at") public LocalDateTime APPROVED_AT;
        @Schema(description = "updated by") public String UPDATED_BY;
        @Schema(description = "updated at") public LocalDateTime UPDATED_AT;
    }

    @Schema(name = "AdminSellerTaxProfileRow", description = "Uppercase JDBC column labels from the financial configuration directory.")
    public static class AdminSellerTaxProfileRow {
        @Schema(description = "profile version id") public String PROFILE_VERSION_ID;
        @Schema(description = "seller id") public String SELLER_ID;
        @Schema(description = "store name") public String STORE_NAME;
        @Schema(description = "tax regime") public String TAX_REGIME;
        @Schema(description = "legal name") public String LEGAL_NAME;
        @Schema(description = "state code") public String STATE_CODE;
        @Schema(description = "place of supply") public String PLACE_OF_SUPPLY;
        @Schema(description = "effective from") public LocalDate EFFECTIVE_FROM;
        @Schema(description = "effective to") public LocalDate EFFECTIVE_TO;
        @Schema(description = "approved") public Integer APPROVED;
        @Schema(description = "active") public Integer ACTIVE;
        @Schema(description = "review status") public String REVIEW_STATUS;
        @Schema(description = "change reason") public String CHANGE_REASON;
        @Schema(description = "evidence reference") public String EVIDENCE_REFERENCE;
        @Schema(description = "created by") public String CREATED_BY;
        @Schema(description = "created at") public LocalDateTime CREATED_AT;
        @Schema(description = "approved by") public String APPROVED_BY;
        @Schema(description = "approved at") public LocalDateTime APPROVED_AT;
    }

    @Schema(name = "AdminKuTaxProfileRow", description = "Uppercase JDBC column labels from the financial configuration directory.")
    public static class AdminKuTaxProfileRow {
        @Schema(description = "profile id") public String PROFILE_ID;
        @Schema(description = "profile key") public String PROFILE_KEY;
        @Schema(description = "effective from") public LocalDate EFFECTIVE_FROM;
        @Schema(description = "effective to") public LocalDate EFFECTIVE_TO;
        @Schema(description = "legal entity name") public String LEGAL_ENTITY_NAME;
        @Schema(description = "registration status") public String REGISTRATION_STATUS;
        @Schema(description = "place of supply") public String PLACE_OF_SUPPLY;
        @Schema(description = "state code") public String STATE_CODE;
        @Schema(description = "invoice series prefix") public String INVOICE_SERIES_PREFIX;
        @Schema(description = "einvoice assessment") public String EINVOICE_ASSESSMENT;
        @Schema(description = "eway bill assessment") public String EWAY_BILL_ASSESSMENT;
        @Schema(description = "approved") public Integer APPROVED;
        @Schema(description = "active") public Integer ACTIVE;
        @Schema(description = "review status") public String REVIEW_STATUS;
        @Schema(description = "change reason") public String CHANGE_REASON;
        @Schema(description = "evidence reference") public String EVIDENCE_REFERENCE;
        @Schema(description = "approved by") public String APPROVED_BY;
        @Schema(description = "approved at") public LocalDateTime APPROVED_AT;
        @Schema(description = "updated by") public String UPDATED_BY;
        @Schema(description = "updated at") public LocalDateTime UPDATED_AT;
    }

    @Schema(name = "AdminDeliveryClassificationRow", description = "Uppercase JDBC column labels from the financial configuration directory.")
    public static class AdminDeliveryClassificationRow {
        @Schema(description = "classification id") public String CLASSIFICATION_ID;
        @Schema(description = "classification key") public String CLASSIFICATION_KEY;
        @Schema(description = "effective from") public LocalDate EFFECTIVE_FROM;
        @Schema(description = "effective to") public LocalDate EFFECTIVE_TO;
        @Schema(description = "supplier model") public String SUPPLIER_MODEL;
        @Schema(description = "collector") public String COLLECTOR;
        @Schema(description = "beneficiary") public String BENEFICIARY;
        @Schema(description = "revenue recognition") public String REVENUE_RECOGNITION;
        @Schema(description = "delivery price mode") public String DELIVERY_PRICE_MODE;
        @Schema(description = "supplier reference") public String SUPPLIER_REFERENCE;
        @Schema(description = "service tax category code") public String SERVICE_TAX_CATEGORY_CODE;
        @Schema(description = "service classification code") public String SERVICE_CLASSIFICATION_CODE;
        @Schema(description = "approved") public Integer APPROVED;
        @Schema(description = "active") public Integer ACTIVE;
        @Schema(description = "review status") public String REVIEW_STATUS;
        @Schema(description = "change reason") public String CHANGE_REASON;
        @Schema(description = "evidence reference") public String EVIDENCE_REFERENCE;
        @Schema(description = "approved by") public String APPROVED_BY;
        @Schema(description = "approved at") public LocalDateTime APPROVED_AT;
        @Schema(description = "updated by") public String UPDATED_BY;
        @Schema(description = "updated at") public LocalDateTime UPDATED_AT;
    }

    @Schema(name = "AdminFinancialAuditRow", description = "Uppercase JDBC column labels from the financial configuration directory.")
    public static class AdminFinancialAuditRow {
        @Schema(description = "audit id") public String AUDIT_ID;
        @Schema(description = "configuration type") public String CONFIGURATION_TYPE;
        @Schema(description = "configuration id") public String CONFIGURATION_ID;
        @Schema(description = "action") public String ACTION;
        @Schema(description = "actor") public String ACTOR;
        @Schema(description = "reason") public String REASON;
        @Schema(description = "evidence reference") public String EVIDENCE_REFERENCE;
        @Schema(description = "safe state json") public String SAFE_STATE_JSON;
        @Schema(description = "created at") public LocalDateTime CREATED_AT;
    }

    @Schema(name = "AdminFinancialConfigurationDirectory", description = "Read-only financial configuration directory. Approval is not activation.")
    public static class AdminFinancialConfigurationDirectory {
        @Schema(description = "Most recent 100 tax rules") public List<AdminTaxRuleRow> taxRules;
        @Schema(description = "Most recent 100 buyer fee rules") public List<AdminBuyerFeeRuleRow> buyerPlatformFeeRules;
        @Schema(description = "Most recent 100 seller fee rules") public List<AdminSellerFeeRuleRow> sellerPlatformFeeRules;
        @Schema(description = "Most recent 100 seller tax profiles") public List<AdminSellerTaxProfileRow> sellerTaxProfiles;
        @Schema(description = "Most recent 50 KU tax profiles") public List<AdminKuTaxProfileRow> kuTaxProfiles;
        @Schema(description = "Most recent 50 delivery classifications") public List<AdminDeliveryClassificationRow> deliveryClassifications;
        @Schema(description = "Most recent 100 financial audit records") public List<AdminFinancialAuditRow> audit;
        @Schema(description = "Configured KU delivery commission rate, null when unconfigured") public BigDecimal deliveryCommissionRate;
        @Schema(description = "CONFIGURED or UNCONFIGURED") public String deliveryCommissionStatus;
        @Schema(description = "Financial rule activation is disabled") public Boolean activationEnabled;
        @Schema(description = "Approval and activation notice") public String notice;
    }




    @Schema(name = "BuyerDeliveryEstimateResult")
    public static class BuyerDeliveryEstimateResult {
        @Schema(description = "Configured estimate in minutes; zero when unconfigured") public Integer estimatedDeliveryMins;
    }

    @Schema(name = "DeliveryRouteSummary")
    public static class DeliveryRouteSummary {
        @Schema(description = "route id in the delivery route summary response") public String routeId;
        @Schema(description = "Current status in the delivery route summary response") public String status;
        @Schema(description = "total distance km in the delivery route summary response") public BigDecimal totalDistanceKm;
        @Schema(description = "revision in the delivery route summary response") public Integer revision;
        @Schema(description = "Creation timestamp in the delivery route summary response") public LocalDateTime createdAt;
        @Schema(description = "started at in the delivery route summary response") public LocalDateTime startedAt;
    }

    @Schema(name = "DeliveryRouteStop")
    public static class DeliveryRouteStop {
        @Schema(description = "stop id in the delivery route stop response") public String stopId;
        @Schema(description = "sequence in the delivery route stop response") public Integer sequence;
        @Schema(description = "type in the delivery route stop response") public String type;
        @Schema(description = "Order identifier in the delivery route stop response") public String orderId;
        @Schema(description = "buyer order key in the delivery route stop response") public String buyerOrderKey;
        @Schema(description = "label in the delivery route stop response") public String label;
        @Schema(description = "address in the delivery route stop response") public String address;
        @Schema(description = "locality in the delivery route stop response") public String locality;
        @Schema(description = "latitude in the delivery route stop response") public BigDecimal latitude;
        @Schema(description = "longitude in the delivery route stop response") public BigDecimal longitude;
        @Schema(description = "Current status in the delivery route stop response") public String status;
        @Schema(description = "completed at in the delivery route stop response") public LocalDateTime completedAt;
    }

    @Schema(name = "DeliveryRouteOrder")
    public static class DeliveryRouteOrder {
        @Schema(description = "Order identifier in the delivery route order response") public String orderId;
        @Schema(description = "buyer order key in the delivery route order response") public String buyerOrderKey;
        @Schema(description = "Current status in the delivery route order response") public String status;
        @Schema(description = "checkout group id in the delivery route order response") public String checkoutGroupId;
        @Schema(description = "estimated delivery mins in the delivery route order response") public Integer estimatedDeliveryMins;
        @Schema(description = "placed at in the delivery route order response") public LocalDateTime placedAt;
    }

    @Schema(name = "DeliveryCurrentRouteResult", description = "Active rider route; route is absent when inactive.")
    public static class DeliveryCurrentRouteResult {
        @Schema(description = "Whether the record is active in the delivery current route result response") public Boolean active;
        @Schema(description = "route in the delivery current route result response") public DeliveryRouteSummary route;
        @Schema(description = "stops in the delivery current route result response") public List<DeliveryRouteStop> stops;
        @Schema(description = "orders in the delivery current route result response") public List<DeliveryRouteOrder> orders;
    }

    @Schema(name = "DeliveryOtpResendResult")
    public static class DeliveryOtpResendResult {
        @Schema(description = "Whether the operation succeeded in the delivery otp resend result response") public Boolean success;
        @Schema(description = "Response message in the delivery otp resend result response") public String message;
    }

    @Schema(name = "DeliveryOtpVerificationResult")
    public static class DeliveryOtpVerificationResult {
        @Schema(description = "Whether the operation succeeded in the delivery otp verification result response") public Boolean success;
        @Schema(description = "Response message in the delivery otp verification result response") public String message;
        @Schema(description = "completed orders in the delivery otp verification result response") public Integer completedOrders;
    }



    @Schema(name = "BuyerOrderAdjustmentView", description = "Buyer-owned unavailable-item adjustment and masked refund status; no full destination or seller-only fields.")
    public static class BuyerOrderAdjustmentView {
        @Schema(description = "batch id in the buyer order adjustment view response") public String batchId;
        @Schema(description = "Order identifier in the buyer order adjustment view response") public String orderId;
        @Schema(description = "Current status in the buyer order adjustment view response") public String status;
        @Schema(description = "payment method in the buyer order adjustment view response") public String paymentMethod;
        @Schema(description = "item value removed in the buyer order adjustment view response") public BigDecimal itemValueRemoved;
        @Schema(description = "delivery fee refund in the buyer order adjustment view response") public BigDecimal deliveryFeeRefund;
        @Schema(description = "refund amount in the buyer order adjustment view response") public BigDecimal refundAmount;
        @Schema(description = "adjusted total amount in the buyer order adjustment view response") public BigDecimal adjustedTotalAmount;
        @Schema(description = "destination masked in the buyer order adjustment view response") public String destinationMasked;
        @Schema(description = "refund reference in the buyer order adjustment view response") public String refundReference;
        @Schema(description = "reason in the buyer order adjustment view response") public String reason;
        @Schema(description = "Creation timestamp in the buyer order adjustment view response") public LocalDateTime createdAt;
        @Schema(description = "Last update timestamp in the buyer order adjustment view response") public LocalDateTime updatedAt;
        @Schema(description = "Response items in the buyer order adjustment view response") public List<SellerOrderAdjustmentItemView> items;
    }


    @Schema(name = "NegotiationChatResult")
    public static class NegotiationChatResult {
        @Schema(description = "Identifier in the negotiation chat result response") public String id;
        @Schema(description = "product id in the negotiation chat result response") public String productId;
        @Schema(description = "product title in the negotiation chat result response") public String productTitle;
        @Schema(description = "product image in the negotiation chat result response") public String productImage;
        @Schema(description = "Seller identifier in the negotiation chat result response") public String sellerId;
        @Schema(description = "seller name in the negotiation chat result response") public String sellerName;
        @Schema(description = "seller status in the negotiation chat result response") public String sellerStatus;
        @Schema(description = "seller locality in the negotiation chat result response") public String sellerLocality;
        @Schema(description = "buyer name in the negotiation chat result response") public String buyerName;
        @Schema(description = "buyer email in the negotiation chat result response") public String buyerEmail;
        @Schema(description = "current agreed price in the negotiation chat result response") public BigDecimal currentAgreedPrice;
        @Schema(description = "current agreed offer id in the negotiation chat result response") public String currentAgreedOfferId;
        @Schema(description = "bargain status in the negotiation chat result response") public String bargainStatus;
        @Schema(description = "expires at in the negotiation chat result response") public LocalDateTime expiresAt;
        @Schema(description = "original price in the negotiation chat result response") public BigDecimal originalPrice;
        @Schema(description = "last updated in the negotiation chat result response") public String lastUpdated;
        @Schema(description = "Present on conversation detail responses")
        public List<NegotiationMessageResult> messages;
    }

    @Schema(name = "NegotiationMessageResult")
    public static class NegotiationMessageResult {
        @Schema(description = "Identifier in the negotiation message result response") public String id;
        @Schema(description = "chat id in the negotiation message result response") public String chatId;
        @Schema(description = "sender role in the negotiation message result response") public String senderRole;
        @Schema(description = "sender name in the negotiation message result response") public String senderName;
        @Schema(description = "text in the negotiation message result response") public String text;
        @Schema(description = "timestamp in the negotiation message result response") public String timestamp;
        @Schema(description = "offer in the negotiation message result response") public NegotiationOfferResult offer;
    }

    @Schema(name = "NegotiationOfferResult")
    public static class NegotiationOfferResult {
        @Schema(description = "Identifier in the negotiation offer result response") public String id;
        @Schema(description = "product id in the negotiation offer result response") public String productId;
        @Schema(description = "product title in the negotiation offer result response") public String productTitle;
        @Schema(description = "product image in the negotiation offer result response") public String productImage;
        @Schema(description = "original price in the negotiation offer result response") public BigDecimal originalPrice;
        @Schema(description = "offered price in the negotiation offer result response") public BigDecimal offeredPrice;
        @Schema(description = "sender role in the negotiation offer result response") public String senderRole;
        @Schema(description = "quantity in the negotiation offer result response") public Integer quantity;
        @Schema(description = "Current status in the negotiation offer result response") public String status;
    }

    @Schema(name = "NegotiationNotificationResult")
    public static class NegotiationNotificationResult {
        @Schema(description = "Identifier in the negotiation notification result response") public String id;
        @Schema(description = "chat id in the negotiation notification result response") public String chatId;
        @Schema(description = "event type in the negotiation notification result response") public String eventType;
        @Schema(description = "Response message in the negotiation notification result response") public String message;
        @Schema(description = "Creation timestamp in the negotiation notification result response") public String createdAt;
    }


    @Schema(name = "AdminReturnPolicyResult")
    public static class AdminReturnPolicyResult {
        @Schema(description = "category in the admin return policy result response") public String category;
        @Schema(description = "Stored numeric flag: 1 returnable, 0 not returnable")
        public Integer returnable;
        @Schema(description = "return window days in the admin return policy result response") public Integer returnWindowDays;
        @Schema(description = "Last update timestamp in the admin return policy result response") public LocalDateTime updatedAt;
    }

    @Schema(name = "AdminSessionRevocationResult")
    public static class AdminSessionRevocationResult {
        @Schema(description = "user id in the admin session revocation result response") public String userId;
        @Schema(description = "Number of sessions revoked")
        public Integer sessionsRevoked;
    }


    @Schema(name = "SellerDocumentUploadResult")
    public static class SellerDocumentUploadResult {
        @Schema(description = "Whether the operation succeeded in the seller document upload result response") public Boolean success;
        @Schema(description = "document id in the seller document upload result response") public String documentId;
        @Schema(description = "verification status in the seller document upload result response") public String verificationStatus;
        @Schema(description = "scan status in the seller document upload result response") public String scanStatus;
        @Schema(description = "Response message in the seller document upload result response") public String message;
    }
    @Schema(name = "SellerDocumentMetadata")
    public static class SellerDocumentMetadata {
        @Schema(description = "document id in the seller document metadata response") public String documentId;
        @Schema(description = "document type in the seller document metadata response") public String documentType;
        @Schema(description = "file name in the seller document metadata response") public String fileName;
        @Schema(description = "content type in the seller document metadata response") public String contentType;
        @Schema(description = "file size in the seller document metadata response") public Long fileSize;
        @Schema(description = "verification status in the seller document metadata response") public String verificationStatus;
        @Schema(description = "scan status in the seller document metadata response") public String scanStatus;
        @Schema(description = "scan result in the seller document metadata response") public String scanResult;
        @Schema(description = "scanned at in the seller document metadata response") public LocalDateTime scannedAt;
        @Schema(description = "uploaded at in the seller document metadata response") public LocalDateTime uploadedAt;
        @Schema(description = "verified at in the seller document metadata response") public LocalDateTime verifiedAt;
        @Schema(description = "rejection reason in the seller document metadata response") public String rejectionReason;
    }
    @Schema(name = "SellerDocumentScanResult")
    public static class SellerDocumentScanResult {
        @Schema(description = "Whether the operation succeeded in the seller document scan result response") public Boolean success;
        @Schema(description = "scan status in the seller document scan result response") public String scanStatus;
        @Schema(description = "Response message in the seller document scan result response") public String message;
    }
    @Schema(name = "SellerDocumentVerificationResult")
    public static class SellerDocumentVerificationResult {
        @Schema(description = "Whether the operation succeeded in the seller document verification result response") public Boolean success;
        @Schema(description = "verification status in the seller document verification result response") public String verificationStatus;
    }
    @Schema(name = "SellerRegistrationDraftResult")
    public static class SellerRegistrationDraftResult {
        @Schema(description = "exists in the seller registration draft result response") public Boolean exists;
        @Schema(description = "Whether the operation succeeded in the seller registration draft result response") public Boolean success;
        @Schema(description = "current step in the seller registration draft result response") public Integer currentStep;
        @Schema(description = "Last update timestamp in the seller registration draft result response") public LocalDateTime updatedAt;
    }


    @Schema(name = "SellerRegistrationDraftView", description = "Saved non-sensitive draft fields; absent draft returns exists=false.", additionalProperties = Schema.AdditionalPropertiesValue.TRUE)
    public static class SellerRegistrationDraftView {
        @Schema(description = "exists in the seller registration draft view response") public Boolean exists;
        @Schema(description = "current step in the seller registration draft view response") public Integer currentStep;
        @Schema(description = "Last update timestamp in the seller registration draft view response") public LocalDateTime updatedAt;
    }


    @Schema(name = "AdminMfaStatusResult")
    public static class AdminMfaStatusResult {
        @Schema(description = "Whether the setting is enabled in the admin mfa status result response") public Boolean enabled;
        @Schema(description = "step up valid in the admin mfa status result response") public Boolean stepUpValid;
    }
    @Schema(name = "AdminMfaConfirmationResult")
    public static class AdminMfaConfirmationResult {
        @Schema(description = "Whether the operation succeeded in the admin mfa confirmation result response") public Boolean success;
        @Schema(description = "One-time recovery codes; store securely")
        public List<String> recoveryCodes;
    }
    @Schema(name = "AdminMfaStepUpResult")
    public static class AdminMfaStepUpResult {
        @Schema(description = "Whether the operation succeeded in the admin mfa step up result response") public Boolean success;
        @Schema(description = "Response message in the admin mfa step up result response") public String message;
    }


    @Schema(name = "DeliveryLocationUpdateResult")
    public static class DeliveryLocationUpdateResult {
        @Schema(description = "Whether the operation succeeded in the delivery location update result response") public Boolean success;
        @Schema(description = "agent id in the delivery location update result response") public String agentId;
        @Schema(description = "latitude in the delivery location update result response") public BigDecimal latitude;
        @Schema(description = "longitude in the delivery location update result response") public BigDecimal longitude;
        @Schema(description = "Last update timestamp in the delivery location update result response") public LocalDateTime updatedAt;
        @Schema(description = "stored in the delivery location update result response") public Boolean stored;
    }

    @Schema(name = "DeliveryOrderTrackingResult")
    public static class DeliveryOrderTrackingResult {
        @Schema(description = "Whether the operation succeeded in the delivery order tracking result response") public Boolean success;
        @Schema(description = "Order identifier in the delivery order tracking result response") public String orderId;
        @Schema(description = "Current status in the delivery order tracking result response") public String status;
        @Schema(description = "buyer latitude in the delivery order tracking result response") public BigDecimal buyerLatitude;
        @Schema(description = "buyer longitude in the delivery order tracking result response") public BigDecimal buyerLongitude;
        @Schema(description = "buyer address in the delivery order tracking result response") public String buyerAddress;
        @Schema(description = "buyer locality in the delivery order tracking result response") public String buyerLocality;
        @Schema(description = "seller name in the delivery order tracking result response") public String sellerName;
        @Schema(description = "seller address in the delivery order tracking result response") public String sellerAddress;
        @Schema(description = "seller locality in the delivery order tracking result response") public String sellerLocality;
        @Schema(description = "seller latitude in the delivery order tracking result response") public BigDecimal sellerLatitude;
        @Schema(description = "seller longitude in the delivery order tracking result response") public BigDecimal sellerLongitude;
        @Schema(description = "Only returned to the authenticated buyer at the handover stage")
        public String deliveryOtp;
        @Schema(description = "agent id in the delivery order tracking result response") public String agentId;
        @Schema(description = "agent name in the delivery order tracking result response") public String agentName;
        @Schema(description = "agent vehicle type in the delivery order tracking result response") public String agentVehicleType;
        @Schema(description = "agent vehicle number in the delivery order tracking result response") public String agentVehicleNumber;
        @Schema(description = "Only present while live tracking is active")
        public String agentPhone;
        @Schema(description = "Only present while live tracking is active")
        public BigDecimal agentLatitude;
        @Schema(description = "Only present while live tracking is active")
        public BigDecimal agentLongitude;
        @Schema(description = "Only present while live tracking is active")
        public LocalDateTime agentLocationUpdatedAt;
    }


    @Schema(name = "BuyerOrderFinancialSummary", description = "Immutable order financial snapshot and stored components.")
    public static class BuyerOrderFinancialSummary {
        @Schema(description = "Order identifier in the buyer order financial summary response") public String orderId;
        @Schema(description = "snapshot id in the buyer order financial summary response") public String snapshotId;
        @Schema(description = "snapshot version in the buyer order financial summary response") public Integer snapshotVersion;
        @Schema(description = "Currency code in the buyer order financial summary response") public String currency;
        @Schema(description = "product subtotal in the buyer order financial summary response") public BigDecimal productSubtotal;
        @Schema(description = "bill discount in the buyer order financial summary response") public BigDecimal billDiscount;
        @Schema(description = "coupon discount in the buyer order financial summary response") public BigDecimal couponDiscount;
        @Schema(description = "delivery fee in the buyer order financial summary response") public BigDecimal deliveryFee;
        @Schema(description = "buyer platform fee in the buyer order financial summary response") public BigDecimal buyerPlatformFee;
        @Schema(description = "product gst in the buyer order financial summary response") public BigDecimal productGst;
        @Schema(description = "buyer service gst in the buyer order financial summary response") public BigDecimal buyerServiceGst;
        @Schema(description = "buyer payable in the buyer order financial summary response") public BigDecimal buyerPayable;
        @Schema(description = "tax status in the buyer order financial summary response") public String taxStatus;
        @Schema(description = "snapshot hash in the buyer order financial summary response") public String snapshotHash;
        @Schema(description = "Creation timestamp in the buyer order financial summary response") public LocalDateTime createdAt;
        @Schema(description = "Stored component projections", additionalProperties = Schema.AdditionalPropertiesValue.TRUE)
        public List<Map<String,Object>> components;
    }
    @Schema(name = "SellerOrderFinancialSummary", description = "Seller view of immutable financial snapshot and seller charges.")
    public static class SellerOrderFinancialSummary extends BuyerOrderFinancialSummary {
        @Schema(description = "commission basis amount in the seller order financial summary response") public BigDecimal commissionBasisAmount;
        @Schema(description = "commission basis status in the seller order financial summary response") public String commissionBasisStatus;
        @Schema(description = "commission pricing model in the seller order financial summary response") public String commissionPricingModel;
        @Schema(description = "commission rate in the seller order financial summary response") public BigDecimal commissionRate;
        @Schema(description = "seller platform fee model in the seller order financial summary response") public String sellerPlatformFeeModel;
        @Schema(description = "seller platform fee value in the seller order financial summary response") public BigDecimal sellerPlatformFeeValue;
        @Schema(description = "seller platform fee active in the seller order financial summary response") public Boolean sellerPlatformFeeActive;
        @Schema(description = "seller product sale value in the seller order financial summary response") public BigDecimal sellerProductSaleValue;
        @Schema(description = "Stored seller charge projections", additionalProperties = Schema.AdditionalPropertiesValue.TRUE)
        public List<Map<String,Object>> sellerCharges;
        @Schema(description = "seller charges total in the seller order financial summary response") public BigDecimal sellerChargesTotal;
    }
    @Schema(name = "SellerPurchaseInvoiceItemMutationResult", description = "Invoice item acknowledgement; properties vary by operation.")
    public static class SellerPurchaseInvoiceItemMutationResult {
        @Schema(description = "item id in the seller purchase invoice item mutation result response") public String itemId;
        @Schema(description = "Current status in the seller purchase invoice item mutation result response") public String status;
        @Schema(description = "purchase cost in the seller purchase invoice item mutation result response") public BigDecimal purchaseCost;
        @Schema(description = "mrp in the seller purchase invoice item mutation result response") public BigDecimal mrp;
        @Schema(description = "seller price in the seller purchase invoice item mutation result response") public BigDecimal sellerPrice;
        @Schema(description = "discount percent in the seller purchase invoice item mutation result response") public BigDecimal discountPercent;
        @Schema(description = "estimated gross margin in the seller purchase invoice item mutation result response") public BigDecimal estimatedGrossMargin;
    }
    @Schema(name = "SellerPurchaseInvoiceReviewResult", description = "Invoice review completion or inventory posting acknowledgement.")
    public static class SellerPurchaseInvoiceReviewResult {
        @Schema(description = "invoice id in the seller purchase invoice review result response") public String invoiceId;
        @Schema(description = "Current status in the seller purchase invoice review result response") public String status;
        @Schema(description = "confirmed items in the seller purchase invoice review result response") public Integer confirmedItems;
        @Schema(description = "products added in the seller purchase invoice review result response") public Integer productsAdded;
        @Schema(description = "Response message in the seller purchase invoice review result response") public String message;
    }
    @Schema(name = "SellerCommercialTermsView", description = "Current seller commercial terms including default pricing.")
    public static class SellerCommercialTermsView {
        @Schema(description = "pricing model in the seller commercial terms view response") public String pricingModel;
        @Schema(description = "commission rate in the seller commercial terms view response") public BigDecimal commissionRate;
        @Schema(description = "monthly fee in the seller commercial terms view response") public BigDecimal monthlyFee;
        @Schema(description = "effective from in the seller commercial terms view response") public LocalDate effectiveFrom;
    }


    @Schema(name = "SellerPaymentDestinationView", description = "Seller payment destination; an absent destination returns configured=false.")
    public static class SellerPaymentDestinationView {
        @Schema(description = "Present only when no destination is configured") public Boolean configured;
        public String destinationId;
        @Schema(description = "Seller identifier in the seller payment destination view response") public String sellerId;
        @Schema(description = "upi id in the seller payment destination view response") public String upiId;
        @Schema(description = "payee name in the seller payment destination view response") public String payeeName;
        @Schema(description = "verification status in the seller payment destination view response") public String verificationStatus;
        @Schema(description = "Database flag: 1 active, 0 inactive") public Integer active;
        public LocalDateTime verifiedAt;
        @Schema(description = "Last update timestamp in the seller payment destination view response") public LocalDateTime updatedAt;
    }
    @Schema(name = "SellerComplaintView", description = "Seller-owned order complaint and response deadlines.")
    public static class SellerComplaintView {
        @Schema(description = "issue id in the seller complaint view response") public String issueId;
        @Schema(description = "Order identifier in the seller complaint view response") public String orderId;
        @Schema(description = "buyer email in the seller complaint view response") public String buyerEmail;
        @Schema(description = "issue type in the seller complaint view response") public String issueType;
        @Schema(description = "description in the seller complaint view response") public String description;
        @Schema(description = "Current status in the seller complaint view response") public String status;
        @Schema(description = "priority in the seller complaint view response") public String priority;
        @Schema(description = "first response due at in the seller complaint view response") public LocalDateTime firstResponseDueAt;
        @Schema(description = "escalation due at in the seller complaint view response") public LocalDateTime escalationDueAt;
        @Schema(description = "escalated at in the seller complaint view response") public LocalDateTime escalatedAt;
        @Schema(description = "Creation timestamp in the seller complaint view response") public LocalDateTime createdAt;
    }
    @Schema(name = "SellerComplaintSummaryView")
    public static class SellerComplaintSummaryView {
        @Schema(description = "unresolved complaint count in the seller complaint summary view response") public Integer unresolvedComplaintCount;
        @Schema(description = "suspension threshold in the seller complaint summary view response") public Integer suspensionThreshold;
        @Schema(description = "complaint suspended in the seller complaint summary view response") public Boolean complaintSuspended;
        @Schema(description = "remaining before suspension in the seller complaint summary view response") public Integer remainingBeforeSuspension;
    }
    @Schema(name = "SellerComplaintResponseResult")
    public static class SellerComplaintResponseResult {
        @Schema(description = "issue id in the seller complaint response result response") public String issueId;
        @Schema(description = "Current status in the seller complaint response result response") public String status;
        @Schema(description = "seller response in the seller complaint response result response") public String sellerResponse;
        @Schema(description = "seller responded at in the seller complaint response result response") public LocalDateTime sellerRespondedAt;
    }
    @Schema(name = "SellerDirectPaymentView", description = "Seller-owned direct UPI payment and refund projection.")
    public static class SellerDirectPaymentView {
        @Schema(description = "Opaque revision for this pending submission. Disable decisions if unavailable.")
        public String submissionRevision;
        @Schema(description = "payment id in the seller direct payment view response") public String paymentId;
        @Schema(description = "Order identifier in the seller direct payment view response") public String orderId;
        @Schema(description = "checkout group id in the seller direct payment view response") public String checkoutGroupId;
        @Schema(description = "buyer email in the seller direct payment view response") public String buyerEmail;
        @Schema(description = "expected amount in the seller direct payment view response") public BigDecimal expectedAmount;
        @Schema(description = "upi id in the seller direct payment view response") public String upiId;
        @Schema(description = "payee name in the seller direct payment view response") public String payeeName;
        @Schema(description = "payment status in the seller direct payment view response") public String paymentStatus;
        @Schema(description = "utr reference in the seller direct payment view response") public String utrReference;
        @Schema(description = "buyer submitted at in the seller direct payment view response") public LocalDateTime buyerSubmittedAt;
        @Schema(description = "expires at in the seller direct payment view response") public LocalDateTime expiresAt;
        @Schema(description = "refund status in the seller direct payment view response") public String refundStatus;
        @Schema(description = "refund reason in the seller direct payment view response") public String refundReason;
        @Schema(description = "refund amount in the seller direct payment view response") public BigDecimal refundAmount;
        @Schema(description = "refund reference in the seller direct payment view response") public String refundReference;
    }

    @Schema(name = "AdminPaymentDestinationRow")
    public static class AdminPaymentDestinationRow {
        @Schema(description = "destination id in the admin payment destination row response") public String destinationId;
        @Schema(description = "Seller identifier in the admin payment destination row response") public String sellerId;
        @Schema(description = "store name in the admin payment destination row response") public String storeName;
        @Schema(description = "owner name in the admin payment destination row response") public String ownerName;
        @Schema(description = "upi id in the admin payment destination row response") public String upiId;
        @Schema(description = "payee name in the admin payment destination row response") public String payeeName;
        @Schema(description = "verification status in the admin payment destination row response") public String verificationStatus;
        @Schema(description = "Whether the record is active in the admin payment destination row response") public Integer active;
        @Schema(description = "Last update timestamp in the admin payment destination row response") public LocalDateTime updatedAt;
    }

    @Schema(name = "AdminOrderIssueRow")
    public static class AdminOrderIssueRow {
        @Schema(description = "issue id in the admin order issue row response") public String issueId;
        @Schema(description = "Order identifier in the admin order issue row response") public String orderId;
        @Schema(description = "buyer email in the admin order issue row response") public String buyerEmail;
        @Schema(description = "issue type in the admin order issue row response") public String issueType;
        @Schema(description = "description in the admin order issue row response") public String description;
        @Schema(description = "Current status in the admin order issue row response") public String status;
        @Schema(description = "priority in the admin order issue row response") public String priority;
        @Schema(description = "first response due at in the admin order issue row response") public LocalDateTime firstResponseDueAt;
        @Schema(description = "escalation due at in the admin order issue row response") public LocalDateTime escalationDueAt;
        @Schema(description = "escalated at in the admin order issue row response") public LocalDateTime escalatedAt;
        @Schema(description = "seller response in the admin order issue row response") public String sellerResponse;
        @Schema(description = "seller responded at in the admin order issue row response") public LocalDateTime sellerRespondedAt;
        @Schema(description = "Creation timestamp in the admin order issue row response") public LocalDateTime createdAt;
        @Schema(description = "Last update timestamp in the admin order issue row response") public LocalDateTime updatedAt;
        @Schema(description = "Seller identifier in the admin order issue row response") public String sellerId;
    }

    @Schema(name = "AdminIssueStatusResult")
    public static class AdminIssueStatusResult {
        @Schema(description = "issue id in the admin issue status result response") public String issueId;
        @Schema(description = "Current status in the admin issue status result response") public String status;
    }

    @Schema(name = "AdminComplaintSuspensionPolicy")
    public static class AdminComplaintSuspensionPolicy {
        @Schema(description = "threshold in the admin complaint suspension policy response") public Integer threshold;
        @Schema(description = "updated by in the admin complaint suspension policy response") public String updatedBy;
        @Schema(description = "Last update timestamp in the admin complaint suspension policy response") public LocalDateTime updatedAt;
        @Schema(description = "suspended seller count in the admin complaint suspension policy response") public Integer suspendedSellerCount;
        @Schema(description = "unresolved complaint count in the admin complaint suspension policy response") public Integer unresolvedComplaintCount;
    }

    @Schema(name = "AdminComplaintSuspensionAuditRow")
    public static class AdminComplaintSuspensionAuditRow {
        @Schema(description = "audit id in the admin complaint suspension audit row response") public String auditId;
        @Schema(description = "previous threshold in the admin complaint suspension audit row response") public Integer previousThreshold;
        @Schema(description = "new threshold in the admin complaint suspension audit row response") public Integer newThreshold;
        @Schema(description = "changed by in the admin complaint suspension audit row response") public String changedBy;
        @Schema(description = "changed at in the admin complaint suspension audit row response") public LocalDateTime changedAt;
    }

    @Schema(name = "AdminSellerCodSettingRow")
    public static class AdminSellerCodSettingRow {
        @Schema(description = "Seller identifier in the admin seller cod setting row response") public String sellerId;
        @Schema(description = "store name in the admin seller cod setting row response") public String storeName;
        @Schema(description = "cod enabled in the admin seller cod setting row response") public Integer codEnabled;
    }

    @Schema(name = "AdminSellerCodUpdateResult")
    public static class AdminSellerCodUpdateResult {
        @Schema(description = "Seller identifier in the admin seller cod update result response") public String sellerId;
        @Schema(description = "cod enabled in the admin seller cod update result response") public Boolean codEnabled;
    }


    @Schema(name = "SellerPurchaseInvoiceDirectoryRow")
    public static class SellerPurchaseInvoiceDirectoryRow {
        @Schema(name = "INVOICE_ID") public String invoiceId;
        @Schema(name = "FILE_NAME") public String fileName;
        @Schema(name = "OCR_STATUS") public String ocrStatus;
        @Schema(name = "INVOICE_STATUS") public String invoiceStatus;
        @Schema(name = "CREATED_AT") public LocalDateTime createdAt;
    }

    @Schema(name = "SellerPurchaseInvoiceLineView")
    public static class SellerPurchaseInvoiceLineView {
        @Schema(name = "ITEM_ID") public String itemId;
        @Schema(name = "LINE_NUMBER") public Integer lineNumber;
        @Schema(name = "EXTRACTED_NAME") public String extractedName;
        @Schema(name = "EXTRACTED_QUANTITY") public BigDecimal extractedQuantity;
        @Schema(name = "UNIT") public String unit;
        @Schema(name = "PURCHASE_UNIT_COST") public BigDecimal purchaseUnitCost;
        @Schema(name = "MRP") public BigDecimal mrp;
        @Schema(name = "SELLER_PRICE") public BigDecimal sellerPrice;
        @Schema(name = "DISCOUNT_PERCENT") public BigDecimal discountPercent;
        @Schema(name = "CONFIDENCE") public BigDecimal confidence;
        @Schema(name = "REVIEW_STATUS") public String reviewStatus;
    }

    @Schema(name = "SellerPurchaseInvoiceDetail")
    public static class SellerPurchaseInvoiceDetail {
        @Schema(name = "INVOICE_ID") public String invoiceId;
        @Schema(name = "FILE_NAME") public String fileName;
        @Schema(name = "CONTENT_TYPE") public String contentType;
        @Schema(name = "FILE_SIZE") public Long fileSize;
        @Schema(name = "OCR_STATUS") public String ocrStatus;
        @Schema(name = "INVOICE_STATUS") public String invoiceStatus;
        @Schema(name = "CREATED_AT") public LocalDateTime createdAt;
        @Schema(name = "items") public java.util.List<SellerPurchaseInvoiceLineView> items;
        @Schema(name = "documentType") public String documentType;
        @Schema(name = "reviewMessage") public String reviewMessage;
        @Schema(name = "message") public String message;
    }

    @Schema(name = "SellerPurchaseInvoiceOcrResult")
    public static class SellerPurchaseInvoiceOcrResult {
        @Schema(name = "invoiceId") public String invoiceId;
        @Schema(name = "ocrStatus") public String ocrStatus;
        @Schema(name = "documentType") public String documentType;
        @Schema(name = "message") public String message;
    }

    @Schema(name = "SellerSubscriptionInvoiceRow")
    public static class SellerSubscriptionInvoiceRow {
        @Schema(name = "INVOICE_ID") public String invoiceId;
        @Schema(name = "SELLER_ID") public String sellerId;
        @Schema(name = "PERIOD_START") public LocalDate periodStart;
        @Schema(name = "PERIOD_END") public LocalDate periodEnd;
        @Schema(name = "AMOUNT") public BigDecimal amount;
        @Schema(name = "STATUS") public String status;
        @Schema(name = "DUE_DATE") public LocalDate dueDate;
        @Schema(name = "PAYMENT_METHOD") public String paymentMethod;
        @Schema(name = "PAYMENT_REFERENCE") public String paymentReference;
        @Schema(name = "PAID_AT") public LocalDateTime paidAt;
        @Schema(name = "CREATED_AT") public LocalDateTime createdAt;
    }

    @Schema(name = "SellerCommissionLedgerRow")
    public static class SellerCommissionLedgerRow {
        @Schema(name = "ENTRY_TYPE") public String entryType;
        @Schema(name = "BASIS_AMOUNT") public BigDecimal basisAmount;
        @Schema(name = "RATE") public BigDecimal rate;
        @Schema(name = "AMOUNT") public BigDecimal amount;
        @Schema(name = "DESCRIPTION") public String description;
        @Schema(name = "PERIOD_START") public LocalDate periodStart;
        @Schema(name = "PERIOD_END") public LocalDate periodEnd;
        @Schema(name = "CREATED_AT") public LocalDateTime createdAt;
    }

    @Schema(name = "PrivacyConfigurationView", description = "Administrator compliance settings keyed by the stored configuration key.")
    public static class PrivacyConfigurationView extends java.util.LinkedHashMap<String, String> {

    }


    @Schema(name = "PrivacyConfigurationUpdateResult", description = "Compliance settings update acknowledgement.")
    public static class PrivacyConfigurationUpdateResult {
        @Schema(description = "Update completed") public Boolean success;
        @Schema(description = "Current stored compliance settings") public Map<String, String> settings;
    }


    @Schema(name = "SellerRegistrationOtpAuditRow", description = "Audit record for seller registration OTP channel settings.")
    public static class SellerRegistrationOtpAuditRow {
        @Schema(description = "Audit identifier") public String auditId;
        @Schema(description = "Email OTP setting after change") public Boolean emailOtpEnabled;
        @Schema(description = "Mobile OTP setting after change") public Boolean mobileOtpEnabled;
        @Schema(description = "Email OTP setting before change") public Boolean previousEmailOtpEnabled;
        @Schema(description = "Mobile OTP setting before change") public Boolean previousMobileOtpEnabled;
        @Schema(description = "Administrator who changed the settings") public String changedBy;
        @Schema(description = "Audit timestamp") public java.time.LocalDateTime changedAt;
    }


    @Schema(name = "SellerRegistrationOtpHistory", description = "Seller registration OTP settings audit history.")
    public static class SellerRegistrationOtpHistory {
        @Schema(description = "Most recent audit entries; requested limit is clamped to 1 through 50") public List<SellerRegistrationOtpAuditRow> items;
    }


    @Schema(name = "AdminOrderHistoryRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminOrderHistoryRow {
        @Schema(name = "EVENT_TYPE", description = "EVENT_TYPE from the service projection") public String eVENTtYPE;
        @Schema(name = "DETAILS", description = "DETAILS from the service projection") public String dETAILS;
        @Schema(name = "ACTOR_EMAIL", description = "ACTOR_EMAIL from the service projection") public String aCTOReMAIL;
        @Schema(name = "OCCURRED_AT", description = "OCCURRED_AT from the service projection") public LocalDateTime oCCURREDaT;
    }

    @Schema(name = "AdminOrderNoteRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminOrderNoteRow {
        @Schema(name = "NOTE_ID", description = "NOTE_ID from the service projection") public String nOTEiD;
        @Schema(name = "NOTE_TEXT", description = "NOTE_TEXT from the service projection") public String nOTEtEXT;
        @Schema(name = "CREATED_BY", description = "CREATED_BY from the service projection") public String cREATEDbY;
        @Schema(name = "CREATED_AT", description = "CREATED_AT from the service projection") public LocalDateTime cREATEDaT;
    }

    @Schema(name = "AdminOrderRefundRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminOrderRefundRow {
        @Schema(name = "REFUND_ID", description = "REFUND_ID from the service projection") public String rEFUNDiD;
        @Schema(name = "AMOUNT", description = "AMOUNT from the service projection") public BigDecimal aMOUNT;
        @Schema(name = "COMMISSION_REFUND_BASIS", description = "COMMISSION_REFUND_BASIS from the service projection") public BigDecimal cOMMISSIONrEFUNDbASIS;
        @Schema(name = "STATUS", description = "STATUS from the service projection") public String sTATUS;
        @Schema(name = "REASON", description = "REASON from the service projection") public String rEASON;
        @Schema(name = "TRANSACTION_REFERENCE", description = "TRANSACTION_REFERENCE from the service projection") public String tRANSACTIONrEFERENCE;
        @Schema(name = "REQUESTED_BY", description = "REQUESTED_BY from the service projection") public String rEQUESTEDbY;
        @Schema(name = "REQUESTED_AT", description = "REQUESTED_AT from the service projection") public LocalDateTime rEQUESTEDaT;
        @Schema(name = "PROCESSED_BY", description = "PROCESSED_BY from the service projection") public String pROCESSEDbY;
        @Schema(name = "PROCESSED_AT", description = "PROCESSED_AT from the service projection") public LocalDateTime pROCESSEDaT;
    }

    @Schema(name = "AdminTopupProofRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminTopupProofRow {
        @Schema(name = "PROOF_ID", description = "PROOF_ID from the service projection") public String pROOFiD;
        @Schema(name = "FILE_NAME", description = "FILE_NAME from the service projection") public String fILEnAME;
        @Schema(name = "CONTENT_TYPE", description = "CONTENT_TYPE from the service projection") public String cONTENTtYPE;
        @Schema(name = "FILE_SIZE", description = "FILE_SIZE from the service projection") public Long fILEsIZE;
        @Schema(name = "FILE_SHA256", description = "FILE_SHA256 from the service projection") public String fILEsHA256;
        @Schema(name = "UPLOADED_AT", description = "UPLOADED_AT from the service projection") public LocalDateTime uPLOADEDaT;
    }

    @Schema(name = "AdminSubscriptionGenerationResult", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminSubscriptionGenerationResult {
        @Schema(name = "periodStart", description = "periodStart from the service projection") public LocalDate periodStart;
        @Schema(name = "invoicesCreated", description = "invoicesCreated from the service projection") public Integer invoicesCreated;
        @Schema(name = "message", description = "message from the service projection") public String message;
    }

    @Schema(name = "AdminOnboardingLeadRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminOnboardingLeadRow {
        @Schema(name = "leadId", description = "leadId from the service projection") public String leadId;
        @Schema(name = "ownerName", description = "ownerName from the service projection") public String ownerName;
        @Schema(name = "email", description = "email from the service projection") public String email;
        @Schema(name = "phone", description = "phone from the service projection") public String phone;
        @Schema(name = "source", description = "source from the service projection") public String source;
        @Schema(name = "status", description = "status from the service projection") public String status;
        @Schema(name = "emailVerified", description = "emailVerified from the service projection") public Boolean emailVerified;
        @Schema(name = "phoneVerified", description = "phoneVerified from the service projection") public Boolean phoneVerified;
        @Schema(name = "emailOtpRequired", description = "emailOtpRequired from the service projection") public Boolean emailOtpRequired;
        @Schema(name = "phoneOtpRequired", description = "phoneOtpRequired from the service projection") public Boolean phoneOtpRequired;
        @Schema(name = "emailOtpSkipped", description = "emailOtpSkipped from the service projection") public Boolean emailOtpSkipped;
        @Schema(name = "phoneOtpSkipped", description = "phoneOtpSkipped from the service projection") public Boolean phoneOtpSkipped;
        @Schema(name = "contactConsent", description = "contactConsent from the service projection") public Boolean contactConsent;
        @Schema(name = "callbackRequested", description = "callbackRequested from the service projection") public Boolean callbackRequested;
        @Schema(name = "assignedTo", description = "assignedTo from the service projection") public String assignedTo;
        @Schema(name = "callbackAt", description = "callbackAt from the service projection") public LocalDateTime callbackAt;
        @Schema(name = "lastContactedAt", description = "lastContactedAt from the service projection") public LocalDateTime lastContactedAt;
        @Schema(name = "applicationId", description = "applicationId from the service projection") public String applicationId;
        @Schema(name = "createdAt", description = "createdAt from the service projection") public LocalDateTime createdAt;
        @Schema(name = "updatedAt", description = "updatedAt from the service projection") public LocalDateTime updatedAt;
    }

    @Schema(name = "AdminOnboardingAssigneeRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminOnboardingAssigneeRow {
        @Schema(name = "userId", description = "userId from the service projection") public String userId;
        @Schema(name = "name", description = "name from the service projection") public String name;
        @Schema(name = "email", description = "email from the service projection") public String email;
    }

    @Schema(name = "AdminOnboardingSummary", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminOnboardingSummary {
        @Schema(name = "newLeads", description = "newLeads from the service projection") public Integer newLeads;
        @Schema(name = "awaitingVerification", description = "awaitingVerification from the service projection") public Integer awaitingVerification;
        @Schema(name = "callbackRequested", description = "callbackRequested from the service projection") public Integer callbackRequested;
        @Schema(name = "inProgress", description = "inProgress from the service projection") public Integer inProgress;
        @Schema(name = "applicationsPendingReview", description = "applicationsPendingReview from the service projection") public Integer applicationsPendingReview;
        @Schema(name = "followUpsDue", description = "followUpsDue from the service projection") public Integer followUpsDue;
    }

    @Schema(name = "AdminOnboardingActivityRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminOnboardingActivityRow {
        @Schema(name = "actor", description = "actor from the service projection") public String actor;
        @Schema(name = "action", description = "action from the service projection") public String action;
        @Schema(name = "details", description = "details from the service projection") public String details;
        @Schema(name = "createdAt", description = "createdAt from the service projection") public LocalDateTime createdAt;
    }

    @Schema(name = "AdminOnboardingNoteRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminOnboardingNoteRow {
        @Schema(name = "noteId", description = "noteId from the service projection") public String noteId;
        @Schema(name = "author", description = "author from the service projection") public String author;
        @Schema(name = "note", description = "note from the service projection") public String note;
        @Schema(name = "outcome", description = "outcome from the service projection") public String outcome;
        @Schema(name = "followUpAt", description = "followUpAt from the service projection") public LocalDateTime followUpAt;
        @Schema(name = "createdAt", description = "createdAt from the service projection") public LocalDateTime createdAt;
    }

    @Schema(name = "SellerCreditAssessment", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class SellerCreditAssessment {
        @Schema(name = "SELLER_ID", description = "Database policy field returned alongside the computed assessment") public String policySellerId;
        @Schema(name = "BILLING_MODE", description = "Database policy field returned alongside the computed assessment") public String policyBillingMode;
        @Schema(name = "MIN_PREPAID_BALANCE", description = "Database policy field returned alongside the computed assessment") public BigDecimal policyMinPrepaidBalance;
        @Schema(name = "CREDIT_LIMIT", description = "Database policy field returned alongside the computed assessment") public BigDecimal policyCreditLimit;
        @Schema(name = "DUE_DAYS", description = "Database policy field returned alongside the computed assessment") public Integer policyDueDays;
        @Schema(name = "GRACE_DAYS", description = "Database policy field returned alongside the computed assessment") public Integer policyGraceDays;
        @Schema(name = "POSTPAID_APPROVED", description = "Database policy field returned alongside the computed assessment") public Integer policyPostpaidApproved;
        @Schema(name = "ADMIN_PAUSED", description = "Database policy field returned alongside the computed assessment") public Integer policyAdminPaused;
        @Schema(name = "PAUSE_REASON", description = "Database policy field returned alongside the computed assessment") public String policyPauseReason;
        @Schema(name = "enforcementMode", description = "enforcementMode from the service projection") public String enforcementMode;
        @Schema(name = "prepaidBalance", description = "prepaidBalance from the service projection") public BigDecimal prepaidBalance;
        @Schema(name = "unbilledCharges", description = "unbilledCharges from the service projection") public BigDecimal unbilledCharges;
        @Schema(name = "unpaidInvoices", description = "unpaidInvoices from the service projection") public BigDecimal unpaidInvoices;
        @Schema(name = "exposureAmount", description = "exposureAmount from the service projection") public BigDecimal exposureAmount;
        @Schema(name = "overdueInvoiceCount", description = "overdueInvoiceCount from the service projection") public Integer overdueInvoiceCount;
        @Schema(name = "breachReasons", description = "breachReasons from the service projection") public List<String> breachReasons;
        @Schema(name = "breached", description = "breached from the service projection") public Boolean breached;
        @Schema(name = "minimumPrepaidBalance", description = "minimumPrepaidBalance from the service projection") public BigDecimal minimumPrepaidBalance;
        @Schema(name = "creditLimit", description = "creditLimit from the service projection") public BigDecimal creditLimit;
    }

    @Schema(name = "SellerCreditEnforcementResult", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class SellerCreditEnforcementResult {
        @Schema(name = "enforcementMode", description = "enforcementMode from the service projection") public String enforcementMode;
        @Schema(name = "previousMode", description = "previousMode from the service projection") public String previousMode;
        @Schema(name = "automaticSellerPause", description = "automaticSellerPause from the service projection") public Boolean automaticSellerPause;
    }

    @Schema(name = "SellerCreditNoticeRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class SellerCreditNoticeRow {
        @Schema(name = "NOTICE_ID", description = "NOTICE_ID from the service projection") public String nOTICEiD;
        @Schema(name = "NOTICE_TYPE", description = "NOTICE_TYPE from the service projection") public String nOTICEtYPE;
        @Schema(name = "REFERENCE_KEY", description = "REFERENCE_KEY from the service projection") public String rEFERENCEkEY;
        @Schema(name = "MESSAGE", description = "MESSAGE from the service projection") public String mESSAGE;
        @Schema(name = "BILLING_MODE", description = "BILLING_MODE from the service projection") public String bILLINGmODE;
        @Schema(name = "ENFORCEMENT_MODE", description = "ENFORCEMENT_MODE from the service projection") public String eNFORCEMENTmODE;
        @Schema(name = "PREPAID_BALANCE", description = "PREPAID_BALANCE from the service projection") public BigDecimal pREPAIDbALANCE;
        @Schema(name = "UNBILLED_CHARGES", description = "UNBILLED_CHARGES from the service projection") public BigDecimal uNBILLEDcHARGES;
        @Schema(name = "UNPAID_INVOICES", description = "UNPAID_INVOICES from the service projection") public BigDecimal uNPAIDiNVOICES;
        @Schema(name = "EXPOSURE_AMOUNT", description = "EXPOSURE_AMOUNT from the service projection") public BigDecimal eXPOSUREaMOUNT;
        @Schema(name = "CREATED_AT", description = "CREATED_AT from the service projection") public LocalDateTime cREATEDaT;
        @Schema(name = "READ_AT", description = "READ_AT from the service projection") public LocalDateTime rEADaT;
    }

    @Schema(name = "AdminReconciliationSellerRow", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminReconciliationSellerRow {
        @Schema(name = "SELLER_ID", description = "SELLER_ID from the service projection") public String sELLERiD;
        @Schema(name = "STORE_NAME", description = "STORE_NAME from the service projection") public String sTOREnAME;
        @Schema(name = "OWNER_NAME", description = "OWNER_NAME from the service projection") public String oWNERnAME;
        @Schema(name = "EMAIL", description = "EMAIL from the service projection") public String eMAIL;
        @Schema(name = "GST_NUMBER", description = "GST_NUMBER from the service projection") public String gSTnUMBER;
        @Schema(name = "STATUS", description = "STATUS from the service projection") public String sTATUS;
    }

    @Schema(name = "AdminReconciliationOrderPage", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminReconciliationOrderPage {
        @Schema(name = "items", description = "items from the service projection") public List<AdminReconciliationOrderRow> items;
        @Schema(name = "total", description = "total from the service projection") public Integer total;
        @Schema(name = "page", description = "page from the service projection") public Integer page;
        @Schema(name = "size", description = "size from the service projection") public Integer size;
    }

    @Schema(name = "AdminInvoiceEmailStatus", description = "Source-derived response projection; database column names retain their original JSON keys where applicable.")
    public static class AdminInvoiceEmailStatus {
        @Schema(name = "invoiceId", description = "invoiceId from the service projection") public String invoiceId;
        @Schema(name = "status", description = "status from the service projection") public String status;
        @Schema(name = "deliveryEnabled", description = "deliveryEnabled from the service projection") public Boolean deliveryEnabled;
        @Schema(name = "sent", description = "sent from the service projection") public Boolean sent;
        @Schema(name = "notice", description = "notice from the service projection") public String notice;
        @Schema(name = "NOTICE_ID", description = "NOTICE_ID from the service projection") public String nOTICEiD;
        @Schema(name = "STATUS", description = "STATUS from the service projection") public String sTATUS;
        @Schema(name = "ATTEMPTS", description = "ATTEMPTS from the service projection") public Integer aTTEMPTS;
        @Schema(name = "NEXT_ATTEMPT_AT", description = "NEXT_ATTEMPT_AT from the service projection") public LocalDateTime nEXTaTTEMPTaT;
        @Schema(name = "SENT_AT", description = "SENT_AT from the service projection") public LocalDateTime sENTaT;
        @Schema(name = "LAST_ERROR", description = "LAST_ERROR from the service projection") public String lASTeRROR;
        @Schema(name = "CREATED_AT", description = "CREATED_AT from the service projection") public LocalDateTime cREATEDaT;
    }


    @Schema(name = "AdminReconciliationOrderRow", description = "Source-derived service response projection")
    public static class AdminReconciliationOrderRow {
        @Schema(name = "ORDER_ID", description = "ORDER_ID returned by the service") public String orderId;
        @Schema(name = "PLACED_AT", description = "PLACED_AT returned by the service") public LocalDateTime placedAt;
        @Schema(name = "ORDER_STATUS", description = "ORDER_STATUS returned by the service") public String orderStatus;
        @Schema(name = "PAYMENT_STATUS", description = "PAYMENT_STATUS returned by the service") public String paymentStatus;
        @Schema(name = "LEGACY_SUBTOTAL", description = "LEGACY_SUBTOTAL returned by the service") public BigDecimal legacySubtotal;
        @Schema(name = "LEGACY_TOTAL", description = "LEGACY_TOTAL returned by the service") public BigDecimal legacyTotal;
        @Schema(name = "SNAPSHOT_ID", description = "SNAPSHOT_ID returned by the service") public String snapshotId;
        @Schema(name = "SNAPSHOT_VERSION", description = "SNAPSHOT_VERSION returned by the service") public Integer snapshotVersion;
        @Schema(name = "CURRENCY_CODE", description = "CURRENCY_CODE returned by the service") public String currencyCode;
        @Schema(name = "PRODUCT_SUBTOTAL", description = "PRODUCT_SUBTOTAL returned by the service") public BigDecimal productSubtotal;
        @Schema(name = "BILL_DISCOUNT_AMOUNT", description = "BILL_DISCOUNT_AMOUNT returned by the service") public BigDecimal billDiscountAmount;
        @Schema(name = "COUPON_DISCOUNT_AMOUNT", description = "COUPON_DISCOUNT_AMOUNT returned by the service") public BigDecimal couponDiscountAmount;
        @Schema(name = "BUYER_DELIVERY_FEE", description = "BUYER_DELIVERY_FEE returned by the service") public BigDecimal buyerDeliveryFee;
        @Schema(name = "BUYER_PLATFORM_FEE", description = "BUYER_PLATFORM_FEE returned by the service") public BigDecimal buyerPlatformFee;
        @Schema(name = "PRODUCT_TAX_AMOUNT", description = "PRODUCT_TAX_AMOUNT returned by the service") public BigDecimal productTaxAmount;
        @Schema(name = "BUYER_SERVICE_TAX_AMOUNT", description = "BUYER_SERVICE_TAX_AMOUNT returned by the service") public BigDecimal buyerServiceTaxAmount;
        @Schema(name = "ORDER_TOTAL", description = "ORDER_TOTAL returned by the service") public BigDecimal orderTotal;
        @Schema(name = "TAX_STATUS", description = "TAX_STATUS returned by the service") public String taxStatus;
        @Schema(name = "SNAPSHOT_HASH", description = "SNAPSHOT_HASH returned by the service") public String snapshotHash;
        @Schema(name = "COMMISSION_BASIS_AMOUNT", description = "COMMISSION_BASIS_AMOUNT returned by the service") public BigDecimal commissionBasisAmount;
        @Schema(name = "COMMISSION_BASIS_STATUS", description = "COMMISSION_BASIS_STATUS returned by the service") public String commissionBasisStatus;
        @Schema(name = "COMMISSION_NET", description = "COMMISSION_NET returned by the service") public BigDecimal commissionNet;
        @Schema(name = "SELLER_PLATFORM_CHARGES", description = "SELLER_PLATFORM_CHARGES returned by the service") public BigDecimal sellerPlatformCharges;
        @Schema(name = "INVOICE_ID", description = "Database invoice identifier returned on idempotent replay") public String legacyInvoiceId;
        @Schema(name = "INVOICE_STATUS", description = "INVOICE_STATUS returned by the service") public String invoiceStatus;
    }

    @Schema(name = "AdminReconciliationSummary", description = "Source-derived service response projection")
    public static class AdminReconciliationSummary {
        @Schema(name = "ORDER_COUNT", description = "ORDER_COUNT returned by the service") public Long orderCount;
        @Schema(name = "PRODUCT_SUBTOTAL", description = "PRODUCT_SUBTOTAL returned by the service") public BigDecimal productSubtotal;
        @Schema(name = "PRODUCT_TAX_AMOUNT", description = "PRODUCT_TAX_AMOUNT returned by the service") public BigDecimal productTaxAmount;
        @Schema(name = "BUYER_DELIVERY_FEE", description = "BUYER_DELIVERY_FEE returned by the service") public BigDecimal buyerDeliveryFee;
        @Schema(name = "BUYER_PLATFORM_FEE", description = "BUYER_PLATFORM_FEE returned by the service") public BigDecimal buyerPlatformFee;
        @Schema(name = "BUYER_SERVICE_TAX_AMOUNT", description = "BUYER_SERVICE_TAX_AMOUNT returned by the service") public BigDecimal buyerServiceTaxAmount;
        @Schema(name = "COMMISSION_NET", description = "COMMISSION_NET returned by the service") public BigDecimal commissionNet;
        @Schema(name = "SELLER_PLATFORM_CHARGES", description = "SELLER_PLATFORM_CHARGES returned by the service") public BigDecimal sellerPlatformCharges;
        @Schema(name = "MISSING_SNAPSHOT_COUNT", description = "MISSING_SNAPSHOT_COUNT returned by the service") public Long missingSnapshotCount;
        @Schema(name = "TAX_REVIEW_COUNT", description = "TAX_REVIEW_COUNT returned by the service") public Long taxReviewCount;
        @Schema(name = "COMMISSION_BASIS_ISSUE_COUNT", description = "COMMISSION_BASIS_ISSUE_COUNT returned by the service") public Long commissionBasisIssueCount;
        @Schema(name = "ORDER_TOTAL_MISMATCH_COUNT", description = "ORDER_TOTAL_MISMATCH_COUNT returned by the service") public Long orderTotalMismatchCount;
    }

    @Schema(name = "AdminReconciliationIssueRow", description = "Source-derived service response projection")
    public static class AdminReconciliationIssueRow {
        @Schema(name = "ORDER_ID", description = "ORDER_ID returned by the service") public String orderId;
        @Schema(name = "PLACED_AT", description = "PLACED_AT returned by the service") public LocalDateTime placedAt;
        @Schema(name = "ORDER_STATUS", description = "ORDER_STATUS returned by the service") public String orderStatus;
        @Schema(name = "SNAPSHOT_ID", description = "SNAPSHOT_ID returned by the service") public String snapshotId;
        @Schema(name = "TAX_STATUS", description = "TAX_STATUS returned by the service") public String taxStatus;
        @Schema(name = "COMMISSION_BASIS_STATUS", description = "COMMISSION_BASIS_STATUS returned by the service") public String commissionBasisStatus;
        @Schema(name = "ISSUE_CODE", description = "ISSUE_CODE returned by the service") public String issueCode;
        @Schema(name = "ISSUE_DESCRIPTION", description = "ISSUE_DESCRIPTION returned by the service") public String issueDescription;
    }

    @Schema(name = "AdminOnboardingLeadUpdateResult", description = "Source-derived service response projection")
    public static class AdminOnboardingLeadUpdateResult {
        @Schema(name = "leadId", description = "leadId returned by the service") public String leadId;
        @Schema(name = "ownerName", description = "ownerName returned by the service") public String ownerName;
        @Schema(name = "email", description = "email returned by the service") public String email;
        @Schema(name = "phone", description = "phone returned by the service") public String phone;
        @Schema(name = "emailVerified", description = "emailVerified returned by the service") public Boolean emailVerified;
        @Schema(name = "phoneVerified", description = "phoneVerified returned by the service") public Boolean phoneVerified;
        @Schema(name = "emailOtpRequired", description = "emailOtpRequired returned by the service") public Boolean emailOtpRequired;
        @Schema(name = "phoneOtpRequired", description = "phoneOtpRequired returned by the service") public Boolean phoneOtpRequired;
        @Schema(name = "emailOtpSkipped", description = "emailOtpSkipped returned by the service") public Boolean emailOtpSkipped;
        @Schema(name = "phoneOtpSkipped", description = "phoneOtpSkipped returned by the service") public Boolean phoneOtpSkipped;
        @Schema(name = "contactConsent", description = "contactConsent returned by the service") public Boolean contactConsent;
        @Schema(name = "status", description = "status returned by the service") public String status;
        @Schema(name = "assignedTo", description = "assignedTo returned by the service") public String assignedTo;
        @Schema(name = "callbackAt", description = "callbackAt returned by the service") public String callbackAt;
        @Schema(name = "applicationId", description = "applicationId returned by the service") public String applicationId;
    }

    @Schema(name = "AdminOnboardingNoteResult", description = "Source-derived service response projection")
    public static class AdminOnboardingNoteResult {
        @Schema(name = "success", description = "success returned by the service") public Boolean success;
    }


    @Schema(name = "AdminSellerCommercialTermsResult", description = "Saved seller commercial terms returned by the administrator update operation")
    public static class AdminSellerCommercialTermsResult extends SellerCommercialTermsView {
        @Schema(description = "Seller whose terms were saved") public String sellerId;
    }

    @Schema(name = "AdminSellerDebitNoteResult", description = "Issued or idempotently replayed seller billing debit note")
    public static class AdminSellerDebitNoteResult {
        @Schema(description = "Debit note identifier") public String debitNoteId;
        @Schema(description = "Invoice identifier") public String invoiceId;
        @Schema(description = "Debit note amount") public BigDecimal amount;
        @Schema(description = "ISSUED status") public String status;
        @Schema(description = "Outstanding invoice amount after the debit note") public BigDecimal outstandingAmount;
        @Schema(description = "Whether the result was replayed") public Boolean idempotentReplay;
        @Schema(description = "Commercial adjustment document type") public String documentType;
        @Schema(description = "Tax assessment status") public String taxStatus;
        @Schema(description = "Optional notice returned for a newly issued debit note") public String message;
    }


    @Schema(name = "AdminFinancialReportTaxComponent", description = "Source-derived service response projection")
    public static class AdminFinancialReportTaxComponent {
        @Schema(name = "COMPONENT_TYPE", description = "COMPONENT_TYPE returned by the service") public String componentType;
        @Schema(name = "CONFIGURED_TAX_AMOUNT", description = "CONFIGURED_TAX_AMOUNT returned by the service") public BigDecimal configuredTaxAmount;
        @Schema(name = "UNASSESSED_COMPONENTS", description = "UNASSESSED_COMPONENTS returned by the service") public Long unassessedComponents;
        @Schema(name = "NOT_APPLICABLE_COMPONENTS", description = "NOT_APPLICABLE_COMPONENTS returned by the service") public Long notApplicableComponents;
    }

    @Schema(name = "AdminSellerFinancialReportSummary", description = "Source-derived service response projection")
    public static class AdminSellerFinancialReportSummary {
        @Schema(name = "periodStart", description = "periodStart returned by the service") public LocalDate periodStart;
        @Schema(name = "periodEnd", description = "periodEnd returned by the service") public LocalDate periodEnd;
        @Schema(name = "currency", description = "currency returned by the service") public String currency;
        @Schema(name = "orderCount", description = "orderCount returned by the service") public Long orderCount;
        @Schema(name = "snapshotOrderCount", description = "snapshotOrderCount returned by the service") public Long snapshotOrderCount;
        @Schema(name = "legacyOrdersWithoutSnapshot", description = "legacyOrdersWithoutSnapshot returned by the service") public Long legacyOrdersWithoutSnapshot;
        @Schema(name = "productGmv", description = "productGmv returned by the service") public BigDecimal productGmv;
        @Schema(name = "discounts", description = "discounts returned by the service") public BigDecimal discounts;
        @Schema(name = "commissionAccrued", description = "commissionAccrued returned by the service") public BigDecimal commissionAccrued;
        @Schema(name = "commissionReversed", description = "commissionReversed returned by the service") public BigDecimal commissionReversed;
        @Schema(name = "commissionRevenueNet", description = "commissionRevenueNet returned by the service") public BigDecimal commissionRevenueNet;
        @Schema(name = "sellerPlatformFeeCharges", description = "sellerPlatformFeeCharges returned by the service") public BigDecimal sellerPlatformFeeCharges;
        @Schema(name = "kuRevenueRecognizedFromSellerCharges", description = "kuRevenueRecognizedFromSellerCharges returned by the service") public BigDecimal kuRevenueRecognizedFromSellerCharges;
        @Schema(name = "buyerDeliveryFees", description = "buyerDeliveryFees returned by the service") public BigDecimal buyerDeliveryFees;
        @Schema(name = "buyerPlatformFees", description = "buyerPlatformFees returned by the service") public BigDecimal buyerPlatformFees;
        @Schema(name = "buyerPlatformFeeRecognition", description = "buyerPlatformFeeRecognition returned by the service") public String buyerPlatformFeeRecognition;
        @Schema(name = "deliveryRevenueRecognition", description = "deliveryRevenueRecognition returned by the service") public String deliveryRevenueRecognition;
        @Schema(name = "taxAssessment", description = "taxAssessment returned by the service") public String taxAssessment;
        @Schema(name = "unassessedTaxComponentCount", description = "unassessedTaxComponentCount returned by the service") public Long unassessedTaxComponentCount;
        @Schema(name = "notApplicableTaxComponentCount", description = "notApplicableTaxComponentCount returned by the service") public Long notApplicableTaxComponentCount;
        @Schema(name = "taxComponents", description = "taxComponents returned by the service") public List<AdminFinancialReportTaxComponent> taxComponents;
        @Schema(name = "invoicesIssued", description = "invoicesIssued returned by the service") public BigDecimal invoicesIssued;
        @Schema(name = "invoicePaidAmount", description = "invoicePaidAmount returned by the service") public BigDecimal invoicePaidAmount;
        @Schema(name = "creditNotesIssued", description = "creditNotesIssued returned by the service") public BigDecimal creditNotesIssued;
        @Schema(name = "creditNoteCount", description = "creditNoteCount returned by the service") public Long creditNoteCount;
        @Schema(name = "invoiceOutstandingAfterCredits", description = "invoiceOutstandingAfterCredits returned by the service") public BigDecimal invoiceOutstandingAfterCredits;
        @Schema(name = "invoiceCount", description = "invoiceCount returned by the service") public Long invoiceCount;
        @Schema(name = "verifiedPrepaidReceipts", description = "verifiedPrepaidReceipts returned by the service") public BigDecimal verifiedPrepaidReceipts;
        @Schema(name = "prepaidAllocated", description = "prepaidAllocated returned by the service") public BigDecimal prepaidAllocated;
        @Schema(name = "prepaidRestored", description = "prepaidRestored returned by the service") public BigDecimal prepaidRestored;
        @Schema(name = "sellerConfirmedReturnRefunds", description = "sellerConfirmedReturnRefunds returned by the service") public BigDecimal sellerConfirmedReturnRefunds;
        @Schema(name = "sellerReportedAdjustmentRefunds", description = "sellerReportedAdjustmentRefunds returned by the service") public BigDecimal sellerReportedAdjustmentRefunds;
        @Schema(name = "processedAdminRefunds", description = "processedAdminRefunds returned by the service") public BigDecimal processedAdminRefunds;
        @Schema(name = "pendingAdminRefunds", description = "pendingAdminRefunds returned by the service") public BigDecimal pendingAdminRefunds;
        @Schema(name = "adminCommissionRefundBasis", description = "adminCommissionRefundBasis returned by the service") public BigDecimal adminCommissionRefundBasis;
        @Schema(name = "processedAdminRefundCount", description = "processedAdminRefundCount returned by the service") public Long processedAdminRefundCount;
        @Schema(name = "pendingAdminRefundCount", description = "pendingAdminRefundCount returned by the service") public Long pendingAdminRefundCount;
        @Schema(name = "processedAdminRefundsWithUnknownBasis", description = "processedAdminRefundsWithUnknownBasis returned by the service") public Long processedAdminRefundsWithUnknownBasis;
        @Schema(name = "adminRefundProviderReferencesAreIndependentlyVerified", description = "adminRefundProviderReferencesAreIndependentlyVerified returned by the service") public Boolean adminRefundProviderReferencesAreIndependentlyVerified;
        @Schema(name = "sellerReportedRefundsAreIndependentlyVerified", description = "sellerReportedRefundsAreIndependentlyVerified returned by the service") public Boolean sellerReportedRefundsAreIndependentlyVerified;
        @Schema(name = "sellerConfirmedReturnRefundsAreIndependentlyVerified", description = "sellerConfirmedReturnRefundsAreIndependentlyVerified returned by the service") public Boolean sellerConfirmedReturnRefundsAreIndependentlyVerified;
        @Schema(name = "deliveryUnresolvedOrders", description = "deliveryUnresolvedOrders returned by the service") public Long deliveryUnresolvedOrders;
        @Schema(name = "notes", description = "notes returned by the service") public List<String> notes;
    }

    @Schema(name = "AdminInvoicePreviewLine", description = "Source-derived service response projection")
    public static class AdminInvoicePreviewLine {
        @Schema(name = "SOURCE_TYPE", description = "SOURCE_TYPE returned by the service") public String sourceType;
        @Schema(name = "SOURCE_ID", description = "SOURCE_ID returned by the service") public String sourceId;
        @Schema(name = "ORDER_ID", description = "ORDER_ID returned by the service") public String orderId;
        @Schema(name = "DESCRIPTION", description = "DESCRIPTION returned by the service") public String DESCRIPTION;
        @Schema(name = "BASIS_AMOUNT", description = "BASIS_AMOUNT returned by the service") public BigDecimal basisAmount;
        @Schema(name = "RATE", description = "RATE returned by the service") public BigDecimal RATE;
        @Schema(name = "LINE_AMOUNT", description = "LINE_AMOUNT returned by the service") public BigDecimal lineAmount;
        @Schema(name = "CREATED_AT", description = "CREATED_AT returned by the service") public LocalDateTime createdAt;
    }

    @Schema(name = "AdminExistingInvoiceRow", description = "Source-derived service response projection")
    public static class AdminExistingInvoiceRow {
        @Schema(name = "INVOICE_ID", description = "INVOICE_ID returned by the service") public String invoiceId;
        @Schema(name = "STATUS", description = "Database invoice status returned on idempotent replay") public String legacyStatus;
        @Schema(name = "TOTAL_AMOUNT", description = "Database total amount returned on idempotent replay") public BigDecimal legacyTotalAmount;
        @Schema(name = "ISSUED_AT", description = "ISSUED_AT returned by the service") public LocalDateTime issuedAt;
    }

    @Schema(name = "AdminSellerInvoicePreview", description = "Source-derived service response projection")
    public static class AdminSellerInvoicePreview {
        @Schema(name = "sellerId", description = "sellerId returned by the service") public String sellerId;
        @Schema(name = "storeName", description = "storeName returned by the service") public String storeName;
        @Schema(name = "periodStart", description = "periodStart returned by the service") public LocalDate periodStart;
        @Schema(name = "periodEnd", description = "periodEnd returned by the service") public LocalDate periodEnd;
        @Schema(name = "currency", description = "currency returned by the service") public String currency;
        @Schema(name = "lines", description = "lines returned by the service") public List<AdminInvoicePreviewLine> lines;
        @Schema(name = "lineCount", description = "lineCount returned by the service") public Integer lineCount;
        @Schema(name = "subtotal", description = "subtotal returned by the service") public BigDecimal subtotal;
        @Schema(name = "taxAmount", description = "taxAmount returned by the service") public BigDecimal taxAmount;
        @Schema(name = "taxStatus", description = "taxStatus returned by the service") public String taxStatus;
        @Schema(name = "totalAmount", description = "totalAmount returned by the service") public BigDecimal totalAmount;
        @Schema(name = "documentType", description = "documentType returned by the service") public String documentType;
        @Schema(name = "statutoryTaxInvoice", description = "statutoryTaxInvoice returned by the service") public Boolean statutoryTaxInvoice;
        @Schema(name = "emailDelivery", description = "emailDelivery returned by the service") public String emailDelivery;
        @Schema(name = "existingInvoice", description = "existingInvoice returned by the service") public AdminExistingInvoiceRow existingInvoice;
        @Schema(name = "canIssue", description = "canIssue returned by the service") public Boolean canIssue;
        @Schema(name = "notice", description = "notice returned by the service") public String notice;
    }

    @Schema(name = "AdminSellerInvoiceIssueResult", description = "Source-derived service response projection")
    public static class AdminSellerInvoiceIssueResult {
        @Schema(name = "invoiceId", description = "invoiceId returned by the service") public String invoiceId;
        @Schema(name = "sellerId", description = "sellerId returned by the service") public String sellerId;
        @Schema(name = "periodStart", description = "periodStart returned by the service") public LocalDate periodStart;
        @Schema(name = "periodEnd", description = "periodEnd returned by the service") public LocalDate periodEnd;
        @Schema(name = "subtotal", description = "subtotal returned by the service") public BigDecimal subtotal;
        @Schema(name = "taxAmount", description = "taxAmount returned by the service") public BigDecimal taxAmount;
        @Schema(name = "taxStatus", description = "taxStatus returned by the service") public String taxStatus;
        @Schema(name = "totalAmount", description = "totalAmount returned by the service") public BigDecimal totalAmount;
        @Schema(name = "status", description = "status returned by the service") public String status;
        @Schema(name = "paidAmount", description = "paidAmount returned by the service") public BigDecimal paidAmount;
        @Schema(name = "outstandingAmount", description = "outstandingAmount returned by the service") public BigDecimal outstandingAmount;
        @Schema(name = "created", description = "created returned by the service") public Boolean created;
        @Schema(name = "idempotentReplay", description = "idempotentReplay returned by the service") public Boolean idempotentReplay;
        @Schema(name = "documentType", description = "documentType returned by the service") public String documentType;
        @Schema(name = "statutoryTaxInvoice", description = "statutoryTaxInvoice returned by the service") public Boolean statutoryTaxInvoice;
        @Schema(name = "emailDelivery", description = "emailDelivery returned by the service") public String emailDelivery;
        @Schema(name = "INVOICE_ID", description = "INVOICE_ID returned by the service") public String legacyInvoiceId;
        @Schema(name = "STATUS", description = "STATUS returned by the service") public String legacyStatus;
        @Schema(name = "TOTAL_AMOUNT", description = "TOTAL_AMOUNT returned by the service") public BigDecimal legacyTotalAmount;
    }

    @Schema(name = "SellerCreditNoticeReadResult", description = "Source-derived service response projection")
    public static class SellerCreditNoticeReadResult {
        @Schema(name = "noticeId", description = "noticeId returned by the service") public String noticeId;
        @Schema(name = "read", description = "read returned by the service") public Boolean read;
    }


    @Schema(name = "AdminFinancialSnapshotRow", description = "Source-derived immutable financial reconciliation projection")
    public static class AdminFinancialSnapshotRow {
        @Schema(name = "SNAPSHOT_ID", description = "SNAPSHOT_ID returned by the service") public String snapshotId;
        @Schema(name = "ORDER_ID", description = "ORDER_ID returned by the service") public String orderId;
        @Schema(name = "SNAPSHOT_VERSION", description = "SNAPSHOT_VERSION returned by the service") public Integer snapshotVersion;
        @Schema(name = "CURRENCY_CODE", description = "CURRENCY_CODE returned by the service") public String currencyCode;
        @Schema(name = "PRODUCT_SUBTOTAL", description = "PRODUCT_SUBTOTAL returned by the service") public BigDecimal productSubtotal;
        @Schema(name = "BILL_DISCOUNT_AMOUNT", description = "BILL_DISCOUNT_AMOUNT returned by the service") public BigDecimal billDiscountAmount;
        @Schema(name = "COUPON_DISCOUNT_AMOUNT", description = "COUPON_DISCOUNT_AMOUNT returned by the service") public BigDecimal couponDiscountAmount;
        @Schema(name = "BUYER_DELIVERY_FEE", description = "BUYER_DELIVERY_FEE returned by the service") public BigDecimal buyerDeliveryFee;
        @Schema(name = "BUYER_PLATFORM_FEE", description = "BUYER_PLATFORM_FEE returned by the service") public BigDecimal buyerPlatformFee;
        @Schema(name = "PRODUCT_TAX_AMOUNT", description = "PRODUCT_TAX_AMOUNT returned by the service") public BigDecimal productTaxAmount;
        @Schema(name = "BUYER_SERVICE_TAX_AMOUNT", description = "BUYER_SERVICE_TAX_AMOUNT returned by the service") public BigDecimal buyerServiceTaxAmount;
        @Schema(name = "KU_TAX_PROFILE_ID", description = "KU_TAX_PROFILE_ID returned by the service") public String kuTaxProfileId;
        @Schema(name = "KU_REGISTRATION_STATUS", description = "KU_REGISTRATION_STATUS returned by the service") public String kuRegistrationStatus;
        @Schema(name = "KU_GSTIN", description = "KU_GSTIN returned by the service") public String kuGstin;
        @Schema(name = "KU_LEGAL_ENTITY_NAME", description = "KU_LEGAL_ENTITY_NAME returned by the service") public String kuLegalEntityName;
        @Schema(name = "KU_PLACE_OF_SUPPLY", description = "KU_PLACE_OF_SUPPLY returned by the service") public String kuPlaceOfSupply;
        @Schema(name = "KU_TAX_PROFILE_APPROVED", description = "KU_TAX_PROFILE_APPROVED returned by the service") public Integer kuTaxProfileApproved;
        @Schema(name = "SELLER_TAX_REGIME", description = "SELLER_TAX_REGIME returned by the service") public String sellerTaxRegime;
        @Schema(name = "SELLER_GSTIN", description = "SELLER_GSTIN returned by the service") public String sellerGstin;
        @Schema(name = "SELLER_PLACE_OF_SUPPLY", description = "SELLER_PLACE_OF_SUPPLY returned by the service") public String sellerPlaceOfSupply;
        @Schema(name = "SELLER_TAX_PROFILE_APPROVED", description = "SELLER_TAX_PROFILE_APPROVED returned by the service") public Integer sellerTaxProfileApproved;
        @Schema(name = "DELIVERY_SUPPLIER_MODEL", description = "DELIVERY_SUPPLIER_MODEL returned by the service") public String deliverySupplierModel;
        @Schema(name = "DELIVERY_CLASSIFICATION_ID", description = "DELIVERY_CLASSIFICATION_ID returned by the service") public String deliveryClassificationId;
        @Schema(name = "DELIVERY_CLASSIFICATION_APPROVED", description = "DELIVERY_CLASSIFICATION_APPROVED returned by the service") public Integer deliveryClassificationApproved;
        @Schema(name = "COMMISSION_BASIS_AMOUNT", description = "COMMISSION_BASIS_AMOUNT returned by the service") public BigDecimal commissionBasisAmount;
        @Schema(name = "COMMISSION_BASIS_STATUS", description = "COMMISSION_BASIS_STATUS returned by the service") public String commissionBasisStatus;
        @Schema(name = "COMMISSION_PRICING_MODEL", description = "COMMISSION_PRICING_MODEL returned by the service") public String commissionPricingModel;
        @Schema(name = "COMMISSION_RATE", description = "COMMISSION_RATE returned by the service") public BigDecimal commissionRate;
        @Schema(name = "COMMISSION_TERM_ID", description = "COMMISSION_TERM_ID returned by the service") public String commissionTermId;
        @Schema(name = "SELLER_PLATFORM_FEE_MODEL", description = "SELLER_PLATFORM_FEE_MODEL returned by the service") public String sellerPlatformFeeModel;
        @Schema(name = "SELLER_PLATFORM_FEE_VALUE", description = "SELLER_PLATFORM_FEE_VALUE returned by the service") public BigDecimal sellerPlatformFeeValue;
        @Schema(name = "SELLER_PLATFORM_FEE_ACTIVE", description = "SELLER_PLATFORM_FEE_ACTIVE returned by the service") public Integer sellerPlatformFeeActive;
        @Schema(name = "SELLER_PLATFORM_FEE_RULE_ID", description = "SELLER_PLATFORM_FEE_RULE_ID returned by the service") public String sellerPlatformFeeRuleId;
        @Schema(name = "SELLER_PLATFORM_FEE_BASIS_AMOUNT", description = "SELLER_PLATFORM_FEE_BASIS_AMOUNT returned by the service") public BigDecimal sellerPlatformFeeBasisAmount;
        @Schema(name = "ORDER_TOTAL", description = "ORDER_TOTAL returned by the service") public BigDecimal orderTotal;
        @Schema(name = "TAX_STATUS", description = "TAX_STATUS returned by the service") public String taxStatus;
        @Schema(name = "RULE_SET_VERSION", description = "RULE_SET_VERSION returned by the service") public String ruleSetVersion;
        @Schema(name = "SNAPSHOT_HASH", description = "SNAPSHOT_HASH returned by the service") public String snapshotHash;
        @Schema(name = "CREATED_BY", description = "CREATED_BY returned by the service") public String createdBy;
        @Schema(name = "CREATED_AT", description = "CREATED_AT returned by the service") public LocalDateTime createdAt;
        @Schema(name = "ORDER_STATUS", description = "ORDER_STATUS returned by the service") public String orderStatus;
        @Schema(name = "PAYMENT_STATUS", description = "PAYMENT_STATUS returned by the service") public String paymentStatus;
        @Schema(name = "PLACED_AT", description = "PLACED_AT returned by the service") public LocalDateTime placedAt;
    }

    @Schema(name = "AdminFinancialComponentRow", description = "Source-derived immutable financial reconciliation projection")
    public static class AdminFinancialComponentRow {
        @Schema(name = "COMPONENT_KEY", description = "COMPONENT_KEY returned by the service") public String componentKey;
        @Schema(name = "COMPONENT_TYPE", description = "COMPONENT_TYPE returned by the service") public String componentType;
        @Schema(name = "SOURCE_TYPE", description = "SOURCE_TYPE returned by the service") public String sourceType;
        @Schema(name = "SOURCE_ID", description = "SOURCE_ID returned by the service") public String sourceId;
        @Schema(name = "PRODUCT_ID", description = "PRODUCT_ID returned by the service") public String productId;
        @Schema(name = "DESCRIPTION", description = "DESCRIPTION returned by the service") public String DESCRIPTION;
        @Schema(name = "BASIS_AMOUNT", description = "BASIS_AMOUNT returned by the service") public BigDecimal basisAmount;
        @Schema(name = "RATE", description = "RATE returned by the service") public BigDecimal RATE;
        @Schema(name = "TAX_AMOUNT", description = "TAX_AMOUNT returned by the service") public BigDecimal taxAmount;
        @Schema(name = "AMOUNT", description = "AMOUNT returned by the service") public BigDecimal AMOUNT;
        @Schema(name = "TAX_STATUS", description = "TAX_STATUS returned by the service") public String taxStatus;
        @Schema(name = "TAX_RULE_ID", description = "TAX_RULE_ID returned by the service") public String taxRuleId;
        @Schema(name = "DISPLAY_ORDER", description = "DISPLAY_ORDER returned by the service") public Integer displayOrder;
    }

    @Schema(name = "AdminFinancialLedgerRow", description = "Source-derived immutable financial reconciliation projection")
    public static class AdminFinancialLedgerRow {
        @Schema(name = "LEDGER_ID", description = "LEDGER_ID returned by the service") public String ledgerId;
        @Schema(name = "ENTRY_TYPE", description = "ENTRY_TYPE returned by the service") public String entryType;
        @Schema(name = "BASIS_AMOUNT", description = "BASIS_AMOUNT returned by the service") public BigDecimal basisAmount;
        @Schema(name = "RATE", description = "RATE returned by the service") public BigDecimal RATE;
        @Schema(name = "AMOUNT", description = "AMOUNT returned by the service") public BigDecimal AMOUNT;
        @Schema(name = "DESCRIPTION", description = "DESCRIPTION returned by the service") public String DESCRIPTION;
        @Schema(name = "CREATED_AT", description = "CREATED_AT returned by the service") public LocalDateTime createdAt;
    }

    @Schema(name = "AdminFinancialSellerChargeRow", description = "Source-derived immutable financial reconciliation projection")
    public static class AdminFinancialSellerChargeRow {
        @Schema(name = "CHARGE_ID", description = "CHARGE_ID returned by the service") public String chargeId;
        @Schema(name = "CHARGE_TYPE", description = "CHARGE_TYPE returned by the service") public String chargeType;
        @Schema(name = "BASIS_AMOUNT", description = "BASIS_AMOUNT returned by the service") public BigDecimal basisAmount;
        @Schema(name = "RATE", description = "RATE returned by the service") public BigDecimal RATE;
        @Schema(name = "AMOUNT", description = "AMOUNT returned by the service") public BigDecimal AMOUNT;
        @Schema(name = "DESCRIPTION", description = "DESCRIPTION returned by the service") public String DESCRIPTION;
        @Schema(name = "CREATED_AT", description = "CREATED_AT returned by the service") public LocalDateTime createdAt;
    }

    @Schema(name = "AdminReconciliationOrderDetail", description = "Source-derived immutable financial reconciliation projection")
    public static class AdminReconciliationOrderDetail {
        @Schema(name = "snapshot", description = "snapshot returned by the service") public AdminFinancialSnapshotRow snapshot;
        @Schema(name = "components", description = "components returned by the service") public List<AdminFinancialComponentRow> components;
        @Schema(name = "commissionLedger", description = "commissionLedger returned by the service") public List<AdminFinancialLedgerRow> commissionLedger;
        @Schema(name = "sellerCharges", description = "sellerCharges returned by the service") public List<AdminFinancialSellerChargeRow> sellerCharges;
    }

}
