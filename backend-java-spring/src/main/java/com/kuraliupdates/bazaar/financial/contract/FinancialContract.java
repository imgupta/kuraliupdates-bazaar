package com.kuraliupdates.bazaar.financial.contract;

import java.time.Instant;

/** G1 vocabulary and immutable contract records only; no resolver, persistence or activation. */
public final class FinancialContract {
    public static final String CURRENCY_INR = "INR";
    public static final int MONEY_SCALE = 2;
    public static final int RATE_SCALE = 4;
    private FinancialContract() { }

    /** Values intentionally match V67 ORDER_FINANCIAL_COMPONENTS.COMPONENT_TYPE. */
    public enum ComponentType {
        PRODUCT_LINE, BILL_DISCOUNT, COUPON_DISCOUNT, BUYER_DELIVERY_FEE,
        BUYER_PLATFORM_FEE, PRODUCT_GST, BUYER_SERVICE_GST, COMMISSION_BASIS,
        COMMISSION, COMMISSION_GST, SELLER_PLATFORM_FEE, SELLER_PLATFORM_FEE_GST,
        ORDER_TOTAL
    }
    public enum ChargeCode {
        PRODUCT_SALE, PRODUCT_DISCOUNT, COUPON_DISCOUNT, PRODUCT_GST,
        BUYER_DELIVERY_FEE, BUYER_PLATFORM_FEE, BUYER_SERVICE_GST,
        SELLER_COMMISSION, COMMISSION_GST, SELLER_PLATFORM_FEE,
        SELLER_PLATFORM_FEE_GST, SELLER_SUBSCRIPTION_FEE, SELLER_AI_USAGE_FEE,
        OTHER_SELLER_CHARGE, SELLER_CREDIT, COMMISSION_REVERSAL,
        COMMISSION_GST_REVERSAL, SELLER_PLATFORM_FEE_REVERSAL,
        BUYER_SERVICE_FEE_REVERSAL, PRODUCT_GST_REVERSAL,
        DELIVERY_PROVIDER_PAYABLE, VERIFIED_SELLER_PAYMENT,
        PREPAID_ALLOCATION, CREDIT_NOTE, DEBIT_NOTE, ORDER_TOTAL
    }
    public enum ComponentOwner { SELLER, KURALI_UPDATES, DELIVERY_PROVIDER, UNRESOLVED }
    public enum Payer { BUYER, SELLER, KURALI_UPDATES, DELIVERY_PROVIDER, UNRESOLVED }
    public enum SupplierModel { SELLER_SUPPLIED, KU_SUPPLIED, INDEPENDENT_PROVIDER, PASS_THROUGH, UNRESOLVED }
    public enum Collector { SELLER, KURALI_UPDATES, DELIVERY_PROVIDER, UNRESOLVED }
    public enum Beneficiary { SELLER, KURALI_UPDATES, DELIVERY_PROVIDER, GOVERNMENT, UNRESOLVED }
    public enum RevenueRecognition { KU_REVENUE, PROVIDER_PAYABLE, PASS_THROUGH, NOT_KU_REVENUE, UNRESOLVED }
    public enum TaxSupplyType { GOODS, SERVICE, UNRESOLVED }
    public enum TaxApplicability { UNASSESSED, TAXABLE, EXEMPT, NIL_RATED, ZERO_RATED, OUT_OF_SCOPE, UNRESOLVED }
    public enum PriceMode { INCLUSIVE, EXCLUSIVE, UNCONFIGURED }
    public enum JurisdictionMode { INTRA_STATE, INTER_STATE, UNRESOLVED }
    public enum TaxComponent { CGST, SGST, IGST, CESS, OTHER, UNRESOLVED }
    public enum FeeModel { FIXED, PERCENTAGE, TIERED, UNCONFIGURED }
    public enum FeeScope { PLATFORM, SELLER_PLAN, SELLER, ORDER, UNCONFIGURED }
    public enum FeeBasis {
        PRODUCT_TAXABLE_VALUE, PRODUCT_GROSS_VALUE, ORDER_PAYABLE,
        FIXED_PER_ORDER, CONTRACT_DEFINED, UNCONFIGURED
    }
    public enum CommissionBasis {
        DISCOUNTED_PRODUCT_TAXABLE_VALUE, PRE_DISCOUNT_PRODUCT_VALUE,
        CONTRACT_DEFINED, UNCONFIGURED
    }
    public enum RuleApprovalStatus { DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, REVOKED, EXPIRED }
    public enum ApprovalDecision { APPROVE, REJECT }
    public enum TaxRegistrationStatus { UNCONFIGURED, PENDING, REGISTERED, NOT_REGISTERED }
    public enum SellerTaxRegime { UNCONFIGURED, GST_REGISTERED, NON_GST }
    public enum InvoiceDocumentType { COMMERCIAL_STATEMENT, TAX_INVOICE, CREDIT_NOTE, DEBIT_NOTE, RECEIPT, UNCLASSIFIED }
    public enum InvoiceIssuer { SELLER, KURALI_UPDATES, DELIVERY_PROVIDER, UNRESOLVED }
    public enum StatutoryAssessment { UNASSESSED, APPLICABLE, NOT_APPLICABLE }
    public enum TaxReversalPolicy { UNCONFIGURED, PROPORTIONAL, FULL_ON_FULL_REFUND, CONTRACT_DEFINED, CASE_BY_CASE }
    public enum ProductPriceModeScope { PRODUCT, SELLER, SELLER_DEFAULT, UNCONFIGURED }
    public enum SourceReferenceType {
        ORDER, ORDER_ITEM, RETURN, REFUND, INVOICE, PAYMENT, PREPAID_ALLOCATION,
        CREDIT_NOTE, DEBIT_NOTE, ADMIN_ADJUSTMENT, DELIVERY, CAMPAIGN,
        SUBSCRIPTION, AI_USAGE, UNRESOLVED
    }
    public enum MoneyRoundingMode { HALF_UP, HALF_EVEN, DOWN, UP }
    public enum PaiseAllocationMethod { LARGEST_REMAINDER, LAST_LINE_REMAINDER }
    public enum AllocationTieBreak { SOURCE_REFERENCE_ASC }
    public enum FeatureFlag {
        BUYER_PRODUCT_GST_DISPLAY, BUYER_PLATFORM_FEE, BUYER_SERVICE_GST,
        COMMISSION_GST, SELLER_PLATFORM_FEE_GST, STATUTORY_TAX_INVOICE,
        INVOICE_EMAIL_DELIVERY, FINANCIAL_RULE_MUTATIONS
    }

