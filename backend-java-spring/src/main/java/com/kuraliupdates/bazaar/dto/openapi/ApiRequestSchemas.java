package com.kuraliupdates.bazaar.dto.openapi;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Explicit OpenAPI request models for legacy endpoints that intentionally keep
 * Map-based runtime binding. These types document the accepted JSON shape
 * without changing request deserialization or service behavior.
 */
public final class ApiRequestSchemas {
    private ApiRequestSchemas() {}


    @Schema(name = "AdminSellerLocationReview", description = "Admin decision and optional coordinate pair for a seller store location.")
    public static class AdminSellerLocationReview {
        @Schema(description = "Explicit verification decision", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean verified;
        @Schema(description = "Latitude in decimal degrees; must be supplied together with longitude", example = "30.8321")
        public Double latitude;
        @Schema(description = "Longitude in decimal degrees; must be supplied together with latitude", example = "76.6423")
        public Double longitude;
        @Schema(description = "Review reason; required when rejecting and limited to 500 characters", example = "Store pin matches the verified storefront")
        public String reason;
    }

    @Schema(name = "AdminIssueStatusUpdate", description = "New status for an admin order issue.")
    public static class AdminIssueStatusUpdate {
        @Schema(description = "Requested issue status", requiredMode = Schema.RequiredMode.REQUIRED, example = "RESOLVED")
        public String status;
    }

    @Schema(name = "ComplaintSuspensionPolicyUpdate", description = "Complaint count threshold used by the suspension policy.")
    public static class ComplaintSuspensionPolicyUpdate {
        @Schema(description = "Positive whole-number complaint threshold", requiredMode = Schema.RequiredMode.REQUIRED, example = "3", minimum = "1")
        public Integer threshold;
    }

    @Schema(name = "SellerCodSettingUpdate", description = "Enable or disable cash-on-delivery for the seller.")
    public static class SellerCodSettingUpdate {
        @Schema(description = "Whether COD is enabled", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean enabled;
    }

    @Schema(name = "SellerPaymentDestinationActivation", description = "Activate or deactivate the seller's reviewed payment destination.")
    public static class SellerPaymentDestinationActivation {
        @Schema(description = "Whether the payment destination is active", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean active;
    }

