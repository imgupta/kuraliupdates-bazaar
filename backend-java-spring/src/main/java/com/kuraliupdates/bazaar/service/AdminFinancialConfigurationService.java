package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.financial.*;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/**
 * Admin authoring and review surface for financial configuration.
 * Draft creation and approval never activate a rule or change checkout behavior.
 */
@Service
@RequiredArgsConstructor
public class AdminFinancialConfigurationService {
    private final JdbcTemplate jdbc;

    @org.springframework.beans.factory.annotation.Value("${ku.buyer-fee.activation-enabled:false}")
    private boolean buyerFeeActivationEnabled;

    public Map<String,Object> list() {
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("taxRules", jdbc.queryForList("""
            SELECT TAX_RULE_ID,TAX_CATEGORY_CODE,CHARGE_CODE,COMPONENT_TYPE,SUPPLY_TYPE,
                   TAX_APPLICABILITY,TAX_RATE,PRICE_MODE,JURISDICTION_MODE,EFFECTIVE_FROM,
                   EFFECTIVE_TO,APPROVED,ACTIVE,REVIEW_STATUS,CHANGE_REASON,EVIDENCE_REFERENCE,
                   APPROVED_BY,APPROVED_AT,CREATED_BY,CREATED_AT
            FROM GST_TAX_RULES ORDER BY CREATED_AT DESC FETCH FIRST 100 ROWS ONLY
            """));
        result.put("buyerPlatformFeeRules", jdbc.queryForList("""
            SELECT RULE_ID,SCOPE,SCOPE_REFERENCE,FEE_MODEL,FEE_VALUE,FEE_BASIS,TAX_CATEGORY_CODE,
                   EFFECTIVE_FROM,EFFECTIVE_TO,APPROVED,ACTIVE,REVIEW_STATUS,CHANGE_REASON,
                   EVIDENCE_REFERENCE,APPROVED_BY,APPROVED_AT,UPDATED_BY,UPDATED_AT
            FROM BUYER_PLATFORM_FEE_RULES ORDER BY UPDATED_AT DESC FETCH FIRST 100 ROWS ONLY
            """));
        result.put("sellerPlatformFeeRules", jdbc.queryForList("""
            SELECT RULE_ID,SELLER_ID,FEE_MODEL,FEE_VALUE,EFFECTIVE_FROM,ACTIVE,APPROVED,
                   REVIEW_STATUS,CHANGE_REASON,EVIDENCE_REFERENCE,APPROVED_BY,APPROVED_AT,
                   UPDATED_BY,UPDATED_AT
            FROM SELLER_PLATFORM_FEE_RULES ORDER BY UPDATED_AT DESC FETCH FIRST 100 ROWS ONLY
            """));
        result.put("sellerTaxProfiles", jdbc.queryForList("""
            SELECT V.PROFILE_VERSION_ID,V.SELLER_ID,S.STORE_NAME,V.TAX_REGIME,V.LEGAL_NAME,
                   V.STATE_CODE,V.PLACE_OF_SUPPLY,V.EFFECTIVE_FROM,V.EFFECTIVE_TO,
                   V.APPROVED,V.ACTIVE,V.REVIEW_STATUS,V.CHANGE_REASON,V.EVIDENCE_REFERENCE,
                   V.CREATED_BY,V.CREATED_AT,V.APPROVED_BY,V.APPROVED_AT
            FROM SELLER_TAX_PROFILE_VERSIONS V
            JOIN SELLERS S ON S.SELLER_ID=V.SELLER_ID
            ORDER BY V.CREATED_AT DESC,V.PROFILE_VERSION_ID DESC
            FETCH FIRST 100 ROWS ONLY
            """));
        result.put("kuTaxProfiles", jdbc.queryForList("""
            SELECT PROFILE_ID,PROFILE_KEY,EFFECTIVE_FROM,EFFECTIVE_TO,LEGAL_ENTITY_NAME,
                   REGISTRATION_STATUS,PLACE_OF_SUPPLY,STATE_CODE,INVOICE_SERIES_PREFIX,
                   EINVOICE_ASSESSMENT,EWAY_BILL_ASSESSMENT,APPROVED,ACTIVE,REVIEW_STATUS,
                   CHANGE_REASON,EVIDENCE_REFERENCE,APPROVED_BY,APPROVED_AT,UPDATED_BY,UPDATED_AT
            FROM KU_FINANCIAL_TAX_PROFILE ORDER BY UPDATED_AT DESC FETCH FIRST 50 ROWS ONLY
            """));
        result.put("deliveryClassifications", jdbc.queryForList("""
            SELECT CLASSIFICATION_ID,CLASSIFICATION_KEY,EFFECTIVE_FROM,EFFECTIVE_TO,
                   SUPPLIER_MODEL,COLLECTOR,BENEFICIARY,REVENUE_RECOGNITION,DELIVERY_PRICE_MODE,
                   SUPPLIER_REFERENCE,SERVICE_TAX_CATEGORY_CODE,SERVICE_CLASSIFICATION_CODE,
                   APPROVED,ACTIVE,REVIEW_STATUS,CHANGE_REASON,EVIDENCE_REFERENCE,
                   APPROVED_BY,APPROVED_AT,UPDATED_BY,UPDATED_AT
            FROM DELIVERY_FINANCIAL_CLASSIFICATION ORDER BY UPDATED_AT DESC FETCH FIRST 50 ROWS ONLY
            """));
        result.put("audit", jdbc.queryForList("""
            SELECT AUDIT_ID,CONFIGURATION_TYPE,CONFIGURATION_ID,ACTION,ACTOR,REASON,
                   EVIDENCE_REFERENCE,DBMS_LOB.SUBSTR(SAFE_STATE_JSON,4000,1) SAFE_STATE_JSON,CREATED_AT
            FROM FINANCIAL_CONFIGURATION_AUDIT ORDER BY CREATED_AT DESC FETCH FIRST 100 ROWS ONLY
            """));
        result.put("deliveryCommissionRate", jdbc.queryForObject(
                "SELECT KU_DELIVERY_COMMISSION_RATE FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", BigDecimal.class));
        result.put("deliveryCommissionStatus", result.get("deliveryCommissionRate") == null ? "UNCONFIGURED" : "CONFIGURED");
        result.put("buyerFixedFeeActivationEnabled", buyerFeeActivationEnabled);
        result.put("notice", "Approval records professional review only. Approved fixed per-order buyer fees require separate activation. No invoice tax behavior is enabled.");
        return result;
    }

