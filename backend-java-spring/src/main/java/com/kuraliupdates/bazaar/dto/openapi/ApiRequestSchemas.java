package com.kuraliupdates.bazaar.dto.openapi;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Explicit OpenAPI request models for legacy endpoints that intentionally keep
 * Map-based runtime binding. These types document the accepted JSON shape
 * without changing request deserialization or service behavior.
 */
public final class ApiRequestSchemas {
    private ApiRequestSchemas() {}

    @Schema(name = "AdminSellerProfilePatch", description = "Editable seller profile fields. Omit fields that should remain unchanged.")
    public static class AdminSellerProfilePatch {
        @Schema(description = "Seller display/store name", example = "Kurali Fresh Mart")
        public String name;
        @Schema(description = "Seller contact email", example = "store@example.in")
        public String email;
        @Schema(description = "Seller contact phone", example = "9876543210")
        public String phone;
        @Schema(description = "Store address", example = "Main Market, Kurali")
        public String address;
    }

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
        @Schema(description = "Document decision, such as VERIFIED or REJECTED", requiredMode = Schema.RequiredMode.REQUIRED, example = "REJECTED")
        public String decision;
        @Schema(description = "Reason required for a rejected document", example = "The document image is unreadable")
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

}