    /** Explicit INR policy; ties never depend on database retrieval order. */
    public record RoundingPolicy(int moneyScale, MoneyRoundingMode moneyRoundingMode,
            int rateScale, PaiseAllocationMethod allocationMethod, AllocationTieBreak tieBreak) {
        public static RoundingPolicy inrDefault() {
            return new RoundingPolicy(MONEY_SCALE, MoneyRoundingMode.HALF_UP, RATE_SCALE,
                    PaiseAllocationMethod.LARGEST_REMAINDER, AllocationTieBreak.SOURCE_REFERENCE_ASC);
        }
    }
    /** Null tax split fields mean not configured, not zero-rated. */
    public record TaxComponentSplit(java.math.BigDecimal cgstRate, java.math.BigDecimal sgstRate,
            java.math.BigDecimal igstRate, java.math.BigDecimal cessRate) { }
    /** Actor values are server-derived and never accepted from authoring DTOs. */
    public record ApprovalMetadata(RuleApprovalStatus status, boolean enabled, String createdBy,
            Instant createdAt, String changeReason, String evidenceReference,
            String approvedBy, Instant approvedAt) {
        public static ApprovalMetadata draft(String createdBy, Instant createdAt,
                String changeReason, String evidenceReference) {
            return new ApprovalMetadata(RuleApprovalStatus.DRAFT, false, createdBy, createdAt,
                    changeReason, evidenceReference, null, null);
        }
    }
    /** Admin-visible feature state. All newly introduced financial features default OFF. */
    public record FinancialFeatureFlags(boolean buyerProductGstDisplay, boolean buyerPlatformFee,
            boolean buyerServiceGst, boolean commissionGst, boolean sellerPlatformFeeGst,
            boolean statutoryTaxInvoice, boolean invoiceEmailDelivery, boolean financialRuleMutations) {
        public static FinancialFeatureFlags disabled() {
            return new FinancialFeatureFlags(false, false, false, false, false, false, false, false);
        }
    }
    public record FeeTier(java.math.BigDecimal minimumBasis, java.math.BigDecimal maximumBasis,
            FeeModel feeModel, java.math.BigDecimal feeValue) { }
    /** Normalized read-model shape; G1 does not wire an endpoint. */
    public record FinancialComponent(String componentKey, ComponentType componentType,
            ChargeCode chargeCode, ComponentOwner owner, Payer payer, SupplierModel supplierModel,
            Collector collector, Beneficiary beneficiary, SourceReferenceType sourceType, String sourceId,
            String taxCategoryCode, String classificationCode, TaxApplicability taxApplicability,
            TaxComponent taxComponent, java.math.BigDecimal basisAmount, java.math.BigDecimal rate,
            java.math.BigDecimal taxAmount, java.math.BigDecimal signedAmount, String ruleId,
            RuleApprovalStatus ruleStatus, int displayOrder) { }
}