    /** Parses the public request contract inside the service boundary before applying financial validation. */
    @Transactional
    public Map<String,Object> configureDeliveryCommission(Map<String, Object> request, Authentication actor) {
        if (request == null) throw bad("A delivery commission request is required");
        BigDecimal rate;
        try {
            rate = new BigDecimal(String.valueOf(request.get("rate")));
        } catch (RuntimeException invalid) {
            throw bad("A numeric delivery commission rate is required");
        }
        String reason = request.get("changeReason") == null ? null : String.valueOf(request.get("changeReason"));
        String evidenceReference = request.get("evidenceReference") == null
                ? null : String.valueOf(request.get("evidenceReference"));
        return configureDeliveryCommission(rate, reason, evidenceReference, actor);
    }

    /** Explicit admin configuration; null is never interpreted as a zero commission. */
    @Transactional
    public Map<String,Object> configureDeliveryCommission(BigDecimal rate, String reason,
            String evidenceReference, Authentication actor) {
        if (rate == null || rate.signum() < 0 || rate.compareTo(new BigDecimal("100")) >= 0
                || rate.stripTrailingZeros().scale() > 4) {
            throw bad("KU delivery commission must be between 0 and below 100 percent, with at most four decimal places");
        }
        if (reason == null || reason.isBlank() || evidenceReference == null || evidenceReference.isBlank()) {
            throw bad("Change reason and evidence reference are required");
        }
        int updated = jdbc.update(
                "UPDATE DELIVERY_CONFIGURATION SET KU_DELIVERY_COMMISSION_RATE=? WHERE CONFIG_ID=1", rate);
        if (updated != 1) throw new ApiException(HttpStatus.CONFLICT, "Delivery configuration row is unavailable");
        audit("DELIVERY_COMMISSION", "DELIVERY_CONFIGURATION", "RATE_CONFIGURED", actor,
                reason, evidenceReference, "{\"rate\":\"" + rate.toPlainString() + "\",\"active\":true}");
        return Map.of("status", "CONFIGURED", "rate", rate, "active", true,
                "notice", "The rate applies to orders placed after this configuration; existing order snapshots remain unchanged.");
    }

