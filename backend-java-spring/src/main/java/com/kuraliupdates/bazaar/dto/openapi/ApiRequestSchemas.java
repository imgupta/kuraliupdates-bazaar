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
}