    @Schema(name = "SellerPaymentDestinationReview", description = "Admin review decision for a seller payment destination.")
    public static class SellerPaymentDestinationReview {
        @Schema(description = "Approve or reject the destination", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean approve;
        @Schema(description = "Activate the destination after approval; cannot be true when approve is false", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean activate;
        @Schema(description = "Nonblank admin review reason, 1–500 characters", requiredMode = Schema.RequiredMode.REQUIRED, example = "Bank account ownership verified")
        public String reason;
    }

    @Schema(name = "BuyerReturnRequest", description = "Request return of a quantity from an order line.")
    public static class BuyerReturnRequest {
        @Schema(description = "Order item identifier", requiredMode = Schema.RequiredMode.REQUIRED, example = "item-123")
        public String itemId;
        @Schema(description = "Positive quantity requested for return", requiredMode = Schema.RequiredMode.REQUIRED, example = "1", minimum = "1")
        public Integer quantity;
        @Schema(description = "Reason for requesting the return", requiredMode = Schema.RequiredMode.REQUIRED, example = "Item was damaged")
        public String reason;
    }

    @Schema(name = "SellerReturnDecision", description = "Seller approval or rejection of a return request.")
    public static class SellerReturnDecision {
        @Schema(description = "Whether the seller approves the return", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean approve;
        @Schema(description = "Reason for the decision", example = "Eligible under the return policy")
        public String reason;
    }

    @Schema(name = "SellerReturnReceipt", description = "Inspection result recorded when the seller receives returned goods.")
    public static class SellerReturnReceipt {
        @Schema(description = "Quantity accepted after inspection", requiredMode = Schema.RequiredMode.REQUIRED, example = "1", minimum = "0")
        public Integer acceptedQuantity;
        @Schema(description = "Observed item condition", example = "UNOPENED")
        public String condition;
        @Schema(description = "Optional inspection note", example = "Packaging intact")
        public String note;
    }

    @Schema(name = "SellerReturnRefund", description = "Seller's refund action and external transfer reference.")
    public static class SellerReturnRefund {
        @Schema(description = "Refund action supported by the return workflow", requiredMode = Schema.RequiredMode.REQUIRED, example = "REFUND")
        public String action;
        @Schema(description = "Refund method", example = "UPI")
        public String method;
        @Schema(description = "External refund transaction reference", example = "UTR123456789")
        public String reference;
    }

    @Schema(name = "DeliveryReturnReference", description = "Delivery partner reference recorded for a return pickup or handover.")
    public static class DeliveryReturnReference {
        @Schema(description = "Pickup or handover proof reference", requiredMode = Schema.RequiredMode.REQUIRED, example = "RET-PICKUP-2026-001")
        public String reference;
    }

    @Schema(name = "SellerApplicationAgreement", description = "Seller's explicit acceptance of the seller agreement.")
    public static class SellerApplicationAgreement {
        @Schema(description = "Must be true to submit the seller application as the applicant", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean agreementAccepted;
    }

    @Schema(name = "SellerApplicationStatusUpdate", description = "Admin application status transition and optional reason.")
    public static class SellerApplicationStatusUpdate {
        @Schema(description = "Target status: UNDER_REVIEW, ACTION_REQUIRED, APPROVED or REJECTED", requiredMode = Schema.RequiredMode.REQUIRED, example = "ACTION_REQUIRED")
        public String status;
        @Schema(description = "Required for ACTION_REQUIRED and REJECTED; maximum 1,000 characters", example = "Please upload a clearer shop-front photograph")
        public String reason;
    }

    @Schema(name = "SellerApplicationAssignment", description = "Assign the application to an active administrator, or null/blank to clear assignment.")
    public static class SellerApplicationAssignment {
        @Schema(description = "Active administrator user ID; null or blank clears assignment", example = "admin-user-123")
        public String assignedTo;
    }

    @Schema(name = "SellerApplicationDocumentReview", description = "Admin decision for an uploaded seller application document.")
    public static class SellerApplicationDocumentReview {
        @Schema(description = "Document decision", requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"VERIFIED", "REJECTED"}, example = "REJECTED")
        public String decision;
        @Schema(description = "Reason required for a rejected document; maximum 1,000 characters", maxLength = 1000, example = "The document image is unreadable")
        public String reason;
    }

    @Schema(name = "BuyerUtrSubmission", description = "Buyer-submitted UPI transfer reference for an order.")
    public static class BuyerUtrSubmission {
        @Schema(description = "Bank/UPI transaction reference", requiredMode = Schema.RequiredMode.REQUIRED, example = "UTR202612240001")
        public String utrReference;
        @Schema(description = "Client-generated idempotency key", requiredMode = Schema.RequiredMode.REQUIRED, example = "payment-utr-order-123-1")
        public String idempotencyKey;
    }

    @Schema(name = "BuyerPaymentRefundRequest", description = "Buyer request for a payment refund.")
    public static class BuyerPaymentRefundRequest {
        @Schema(description = "Reason for requesting a refund", requiredMode = Schema.RequiredMode.REQUIRED, example = "Payment was debited but order was cancelled")
        public String reason;
    }

    @Schema(name = "BuyerOrderIssueRequest", description = "Buyer report of an order/payment issue.")
    public static class BuyerOrderIssueRequest {
        @Schema(description = "Issue category", requiredMode = Schema.RequiredMode.REQUIRED, example = "PAYMENT_NOT_REFLECTED")
        public String issueType;
        @Schema(description = "Description of the issue", requiredMode = Schema.RequiredMode.REQUIRED, example = "UPI payment was debited but the order still shows awaiting payment")
        public String description;
    }

    @Schema(name = "DeliveryAvailabilityUpdate", description = "Delivery partner availability flag.")
    public static class DeliveryAvailabilityUpdate {
        @Schema(description = "Whether the authenticated delivery partner is available for jobs", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean available;
    }

    @Schema(name = "DeliveryOtpVerification", description = "Four-digit delivery handover OTP.")
    public static class DeliveryOtpVerification {
        @Schema(description = "Four numeric digits supplied by the customer", requiredMode = Schema.RequiredMode.REQUIRED, example = "1234", pattern = "^[0-9]{4}$")
        public String otp;
    }

    @Schema(name = "SellerStoreAvailabilityUpdate", description = "Open/closed state for the authenticated seller store.")
    public static class SellerStoreAvailabilityUpdate {
        @Schema(description = "Whether the seller store is open for orders", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean open;
    }

    @Schema(name = "SellerUnavailableOrderItem", description = "One order item and unavailable quantity.")
    public static class SellerUnavailableOrderItem {
        @Schema(description = "Order item identifier", requiredMode = Schema.RequiredMode.REQUIRED, example = "item-123")
        public String itemId;
        @Schema(description = "Positive unavailable quantity", requiredMode = Schema.RequiredMode.REQUIRED, example = "1", minimum = "1")
        public Integer unavailableQuantity;
    }

    @Schema(name = "SellerUnavailableItemsRequest", description = "Unavailable item selection for an accepted seller order.")
    public static class SellerUnavailableItemsRequest {
        @Schema(description = "One or more unavailable order items", requiredMode = Schema.RequiredMode.REQUIRED)
        public java.util.List<SellerUnavailableOrderItem> items;
        @Schema(description = "Reason for unavailable items", requiredMode = Schema.RequiredMode.REQUIRED, example = "Supplier could not fulfil the selected quantity")
        public String reason;
    }

    @Schema(name = "SellerRefundStartRequest", description = "Version of the buyer refund destination last revealed to the seller.")
    public static class SellerRefundStartRequest {
        @Schema(description = "Destination version returned by the audited reveal endpoint", requiredMode = Schema.RequiredMode.REQUIRED, example = "v1-20261224")
        public String destinationVersion;
    }

    @Schema(name = "SellerRefundCompletionRequest", description = "External transfer reference for a seller-executed refund.")
    public static class SellerRefundCompletionRequest {
        @Schema(description = "Bank/UPI transfer reference", requiredMode = Schema.RequiredMode.REQUIRED, example = "UTR202612240001")
        public String reference;
    }

    @Schema(name = "SellerRefundFailureRequest", description = "Seller confirmation that an external refund did not transfer.")
    public static class SellerRefundFailureRequest {
        @Schema(description = "Must be true only after confirming that no transfer occurred", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean confirmsNoTransfer;
        @Schema(description = "Reason the external transfer failed", example = "Bank rejected the transfer")
        public String reason;
    }

    @Schema(name = "SellerRegistrationLeadStart", description = "Contact details for a seller-registration lead.")
    public static class SellerRegistrationLeadStart {
        @Schema(description = "Owner name, maximum 150 characters", example = "Aman Singh", maxLength = 150)
        public String ownerName;
        @Schema(description = "Email address, maximum 254 characters", example = "owner@example.in", maxLength = 254)
        public String email;
        @Schema(description = "Phone number; up to 30 submitted characters before normalization", example = "9876543210", maxLength = 30)
        public String phone;
    }

    @Schema(name = "SellerRegistrationContactOtpVerification", description = "Email and phone OTPs sent for seller registration lead verification.")
    public static class SellerRegistrationContactOtpVerification {
        @Schema(description = "Email OTP", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
        public String emailOtp;
        @Schema(description = "Phone OTP", requiredMode = Schema.RequiredMode.REQUIRED, example = "654321")
        public String phoneOtp;
    }

    @Schema(name = "SellerRegistrationCallbackRequest", description = "Callback consent and preferred contact time.")
    public static class SellerRegistrationCallbackRequest {
        @Schema(description = "Explicit consent to receive a callback", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean consent;
        @Schema(description = "Preferred callback time", example = "Weekday afternoon")
        public String preferredTime;
    }


    @Schema(name = "AdminBuyerProfilePatch", description = "Buyer contact and address fields edited by a root administrator.")
    public static class AdminBuyerProfilePatch {
        @Schema(description = "Buyer display name, required, maximum 150 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 150, example = "Aman Singh")
        public String name;
        @Schema(description = "Unique buyer email address", requiredMode = Schema.RequiredMode.REQUIRED, example = "buyer@example.in", maxLength = 254)
        public String email;
        @Schema(description = "Ten-digit Indian mobile number", requiredMode = Schema.RequiredMode.REQUIRED, example = "9876543210")
        public String phone;
        @Schema(description = "Buyer locality, maximum 150 characters", maxLength = 150, example = "Kurali")
        public String locality;
        @Schema(description = "Buyer postal address, maximum 500 characters", maxLength = 500, example = "House 12, Main Market")
        public String address;
        @Schema(description = "Formatted address, maximum 500 characters", maxLength = 500)
        public String formattedAddress;
    }

    @Schema(name = "AdminAccountStatusUpdate", description = "Activate, suspend or revoke a user account.")
    public static class AdminAccountStatusUpdate {
        @Schema(description = "ACTIVE, SUSPENDED or REVOKED", requiredMode = Schema.RequiredMode.REQUIRED, example = "SUSPENDED")
        public String status;
        @Schema(description = "Required for SUSPENDED and REVOKED", example = "Repeated policy violations")
        public String reason;
    }

    @Schema(name = "AdminSellerProfilePatch", description = "Editable seller store profile fields.")
    public static class AdminSellerProfilePatch {
        @Schema(description = "Store name, required, maximum 255 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 255, example = "Kurali Fresh Mart")
        public String storeName;
        @Schema(description = "Owner name, required, maximum 150 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 150, example = "Aman Singh")
        public String ownerName;
        @Schema(description = "Contact phone; normalized to 10–15 digits", requiredMode = Schema.RequiredMode.REQUIRED, example = "9876543210")
        public String phone;
        @Schema(description = "Seller category, required, maximum 100 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100, example = "Grocery")
        public String category;
        @Schema(description = "Store address, required, maximum 500 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 500)
        public String address;
        @Schema(description = "Locality, required, maximum 150 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 150, example = "Kurali")
        public String locality;
        @Schema(description = "Store description, maximum 4,000 characters", maxLength = 4000)
        public String description;
    }

    @Schema(name = "DailyHelpTurnaroundConfigurationUpdate", description = "Admin Daily Help turnaround buffer.")
    public static class DailyHelpTurnaroundConfigurationUpdate {
        @Schema(description = "Turnaround buffer in whole minutes, from 0 to 120", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "120", example = "15")
        public Integer turnaroundBufferMinutes;
    }

    @Schema(name = "ReturnPolicyUpdate", description = "Category-specific returnability and return-window policy.")
    public static class ReturnPolicyUpdate {
        @Schema(description = "Category name, PRODUCT:identifier or * default; maximum 100 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100, example = "GROCERY")
        public String category;
        @Schema(description = "Whether products in this category are returnable", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean returnable;
        @Schema(description = "Whole number of return-window days; 1–90 when returnable, 0–90 otherwise", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "90", example = "7")
        public Integer returnWindowDays;
    }

    @Schema(name = "AdminDeliveryConfigurationUpdate", description = "Admin-controlled delivery radius, batching, fee, payout, OTP and route constraints. All core numeric values are required; route extension fields are optional and retain current values when omitted.")
    public static class AdminDeliveryConfigurationUpdate {
        @Schema(description = "Nearby seller radius in km, 0.5–50", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0.5", maximum = "50", example = "2")
        public BigDecimal nearbyRadiusKm;
        @Schema(description = "Maximum sellers in a batch, 1–10", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "10", example = "3")
        public BigDecimal maxSellersPerBatch;
        @Schema(description = "Maximum route length in km, 1–100", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "100", example = "8")
        public BigDecimal maxRouteKm;
        @Schema(description = "Customer base delivery fee, 0–10,000", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "10000", example = "35")
        public BigDecimal customerBaseFee;
        @Schema(description = "Customer per-km fee, 0–1,000", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "1000", example = "0")
        public BigDecimal customerPerKmFee;
        @Schema(description = "Rider base payout, 0–10,000", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "10000", example = "20")
        public BigDecimal riderBasePayout;
        @Schema(description = "Rider per-km payout, 0–1,000", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "1000", example = "5")
        public BigDecimal riderPerKmPayout;
        @Schema(description = "Maximum rider wait minutes, 0–120", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "120", example = "10")
        public BigDecimal maxWaitMinutes;
        @Schema(description = "Enable delivery batching", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean batchEnabled;
        @Schema(description = "Allow flexible fallback routing", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean flexibleFallback;
        @Schema(description = "Enable store pickup", requiredMode = Schema.RequiredMode.REQUIRED, example = "false")
        public Boolean storePickupEnabled;
        @Schema(description = "OTP resend timeout seconds, 5–300", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "5", maximum = "300", example = "30")
        public BigDecimal otpResendTimeoutSeconds;
        @Schema(description = "Estimated delivery minutes, 0–360; zero clears the ETA", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "360", example = "45")
        public BigDecimal estimatedDeliveryMins;
        @Schema(description = "Optional maximum active orders, 1–10")
        public BigDecimal maxActiveOrders;
        @Schema(description = "Optional maximum pickup stops, 1–20")
        public BigDecimal maxPickupStops;
        @Schema(description = "Optional maximum route detour km, 0–20")
        public BigDecimal maxRouteDetourKm;
        @Schema(description = "Optional multi-order batching switch")
        public Boolean multiOrderBatchingEnabled;
        @Schema(description = "Optional independent-checkout batching switch")
        public Boolean independentCheckoutBatchingEnabled;
        @Schema(description = "Optional permission to add orders after route start")
        public Boolean addOrdersAfterRouteStartEnabled;
        @Schema(description = "Optional delivery-window gap in minutes; null or zero disables independent batching, otherwise 1–240")
        public BigDecimal maxDeliveryWindowGapMins;
    }


    @Schema(name = "SellerApplicationDetails", description = "Seller application fields. The four contact/store identity fields are required. Additional application-specific form properties are retained by the application workflow.", additionalProperties = Schema.AdditionalPropertiesValue.TRUE)
    public static class SellerApplicationDetails {
        @Schema(description = "Owner full name, required, maximum 150 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 150, example = "Aman Singh")
        public String ownerName;
        @Schema(description = "Owner email, required, maximum 254 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 254, example = "owner@example.in")
        public String email;
        @Schema(description = "Ten-digit mobile number after digit normalization", requiredMode = Schema.RequiredMode.REQUIRED, example = "9876543210")
        public String phone;
        @Schema(description = "Shop/store name, required, maximum 150 characters", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 150, example = "Kurali Fresh Mart")
        public String shopName;
        @Schema(description = "Verified seller registration lead identifier, required for seller self-submission", example = "e7c2e9c1-84e6-4f6c-9ef9-1bbd3a6a0f11")
        public String leadId;
        @Schema(description = "GST registration number when applicable", example = "03ABCDE1234F1Z5")
        public String gstNumber;
        @Schema(description = "FSSAI registration/license number when applicable", example = "12345678901234")
        public String fssaiNumber;
        @Schema(description = "Seller agreement acceptance; true is required for applicant submission", example = "true")
        public Boolean agreementAccepted;
    }



    @Schema(name = "AdminOrderDetailsUpdate", description = "Editable buyer contact and delivery address fields for an order.")
    public static class AdminOrderDetailsUpdate {
        @Schema(description = "Buyer name, maximum 150 characters", example = "Aman Singh", maxLength = 150)
        public String buyerName;
        @Schema(description = "Ten-digit buyer mobile number", example = "9876543210")
        public String buyerPhone;
        @Schema(description = "Buyer email, if supplied", example = "buyer@example.in", maxLength = 254)
        public String buyerEmail;
        @Schema(description = "Delivery address, maximum 500 characters", example = "House 12, Main Market", maxLength = 500)
        public String deliveryAddress;
        @Schema(description = "Delivery locality, maximum 150 characters", example = "Kurali", maxLength = 150)
        public String deliveryLocality;
    }

    @Schema(name = "AdminOrderCancellation", description = "Optional reason recorded when an administrator cancels an eligible order.")
    public static class AdminOrderCancellation {
        @Schema(description = "Cancellation reason", example = "Customer requested cancellation")
        public String reason;
    }

    @Schema(name = "AdminOrderItemQuantity", description = "Quantity update for one existing order item.")
    public static class AdminOrderItemQuantity {
        @Schema(description = "Existing order item identifier", requiredMode = Schema.RequiredMode.REQUIRED, example = "item-123")
        public String itemId;
        @Schema(description = "Whole-number quantity from 1 to 999", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "999", example = "2")
        public Integer quantity;
    }

    @Schema(name = "AdminOrderItemsUpdate", description = "Complete quantity set for all existing order items; item IDs must be unique.")
    public static class AdminOrderItemsUpdate {
        @Schema(description = "One quantity entry for each existing order item", requiredMode = Schema.RequiredMode.REQUIRED)
        public java.util.List<AdminOrderItemQuantity> items;
    }

    @Schema(name = "AdminOrderInternalNote", description = "Internal support note; not a buyer-visible message.")
    public static class AdminOrderInternalNote {
        @Schema(description = "Internal note text, 1–2,000 characters", requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 2000, example = "Customer confirmed delivery address by phone")
        public String note;
    }

    @Schema(name = "AdminOrderRefundRequest", description = "Administrator refund request against a paid order.")
    public static class AdminOrderRefundRequest {
        @Schema(description = "Positive refund amount not exceeding the remaining refundable total", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0.01", example = "250.00")
        public BigDecimal amount;
        @Schema(description = "Product commission refund basis excluding GST and delivery; zero for delivery/other-only refunds", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", example = "200.00")
        public BigDecimal commissionRefundBasis;
        @Schema(description = "Refund reason, maximum 500 characters", maxLength = 500, example = "Customer order cancellation")
        public String reason;
    }

    @Schema(name = "AdminOrderRefundProcessed", description = "Payment-provider reference confirming an external refund transfer.")
    public static class AdminOrderRefundProcessed {
        @Schema(description = "Transaction reference, 1–150 characters", requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 150, example = "UTR202612240001")
        public String transactionReference;
    }

    @Schema(name = "PrivacyNoticeAcknowledgement", description = "Acknowledgement of the published privacy notice.")
    public static class PrivacyNoticeAcknowledgement {
        @Schema(description = "Privacy notice version", requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11-16-v1")
        public String version;
        @Schema(description = "Language code: en, hi or pa", example = "en", allowableValues = {"en", "hi", "pa"})
        public String language;
    }

    @Schema(name = "PrivacyRequestCreate", description = "Data principal privacy request.")
    public static class PrivacyRequestCreate {
        @Schema(description = "ACCESS, CORRECTION, ERASURE, WITHDRAW_CONSENT or GRIEVANCE", requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"ACCESS", "CORRECTION", "ERASURE", "WITHDRAW_CONSENT", "GRIEVANCE"}, example = "ACCESS")
        public String type;
        @Schema(description = "Request details, maximum 2,000 characters", maxLength = 2000)
        public String details;
    }

    @Schema(name = "PrivacyRequestUpdate", description = "Admin resolution state and evidence note for a privacy request.")
    public static class PrivacyRequestUpdate {
        @Schema(description = "OPEN, IN_REVIEW, COMPLETED or REJECTED", requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"OPEN", "IN_REVIEW", "COMPLETED", "REJECTED"}, example = "COMPLETED")
        public String status;
        @Schema(description = "Resolution note; required when completing or rejecting; maximum 2,000 characters", maxLength = 2000, example = "Identity verified and requested data export delivered")
        public String resolutionNote;
    }

    @Schema(name = "PrivacyComplianceConfigurationUpdate", description = "JSON object mapping one or more allowed compliance setting keys to string values. Allowed keys: SELLER_GST_REQUIRED, SELLER_FSSAI_REQUIRED_CATEGORIES, SELLER_GST_REQUIRED_CATEGORIES, MINIMUM_REGISTRATION_AGE, ALLOW_MINOR_REGISTRATION, PRIVACY_NOTICE_VERSION, PRIVACY_CONTACT_EMAIL, GRIEVANCE_CONTACT_EMAIL, SELLER_BILL_MALWARE_SCAN_ENABLED and SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED. Boolean values must be true/false; minimum age is 18–100; each value is limited to 2,000 characters.", additionalPropertiesSchema = String.class)
    public static class PrivacyComplianceConfigurationUpdate extends java.util.LinkedHashMap<String, String> {
    }

    @Schema(name = "AuthRegistrationCheck", description = "Contact identity and requested role for registration eligibility check.")
    public static class AuthRegistrationCheck {
        @Schema(description = "Email address", example = "buyer@example.in")
        public String email;
        @Schema(description = "Mobile number", example = "9876543210")
        public String phone;
        @Schema(description = "Requested role", allowableValues = {"BUYER", "SELLER", "DELIVERY", "DAILY_HELP"}, example = "SELLER")
        public String role;
    }

    @Schema(name = "AuthPortalHandoffCreate", description = "Target registered role for a one-time portal handoff.")
    public static class AuthPortalHandoffCreate {
        @Schema(description = "A role already registered on the authenticated account", requiredMode = Schema.RequiredMode.REQUIRED, example = "SELLER")
        public String role;
    }

    @Schema(name = "AuthPortalHandoffRedeem", description = "One-time portal handoff code.")
    public static class AuthPortalHandoffRedeem {
        @Schema(description = "Short-lived single-use handoff code", requiredMode = Schema.RequiredMode.REQUIRED, example = "one-time-code")
        public String code;
    }

    @Schema(name = "AuthLogout", description = "Optional legacy bearer token for non-cookie clients; browser sessions should use the HttpOnly session cookie.")
    public static class AuthLogout {
        @Schema(description = "Legacy bearer token; optional when session cookie is present")
        public String token;
    }

    @Schema(name = "AdminDeliveryCommissionUpdate", description = "Delivery commission proposal with audit reason and evidence.")
    public static class AdminDeliveryCommissionUpdate {
        @Schema(description = "Commission percentage, >=0 and <100 with at most four decimal places", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", exclusiveMaximum = true, maximum = "100", example = "5.0000")
        public BigDecimal rate;
        @Schema(description = "Nonblank change reason", requiredMode = Schema.RequiredMode.REQUIRED, example = "Updated commercial agreement")
        public String changeReason;
        @Schema(description = "Evidence reference for the commercial approval", requiredMode = Schema.RequiredMode.REQUIRED, example = "AGREEMENT-2026-12")
        public String evidenceReference;
    }


    @Schema(name = "SellerRegistrationOtpConfigurationUpdate", description = "Admin-controlled registration contact OTP channels; at least one channel must remain enabled.")
    public static class SellerRegistrationOtpConfigurationUpdate {
        @Schema(description = "Enable email OTP verification", requiredMode = Schema.RequiredMode.REQUIRED, example = "true")
        public Boolean emailOtpEnabled;
        @Schema(description = "Enable mobile OTP verification", requiredMode = Schema.RequiredMode.REQUIRED, example = "false")
        public Boolean mobileOtpEnabled;
    }

    @Schema(name = "SellerPaymentDestinationUpdate")
    public static class SellerPaymentDestinationUpdate {
        @Schema(description = "Seller UPI identifier") public String upiId;
        @Schema(description = "Display name of the payee") public String payeeName;
    }

    @Schema(name = "SellerComplaintResponse")
    public static class SellerComplaintResponse {
        @Schema(description = "Seller response, up to 1000 characters") public String response;
    }

    @Schema(name = "SellerPaymentDecision")
    public static class SellerPaymentDecision {
        @Schema(description = "True to confirm payment, false to reject", requiredMode = Schema.RequiredMode.REQUIRED)
        public Boolean confirm;
        @Schema(description = "Opaque revision from the reviewed seller payment", pattern = "^[0-9a-f]{64}$", requiredMode = Schema.RequiredMode.REQUIRED)
        public String submissionRevision;
        @Schema(description = "Decision reason") public String reason;
    }

    @Schema(name = "SellerPaymentRefundAction")
    public static class SellerPaymentRefundAction {
        @Schema(description = "Refund action") public String action;
        @Schema(description = "Refund transaction reference") public String reference;
        @Schema(description = "Refund reason") public String reason;
    }

}