    @Transactional
    public Map<String,Object> createSellerPlatformFeeRule(String sellerId, String model, BigDecimal value,
            LocalDate effectiveFrom, String changeReason, String evidenceReference, Authentication actor) {
        String normalizedModel = model == null ? "" : model.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("FIXED","PERCENTAGE").contains(normalizedModel) || value == null
                || value.signum() < 0 || value.compareTo(new BigDecimal("1000000")) > 0
                || ("PERCENTAGE".equals(normalizedModel) && value.compareTo(new BigDecimal("100")) > 0)
                || changeReason == null || changeReason.isBlank()
                || evidenceReference == null || evidenceReference.isBlank()) {
            throw bad("Provide a valid seller fee proposal, change reason and evidence reference");
        }
        BigDecimal normalizedValue;
        try {
            normalizedValue = value.setScale(3, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw bad("Seller platform-fee value supports at most three decimal places");
        }
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM SELLERS WHERE SELLER_ID=?",
                Integer.class, sellerId);
        if (exists == null || exists == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Seller not found");
        LocalDate effective = effectiveFrom == null
                ? LocalDate.now(ZoneId.of("Asia/Kolkata")) : effectiveFrom;
        Integer duplicate = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_PLATFORM_FEE_RULES WHERE SELLER_ID=? AND EFFECTIVE_FROM=?",
                Integer.class, sellerId, java.sql.Date.valueOf(effective));
        if (duplicate != null && duplicate > 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "A seller platform-fee rule already exists for this effective date; create a new effective-dated draft");
        }
        String ruleId = "fee-" + UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("""
            INSERT INTO SELLER_PLATFORM_FEE_RULES
            (RULE_ID,SELLER_ID,FEE_MODEL,FEE_VALUE,EFFECTIVE_FROM,ACTIVE,UPDATED_BY,UPDATED_AT,
             APPROVED,REVIEW_STATUS,CHANGE_REASON,EVIDENCE_REFERENCE)
            VALUES (?,?,?,?,?,0,?,?,0,'DRAFT',?,?)
            """, ruleId, sellerId, normalizedModel, normalizedValue, java.sql.Date.valueOf(effective),
                actorUserId(actor), now, changeReason.trim(), evidenceReference.trim());
        audit("SELLER_PLATFORM_FEE", ruleId, "DRAFT_CREATED", actor, changeReason, evidenceReference,
                "{\"sellerId\":\"" + json(sellerId) + "\",\"feeModel\":\"" + normalizedModel
                    + "\",\"feeValue\":\"" + normalizedValue.toPlainString()
                    + "\",\"effectiveFrom\":\"" + effective + "\",\"active\":false}");
        return Map.of("sellerId", sellerId, "ruleId", ruleId, "model", normalizedModel,
                "value", normalizedValue, "effectiveFrom", effective, "reviewStatus", "DRAFT",
                "approved", false, "active", false,
                "notice", "Seller platform-fee draft saved. It remains inactive until separately reviewed.");
    }

    @Transactional
    public Map<String,Object> createSellerTaxProfileDraft(AdminSellerTaxProfileDraftRequest request,
            Authentication actor) {
        validateDates(request.effectiveFrom(), request.effectiveTo());
        if (request.taxRegime() == FinancialContract.SellerTaxRegime.UNCONFIGURED) {
            throw bad("Choose GST_REGISTERED or NON_GST for the seller profile draft");
        }
        String gstin = blankToNull(request.gstin());
        if (gstin != null) gstin = gstin.trim().toUpperCase(Locale.ROOT);
        if (request.taxRegime() == FinancialContract.SellerTaxRegime.GST_REGISTERED
                && (gstin == null || !gstin.matches("[0-9A-Z]{15}"))) {
            throw bad("GST-registered seller profiles require a 15-character GSTIN value");
        }
        if (request.taxRegime() == FinancialContract.SellerTaxRegime.NON_GST && gstin != null) {
            throw bad("A non-GST seller profile must not include a GSTIN");
        }
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM SELLERS WHERE SELLER_ID=?",
                Integer.class, request.sellerId());
        if (exists == null || exists == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Seller not found");
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE",
                String.class, request.sellerId());
        String overlapSql = request.effectiveTo() == null
                ? "SELECT COUNT(*) FROM SELLER_TAX_PROFILE_VERSIONS WHERE SELLER_ID=? AND ((EFFECTIVE_TO IS NULL OR EFFECTIVE_TO>=?) OR EFFECTIVE_FROM>=?)"
                : "SELECT COUNT(*) FROM SELLER_TAX_PROFILE_VERSIONS WHERE SELLER_ID=? AND (EFFECTIVE_TO IS NULL OR EFFECTIVE_TO>=?) AND EFFECTIVE_FROM<=?";
        Integer overlap = request.effectiveTo() == null
                ? jdbc.queryForObject(overlapSql, Integer.class, request.sellerId(), java.sql.Date.valueOf(request.effectiveFrom()), java.sql.Date.valueOf(request.effectiveFrom()))
                : jdbc.queryForObject(overlapSql, Integer.class, request.sellerId(), java.sql.Date.valueOf(request.effectiveFrom()),
                    java.sql.Date.valueOf(request.effectiveTo()));
        if (overlap != null && overlap > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Seller tax-profile effective dates overlap an existing version");
        }
        String id = "stpv-" + UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("""
            INSERT INTO SELLER_TAX_PROFILE_VERSIONS
            (PROFILE_VERSION_ID,SELLER_ID,TAX_REGIME,GSTIN,LEGAL_NAME,REGISTERED_ADDRESS,
             STATE_CODE,PLACE_OF_SUPPLY,EFFECTIVE_FROM,EFFECTIVE_TO,APPROVED,APPROVED_BY,
             APPROVED_AT,ACTIVE,REVIEW_STATUS,CHANGE_REASON,EVIDENCE_REFERENCE,CREATED_BY,CREATED_AT)
            VALUES (?,?,?,?,?,?,?,?,?,?,0,NULL,NULL,0,'DRAFT',?,?,?,?)
            """, id, request.sellerId(), request.taxRegime().name(), gstin,
                blankToNull(request.legalName()), blankToNull(request.registeredAddress()),
                blankToNull(request.stateCode()), blankToNull(request.placeOfSupply()),
                java.sql.Date.valueOf(request.effectiveFrom()), sqlDate(request.effectiveTo()),
                request.changeReason().trim(), request.evidenceReference().trim(), actorUserId(actor), now);
        audit("SELLER_TAX_PROFILE", id, "DRAFT_CREATED", actor, request.changeReason(),
                request.evidenceReference(),
                "{\"sellerId\":\"" + json(request.sellerId()) + "\",\"taxRegime\":\"" + request.taxRegime().name()
                    + "\",\"legalName\":\"" + json(request.legalName()) + "\",\"stateCode\":\"" + json(request.stateCode())
                    + "\",\"placeOfSupply\":\"" + json(request.placeOfSupply()) + "\",\"effectiveFrom\":\"" + request.effectiveFrom()
                    + "\",\"active\":false}");
        return Map.of("profileVersionId", id, "sellerId", request.sellerId(),
                "taxRegime", request.taxRegime().name(), "reviewStatus", "DRAFT",
                "approved", false, "active", false,
                "notice", "Seller tax-profile version saved as an inactive draft; no tax treatment is activated.");
    }

    @Transactional
    public Map<String,Object> createTaxRule(TaxRuleDraftRequest request, Authentication actor) {
        validateDates(request.effectiveFrom(), request.effectiveTo());
        if (request.taxRate() == null) throw bad("A proposed tax rate must be supplied for review; this does not approve its legal treatment");
        validateSplit(request.taxComponentSplit());
        String id = "tax-" + UUID.randomUUID();
        String componentType = taxComponentType(request.chargeCode());
        var split = request.taxComponentSplit();
        jdbc.update("""
            INSERT INTO GST_TAX_RULES
            (TAX_RULE_ID,TAX_CATEGORY_CODE,COMPONENT_TYPE,SUPPLY_TYPE,TAX_RATE,PRICE_MODE,
             JURISDICTION_MODE,EFFECTIVE_FROM,EFFECTIVE_TO,APPROVED,ACTIVE,CREATED_BY,
             CHARGE_CODE,TAX_APPLICABILITY,CGST_RATE,SGST_RATE,IGST_RATE,CESS_RATE,
             CLASSIFICATION_CODE,REVIEW_STATUS,CHANGE_REASON,EVIDENCE_REFERENCE)
            VALUES (?,?,?,?,?,?,?,?,?,0,0,?,?,?,?,?,?,?,?,'DRAFT',?,?)
            """, id, request.taxCategoryCode().trim().toUpperCase(Locale.ROOT), componentType,
                request.supplyType().name(), request.taxRate(), request.priceMode().name(),
                request.jurisdictionMode().name(), java.sql.Date.valueOf(request.effectiveFrom()),
                sqlDate(request.effectiveTo()), actorUserId(actor), request.chargeCode().name(),
                request.taxApplicability().name(), split == null ? null : split.cgstRate(),
                split == null ? null : split.sgstRate(), split == null ? null : split.igstRate(),
                split == null ? null : split.cessRate(), blankToNull(request.classificationCode()),
                request.changeReason().trim(), request.evidenceReference().trim());
        audit("TAX_RULE", id, "DRAFT_CREATED", actor, request.changeReason(), request.evidenceReference(),
                "{\"taxCategoryCode\":\"" + json(request.taxCategoryCode()) + "\",\"chargeCode\":\"" + request.chargeCode().name()
                    + "\",\"supplyType\":\"" + request.supplyType().name() + "\",\"taxApplicability\":\"" + request.taxApplicability().name()
                    + "\",\"taxRate\":\"" + request.taxRate().toPlainString() + "\",\"priceMode\":\"" + request.priceMode().name()
                    + "\",\"jurisdictionMode\":\"" + request.jurisdictionMode().name() + "\",\"effectiveFrom\":\"" + request.effectiveFrom()
                    + "\",\"active\":false}");
        return Map.of("configurationId", id, "configurationType", "TAX_RULE", "reviewStatus", "DRAFT", "approved", false, "active", false);
    }

    @Transactional
    public Map<String,Object> createBuyerFeeRule(BuyerPlatformFeeRuleDraftRequest request, Authentication actor) {
        validateDates(request.effectiveFrom(), request.effectiveTo());
        if (request.feeModel() == FinancialContract.FeeModel.TIERED
                || request.feeModel() == FinancialContract.FeeModel.UNCONFIGURED) {
            throw bad("Only fixed or percentage fee drafts are supported by the current persisted rule contract");
        }
        if (request.feeValue() == null || request.feeValue().signum() < 0
                || request.feeValue().scale() > 3 || request.feeValue().compareTo(new java.math.BigDecimal("999999999.999")) > 0)
            throw bad("Fee value must be non-negative and fit the configured precision");
        if (request.feeModel() == FinancialContract.FeeModel.PERCENTAGE
                && request.feeValue().compareTo(new java.math.BigDecimal("100")) > 0)
            throw bad("Percentage fee cannot exceed 100");
        if (request.feeModel() == FinancialContract.FeeModel.PERCENTAGE
                && request.basis() == FinancialContract.FeeBasis.FIXED_PER_ORDER)
            throw bad("Percentage fees require a monetary basis");
        if (request.scope() == FinancialContract.FeeScope.UNCONFIGURED
                || request.basis() == FinancialContract.FeeBasis.UNCONFIGURED) {
            throw bad("Choose an explicit scope and fee basis; this draft will still remain inactive");
        }
        if ((request.scope() == FinancialContract.FeeScope.SELLER
                || request.scope() == FinancialContract.FeeScope.SELLER_PLAN)
                && (request.scopeReference() == null || request.scopeReference().isBlank())) {
            throw bad("Seller-specific fee scope requires a seller or plan reference");
        }
        String id = "bpf-" + UUID.randomUUID();
        jdbc.update("""
            INSERT INTO BUYER_PLATFORM_FEE_RULES
            (RULE_ID,FEE_MODEL,FEE_VALUE,EFFECTIVE_FROM,EFFECTIVE_TO,ACTIVE,APPROVED,
             UPDATED_BY,SCOPE,SCOPE_REFERENCE,FEE_BASIS,TAX_CATEGORY_CODE,
             CHANGE_REASON,EVIDENCE_REFERENCE,REVIEW_STATUS)
            VALUES (?,?,?,?,?,0,0,?,?,?,?,?,?,?,'DRAFT')
            """, id, request.feeModel().name(), request.feeValue(),
                java.sql.Date.valueOf(request.effectiveFrom()), sqlDate(request.effectiveTo()),
                actorUserId(actor), request.scope().name(), blankToNull(request.scopeReference()),
                request.basis().name(), blankToNull(request.taxCategoryCode()),
                request.changeReason().trim(), request.evidenceReference().trim());
        audit("BUYER_PLATFORM_FEE", id, "DRAFT_CREATED", actor, request.changeReason(), request.evidenceReference(),
                "{\"scope\":\"" + request.scope().name() + "\",\"scopeReference\":\"" + json(request.scopeReference())
                    + "\",\"feeModel\":\"" + request.feeModel().name() + "\",\"feeValue\":\"" + request.feeValue().toPlainString()
                    + "\",\"feeBasis\":\"" + request.basis().name() + "\",\"taxCategoryCode\":\"" + json(request.taxCategoryCode())
                    + "\",\"effectiveFrom\":\"" + request.effectiveFrom() + "\",\"active\":false}");
        return Map.of("configurationId", id, "configurationType", "BUYER_PLATFORM_FEE", "reviewStatus", "DRAFT", "approved", false, "active", false);
    }

    @Transactional
    public Map<String,Object> createKuTaxProfile(KuLegalTaxProfileDraftRequest request, Authentication actor) {
        validateDates(request.effectiveFrom(), request.effectiveTo());
        if (request.registrationStatus() == FinancialContract.TaxRegistrationStatus.UNCONFIGURED) {
            throw bad("Choose a registration status for the draft; use PENDING when verification is outstanding");
        }
        if (request.registrationStatus() == FinancialContract.TaxRegistrationStatus.REGISTERED
                && (request.gstin() == null || request.gstin().isBlank())) {
            throw bad("A registered profile requires a GSTIN value for professional verification");
        }
        String id = "ku-tax-" + UUID.randomUUID();
        jdbc.update("""
            INSERT INTO KU_FINANCIAL_TAX_PROFILE
            (PROFILE_ID,PROFILE_KEY,EFFECTIVE_FROM,EFFECTIVE_TO,LEGAL_ENTITY_NAME,
             REGISTRATION_STATUS,GSTIN,PLACE_OF_SUPPLY,APPROVED,UPDATED_BY,
             REGISTERED_ADDRESS,STATE_CODE,INVOICE_SERIES_PREFIX,COMMISSION_SAC_CODE,
             BUYER_PLATFORM_FEE_SAC_CODE,SELLER_PLATFORM_FEE_SAC_CODE,DELIVERY_SAC_CODE,
             EINVOICE_ASSESSMENT,EWAY_BILL_ASSESSMENT,ACTIVE,REVIEW_STATUS,CHANGE_REASON,EVIDENCE_REFERENCE)
            VALUES (?,'KU',?,?,?,?,?,?,0,?,?,?,?,?,?,?,?,?,?,0,'DRAFT',?,?)
            """, id, java.sql.Date.valueOf(request.effectiveFrom()), sqlDate(request.effectiveTo()),
                request.legalEntityName().trim(), request.registrationStatus().name(), blankToNull(request.gstin()),
                blankToNull(request.placeOfSupply()), actorUserId(actor), blankToNull(request.registeredAddress()), blankToNull(request.stateCode()),
                blankToNull(request.invoiceSeriesPrefix()), blankToNull(request.commissionSacCode()),
                blankToNull(request.buyerPlatformFeeSacCode()), blankToNull(request.sellerPlatformFeeSacCode()),
                blankToNull(request.deliverySacCode()), request.eInvoiceAssessment().name(),
                request.eWayBillAssessment().name(), request.changeReason().trim(), request.evidenceReference().trim());
        audit("KU_TAX_PROFILE", id, "DRAFT_CREATED", actor, request.changeReason(), request.evidenceReference(),
                "{\"legalEntityName\":\"" + json(request.legalEntityName()) + "\",\"registrationStatus\":\"" + request.registrationStatus().name()
                    + "\",\"stateCode\":\"" + json(request.stateCode())
                    + "\",\"invoiceSeriesPrefix\":\"" + json(request.invoiceSeriesPrefix()) + "\",\"commissionSacCode\":\"" + json(request.commissionSacCode())
                    + "\",\"buyerPlatformFeeSacCode\":\"" + json(request.buyerPlatformFeeSacCode()) + "\",\"sellerPlatformFeeSacCode\":\"" + json(request.sellerPlatformFeeSacCode())
                    + "\",\"deliverySacCode\":\"" + json(request.deliverySacCode()) + "\",\"eInvoiceAssessment\":\"" + request.eInvoiceAssessment().name()
                    + "\",\"eWayBillAssessment\":\"" + request.eWayBillAssessment().name() + "\",\"active\":false}");
        return Map.of("configurationId", id, "configurationType", "KU_TAX_PROFILE", "reviewStatus", "DRAFT", "approved", false, "active", false);
    }

    @Transactional
    public Map<String,Object> createDeliveryClassification(DeliveryFinancialClassificationDraftRequest request, Authentication actor) {
        validateDates(request.effectiveFrom(), request.effectiveTo());
        if (request.changeReason().isBlank() || request.evidenceReference().isBlank()) {
            throw bad("Change reason and evidence reference are required");
        }
        if (request.supplierModel() == FinancialContract.SupplierModel.SELLER_SUPPLIED) {
            throw bad("SELLER_SUPPLIED is not supported by the current V67 supplier-model constraint; no classification was saved");
        }
        String id = "delivery-" + UUID.randomUUID();
        jdbc.update("""
            INSERT INTO DELIVERY_FINANCIAL_CLASSIFICATION
            (CLASSIFICATION_ID,CLASSIFICATION_KEY,EFFECTIVE_FROM,EFFECTIVE_TO,SUPPLIER_MODEL,
             APPROVED,UPDATED_BY,COLLECTOR,BENEFICIARY,REVENUE_RECOGNITION,DELIVERY_PRICE_MODE,
             SUPPLIER_REFERENCE,SERVICE_TAX_CATEGORY_CODE,SERVICE_CLASSIFICATION_CODE,
             ACTIVE,REVIEW_STATUS,CHANGE_REASON,EVIDENCE_REFERENCE)
            VALUES (?,'KU_DELIVERY',?,?,?,?,?,?,?,?,?,?,?,?,0,'DRAFT',?,?)
            """, id, java.sql.Date.valueOf(request.effectiveFrom()), sqlDate(request.effectiveTo()),
                request.supplierModel().name(), 0, actorUserId(actor), request.collector().name(),
                request.beneficiary().name(), request.revenueRecognition().name(),
                request.deliveryPriceMode().name(), blankToNull(request.supplierReference()),
                blankToNull(request.serviceTaxCategoryCode()), blankToNull(request.serviceClassificationCode()),
                request.changeReason().trim(), request.evidenceReference().trim());
        audit("DELIVERY_CLASSIFICATION", id, "DRAFT_CREATED", actor, request.changeReason(), request.evidenceReference(),
                "{\"supplierModel\":\"" + request.supplierModel().name() + "\",\"collector\":\"" + request.collector().name()
                    + "\",\"beneficiary\":\"" + request.beneficiary().name() + "\",\"revenueRecognition\":\"" + request.revenueRecognition().name()
                    + "\",\"deliveryPriceMode\":\"" + request.deliveryPriceMode().name() + "\",\"supplierReference\":\"" + json(request.supplierReference())
                    + "\",\"serviceTaxCategoryCode\":\"" + json(request.serviceTaxCategoryCode()) + "\",\"serviceClassificationCode\":\"" + json(request.serviceClassificationCode())
                    + "\",\"effectiveFrom\":\"" + request.effectiveFrom() + "\",\"active\":false}");
        return Map.of("configurationId", id, "configurationType", "DELIVERY_CLASSIFICATION", "reviewStatus", "DRAFT", "approved", false, "active", false);
    }

    @Transactional
    public Map<String,Object> decide(String configurationType, String configurationId,
            FinancialRuleApprovalRequest request, Authentication actor) {
        ConfigTable table = ConfigTable.from(configurationType);
        List<Map<String,Object>> existing = jdbc.queryForList(
                "SELECT " + table.idColumn + ",REVIEW_STATUS FROM " + table.table
                        + " WHERE " + table.idColumn + "=? FOR UPDATE", configurationId);
        if (existing.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Financial configuration draft not found");
        String action = request.decision() == FinancialContract.ApprovalDecision.APPROVE ? "APPROVED" : "REJECTED";
        String currentStatus = String.valueOf(existing.get(0).get("REVIEW_STATUS"));
        if (action.equals(currentStatus)) {
            return Map.of("configurationId", configurationId, "configurationType", table.auditType,
                    "reviewStatus", action, "approved", "APPROVED".equals(action), "active", false,
                    "idempotentReplay", true);
        }
        if (!"DRAFT".equals(currentStatus) && !"PENDING_APPROVAL".equals(currentStatus)) {
            throw new ApiException(HttpStatus.CONFLICT, "A reviewed configuration cannot be changed; create a new effective-dated draft");
        }
        if ("APPROVED".equals(action)) {
            jdbc.update("UPDATE " + table.table + " SET APPROVED=1,ACTIVE=0,APPROVED_BY=?,APPROVED_AT=?,REVIEW_STATUS='APPROVED' WHERE " + table.idColumn + "=?",
                    actorUserId(actor), LocalDateTime.now(), configurationId);
        } else {
            jdbc.update("UPDATE " + table.table + " SET APPROVED=0,ACTIVE=0,APPROVED_BY=NULL,APPROVED_AT=NULL,REVIEW_STATUS='REJECTED' WHERE " + table.idColumn + "=?",
                    configurationId);
        }
        audit(table.auditType, configurationId, action, actor, request.reason(), request.evidenceReference(),
                "{\"reviewStatus\":\"" + action + "\",\"approved\":" + "APPROVED".equals(action) + ",\"active\":false}");
        return Map.of("configurationId", configurationId, "configurationType", table.auditType,
                "reviewStatus", action, "approved", "APPROVED".equals(action), "active", false,
                "notice", "Approval does not activate the rule or change checkout/invoice behavior.");
    }

    @Transactional
    public Map<String,Object> setBuyerFeeActive(String id, boolean active, String reason, String evidence, Authentication actor) {
        if (reason == null || reason.isBlank() || evidence == null || evidence.isBlank())
            throw bad("Change reason and evidence reference are required");
        // Lock the complete rule set in deterministic order to serialize activation.
        var rows = jdbc.queryForList("SELECT RULE_ID,APPROVED,ACTIVE,SCOPE,FEE_MODEL,FEE_BASIS FROM BUYER_PLATFORM_FEE_RULES ORDER BY RULE_ID FOR UPDATE");
        var rule = rows.stream().filter(row -> id.equals(String.valueOf(row.get("RULE_ID")))).findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Buyer fee rule not found"));
        if (new java.math.BigDecimal(rule.get("APPROVED").toString()).intValue() != 1)
            throw new ApiException(HttpStatus.CONFLICT, "Approve the fee rule before activation");
        if (!"PLATFORM".equals(String.valueOf(rule.get("SCOPE"))))
            throw bad("Only platform-wide rules can be activated by this workflow");
        if (reason.trim().length() > 500 || evidence.trim().length() > 500)
            throw bad("Reason and evidence reference must each fit 500 characters");
        if (active && !buyerFeeActivationEnabled)
            throw new ApiException(HttpStatus.CONFLICT, "Buyer fee activation is disabled pending reconciliation approval");
        if (active && (!"FIXED".equals(rule.get("FEE_MODEL")) || !"FIXED_PER_ORDER".equals(rule.get("FEE_BASIS"))))
            throw bad("Activation requires a fixed fee with FIXED_PER_ORDER basis");
        int current = new java.math.BigDecimal(rule.get("ACTIVE").toString()).intValue();
        if (current == (active ? 1 : 0)) return Map.of("configurationId",id,"active",active,"idempotentReplay",true);
        if (active && rows.stream().anyMatch(row -> !id.equals(String.valueOf(row.get("RULE_ID")))
                && new java.math.BigDecimal(row.get("ACTIVE").toString()).intValue() == 1))
            throw new ApiException(HttpStatus.CONFLICT, "Deactivate the existing platform fee rule first");
        jdbc.update("UPDATE BUYER_PLATFORM_FEE_RULES SET ACTIVE=?,UPDATED_AT=CURRENT_TIMESTAMP,UPDATED_BY=? WHERE RULE_ID=?", active ? 1 : 0, actorUserId(actor), id);
        audit("BUYER_PLATFORM_FEE",id,active ? "ACTIVATED" : "DEACTIVATED",actor,reason,evidence,"{\"active\":"+active+"}");
        return Map.of("configurationId",id,"active",active);
    }

    private String actorUserId(Authentication actor) {
        if (actor == null || !(actor.getPrincipal() instanceof UserEntity user)
                || user.getUserId() == null || user.getUserId().isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated administrator session is required");
        }
        return user.getUserId();
    }

    private void audit(String type, String id, String action, Authentication actor, String reason,
                       String evidence, String safeState) {
        jdbc.update("""
            INSERT INTO FINANCIAL_CONFIGURATION_AUDIT
            (AUDIT_ID,CONFIGURATION_TYPE,CONFIGURATION_ID,ACTION,ACTOR,REASON,EVIDENCE_REFERENCE,SAFE_STATE_JSON,CREATED_AT)
            VALUES (?,?,?,?,?,?,?,?,?)
            """, "fca-" + UUID.randomUUID(), type, id, action, actorUserId(actor),
                reason.trim(), blankToNull(evidence), safeState, LocalDateTime.now());
    }

    private String taxComponentType(FinancialContract.ChargeCode code) {
        return switch (code) {
            case PRODUCT_GST -> "PRODUCT";
            case COMMISSION_GST -> "COMMISSION";
            case BUYER_SERVICE_GST, BUYER_PLATFORM_FEE -> "BUYER_PLATFORM_FEE";
            case SELLER_PLATFORM_FEE_GST, SELLER_PLATFORM_FEE -> "SELLER_PLATFORM_FEE";
            case BUYER_DELIVERY_FEE, DELIVERY_PROVIDER_PAYABLE -> "DELIVERY";
            default -> throw bad("Charge code is not a supported tax-rule component");
        };
    }

    private void validateSplit(FinancialContract.TaxComponentSplit split) {
        if (split == null) return;
        if (split.cgstRate() == null || split.sgstRate() == null
                || split.igstRate() == null || split.cessRate() == null) {
            throw bad("Provide all four tax split rates or leave the split unconfigured");
        }
        for (java.math.BigDecimal rate : List.of(split.cgstRate(), split.sgstRate(), split.igstRate(), split.cessRate())) {
            if (rate.signum() < 0 || rate.compareTo(new java.math.BigDecimal("100")) > 0
                    || rate.stripTrailingZeros().scale() > 4) {
                throw bad("Tax component split rates must be between 0 and 100 with at most four decimal places");
            }
        }
    }
    private void validateDates(LocalDate from, LocalDate to) {
        if (from == null || (to != null && !to.isAfter(from))) throw bad("Effective-to must be after effective-from");
    }
    private java.sql.Date sqlDate(LocalDate value) { return value == null ? null : java.sql.Date.valueOf(value); }
    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private String json(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
    }
    private ApiException bad(String message) { return new ApiException(HttpStatus.BAD_REQUEST, message); }

    private record ConfigTable(String table, String idColumn, String auditType) {
        static ConfigTable from(String type) {
            return switch (type.trim().toUpperCase(Locale.ROOT)) {
                case "TAX_RULE" -> new ConfigTable("GST_TAX_RULES", "TAX_RULE_ID", "TAX_RULE");
                case "BUYER_PLATFORM_FEE" -> new ConfigTable("BUYER_PLATFORM_FEE_RULES", "RULE_ID", "BUYER_PLATFORM_FEE");
                case "SELLER_PLATFORM_FEE" -> new ConfigTable("SELLER_PLATFORM_FEE_RULES", "RULE_ID", "SELLER_PLATFORM_FEE");
                case "SELLER_TAX_PROFILE" -> new ConfigTable("SELLER_TAX_PROFILE_VERSIONS", "PROFILE_VERSION_ID", "SELLER_TAX_PROFILE");
                case "KU_TAX_PROFILE" -> new ConfigTable("KU_FINANCIAL_TAX_PROFILE", "PROFILE_ID", "KU_TAX_PROFILE");
                case "DELIVERY_CLASSIFICATION" -> new ConfigTable("DELIVERY_FINANCIAL_CLASSIFICATION", "CLASSIFICATION_ID", "DELIVERY_CLASSIFICATION");
                default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported financial configuration type");
            };
        }
    }
}
