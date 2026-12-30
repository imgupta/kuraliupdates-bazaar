package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.financial.BuyerPlatformFeeRuleDraftRequest;
import com.kuraliupdates.bazaar.dto.financial.AdminSellerTaxProfileDraftRequest;
import com.kuraliupdates.bazaar.dto.financial.FinancialRuleApprovalRequest;
import com.kuraliupdates.bazaar.dto.financial.KuLegalTaxProfileDraftRequest;
import com.kuraliupdates.bazaar.dto.financial.TaxRuleDraftRequest;
import com.kuraliupdates.bazaar.dto.financial.DeliveryFinancialClassificationDraftRequest;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminFinancialConfigurationServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private Authentication actor;
    @InjectMocks private AdminFinancialConfigurationService service;

    @Test
    void activationRequiresApprovedExplicitBasisAndWritesEvidenceOnce() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").role("ADMIN").build());
        Map<String,Object> rule = new java.util.HashMap<>(Map.of("RULE_ID","r","SCOPE","PLATFORM",
                "APPROVED",0,"ACTIVE",0,"FEE_MODEL","FIXED","FEE_BASIS","CONTRACT_DEFINED"));
        when(jdbc.queryForList(contains("FOR UPDATE"))).thenReturn(List.of(rule));
        assertThrows(ApiException.class, () -> service.setBuyerFeeActive("r",true,"review","ref",actor));
        rule.put("APPROVED",1);
        assertThrows(ApiException.class, () -> service.setBuyerFeeActive("r",true,"review","ref",actor));
        org.springframework.test.util.ReflectionTestUtils.setField(service, "buyerFeeActivationEnabled", true);
        assertThrows(ApiException.class, () -> service.setBuyerFeeActive("r",true,"review","ref",actor));
        rule.put("FEE_BASIS","FIXED_PER_ORDER");
        assertEquals(true, service.setBuyerFeeActive("r",true,"review","ref",actor).get("active"));
        rule.put("ACTIVE",1);
        assertEquals(true, service.setBuyerFeeActive("r",true,"review","ref",actor).get("idempotentReplay"));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), anyString(),
                eq("BUYER_PLATFORM_FEE"),eq("r"),eq("ACTIVATED"),eq("admin-test"),eq("review"),eq("ref"),
                anyString(),any(java.time.LocalDateTime.class));
    }

    @Test
    void deliveryCommissionRequestParsingAndAuditAreOwnedByTheService() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        when(jdbc.update(contains("UPDATE DELIVERY_CONFIGURATION"), any(Object[].class))).thenReturn(1);

        Map<String,Object> result = service.configureDeliveryCommission(Map.of(
                "rate", "2.5000", "changeReason", "Approved commercial terms",
                "evidenceReference", "FIN-REVIEW-001"), actor);

        assertEquals("CONFIGURED", result.get("status"));
        assertEquals(new BigDecimal("2.5000"), result.get("rate"));
        verify(jdbc).update(contains("UPDATE DELIVERY_CONFIGURATION"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void deliveryCommissionRequestRejectsMissingAndNonNumericRatesBeforePersistence() {
        assertThrows(ApiException.class, () -> service.configureDeliveryCommission(null, actor));
        assertThrows(ApiException.class, () -> service.configureDeliveryCommission(
                Map.of("rate", "not-a-number", "changeReason", "Reason",
                        "evidenceReference", "Evidence"), actor));
        verifyNoInteractions(jdbc);
    }

    @Test
    void taxRuleDraftIsAuditedAndRemainsInactive() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        TaxRuleDraftRequest request = new TaxRuleDraftRequest(
                "PRODUCT_GST", FinancialContract.ChargeCode.PRODUCT_GST,
                FinancialContract.TaxSupplyType.GOODS, FinancialContract.TaxApplicability.UNRESOLVED,
                new BigDecimal("18.0000"), FinancialContract.PriceMode.UNCONFIGURED,
                FinancialContract.JurisdictionMode.UNRESOLVED, null, null,
                LocalDate.of(2026, 12, 1), null, "Tax classification review", "TAX-REF-001");

        Map<String,Object> result = service.createTaxRule(request, actor);

        assertEquals("DRAFT", result.get("reviewStatus"));
        assertEquals(false, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("INSERT INTO GST_TAX_RULES"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void deliveryClassificationDraftRejectsUnsupportedSellerSuppliedModelBeforePersistence() {
        DeliveryFinancialClassificationDraftRequest request = new DeliveryFinancialClassificationDraftRequest(
                FinancialContract.SupplierModel.SELLER_SUPPLIED,
                FinancialContract.Collector.SELLER,
                FinancialContract.Beneficiary.SELLER,
                FinancialContract.RevenueRecognition.NOT_KU_REVENUE,
                FinancialContract.PriceMode.UNCONFIGURED,
                null, null, null, LocalDate.of(2026, 12, 1), null,
                "Classification review", "DELIVERY-REF-001");

        assertThrows(ApiException.class, () -> service.createDeliveryClassification(request, actor));
        verifyNoInteractions(jdbc);
    }

    @Test
    void deliveryClassificationDraftIsAuditedAndRemainsInactive() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        DeliveryFinancialClassificationDraftRequest request = new DeliveryFinancialClassificationDraftRequest(
                FinancialContract.SupplierModel.INDEPENDENT_PROVIDER,
                FinancialContract.Collector.DELIVERY_PROVIDER,
                FinancialContract.Beneficiary.DELIVERY_PROVIDER,
                FinancialContract.RevenueRecognition.PROVIDER_PAYABLE,
                FinancialContract.PriceMode.UNCONFIGURED,
                "provider-contract", null, null, LocalDate.of(2026, 12, 1), null,
                "Classification review", "DELIVERY-REF-002");

        Map<String,Object> result = service.createDeliveryClassification(request, actor);

        assertEquals("DRAFT", result.get("reviewStatus"));
        assertEquals(false, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("INSERT INTO DELIVERY_FINANCIAL_CLASSIFICATION"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void sellerTaxProfileVersionIsSavedAsAnInactiveDraftWithoutChangingLegacyProjection() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq("seller-1"))).thenReturn(1);
        AdminSellerTaxProfileDraftRequest request = new AdminSellerTaxProfileDraftRequest(
            "seller-1", FinancialContract.SellerTaxRegime.GST_REGISTERED, "03ABCDE1234F1Z5",
            "Seller Legal Name", "Registered office", "03", "Kurali, Punjab",
            LocalDate.of(2026, 12, 1), null, "Seller profile review", "SELLER-GST-REF-001");

        Map<String,Object> result = service.createSellerTaxProfileDraft(request, actor);

        assertEquals("DRAFT", result.get("reviewStatus"));
        assertEquals(false, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("INSERT INTO SELLER_TAX_PROFILE_VERSIONS"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void sellerTaxProfileRequiresGstinForRegisteredRegime() {
        AdminSellerTaxProfileDraftRequest request = new AdminSellerTaxProfileDraftRequest(
            "seller-1", FinancialContract.SellerTaxRegime.GST_REGISTERED, null,
            "Seller Legal Name", null, "03", "Kurali, Punjab",
            LocalDate.of(2026, 12, 1), null, "Seller profile review", "SELLER-GST-REF-001");

        assertThrows(ApiException.class, () -> service.createSellerTaxProfileDraft(request, actor));
        verifyNoInteractions(jdbc);
    }

    @Test
    void sellerPlatformFeeProposalCreatesAnInactiveAuditedDraft() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
            .thenReturn(1, 0);

        Map<String,Object> result = service.createSellerPlatformFeeRule(
            "seller-1", "PERCENTAGE", new BigDecimal("1.250"),
            LocalDate.of(2026, 12, 1), "Approved commercial proposal pending review",
            "COMMERCIAL-REF-001", actor);

        assertEquals("DRAFT", result.get("reviewStatus"));
        assertEquals(false, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("INSERT INTO SELLER_PLATFORM_FEE_RULES"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void sellerPlatformFeeProposalRejectsMissingUserEntityActorBeforeAnyWrite() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1, 0);
        when(actor.getPrincipal()).thenReturn("admin-test");

        ApiException error = assertThrows(ApiException.class, () -> service.createSellerPlatformFeeRule(
            "seller-1", "FIXED", new BigDecimal("25.000"), LocalDate.of(2027, 1, 1),
            "Commercial review", "EVIDENCE-1", actor));

        assertEquals(org.springframework.http.HttpStatus.UNAUTHORIZED, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void sellerPlatformFeeProposalRejectsUnsupportedPrecisionBeforePersistence() {
        assertThrows(ApiException.class, () -> service.createSellerPlatformFeeRule(
            "seller-1", "FIXED", new BigDecimal("1.2345"),
            LocalDate.of(2026, 12, 1), "Reason", "Evidence", actor));
        verifyNoInteractions(jdbc);
    }

    @Test
    void sellerPlatformFeeDraftIsInactiveImmutableAndAudited() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
            .thenReturn(1, 0);

        Map<String,Object> result = service.createSellerPlatformFeeRule(
            "seller-1", "PERCENTAGE", new BigDecimal("1.250"),
            LocalDate.of(2027, 1, 1), "Commercial review pending", "CASE-SELLER-FEE-001", actor);

        assertEquals("DRAFT", result.get("reviewStatus"));
        assertEquals(false, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("INSERT INTO SELLER_PLATFORM_FEE_RULES"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void buyerFeeDraftIsAlwaysUnapprovedAndInactiveAndCreatesAuditRecord() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        BuyerPlatformFeeRuleDraftRequest request = new BuyerPlatformFeeRuleDraftRequest(
            FinancialContract.FeeScope.PLATFORM, null, FinancialContract.FeeModel.PERCENTAGE,
            new BigDecimal("1.000"), null, FinancialContract.FeeBasis.ORDER_PAYABLE, null,
            LocalDate.of(2026, 10, 1), null, "CA review pending", "CASE-PR3-001");

        Map<String,Object> result = service.createBuyerFeeRule(request, actor);

        assertEquals("DRAFT", result.get("reviewStatus"));
        assertEquals(false, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("INSERT INTO BUYER_PLATFORM_FEE_RULES"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void approvalNeverActivatesFinancialRule() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        when(jdbc.queryForList(anyString(), any(Object[].class)))
            .thenReturn(List.of(Map.of("RULE_ID", "bpf-1", "REVIEW_STATUS", "DRAFT")));
        FinancialRuleApprovalRequest request = new FinancialRuleApprovalRequest(
            FinancialContract.ApprovalDecision.APPROVE, "Reviewed by CA", "CA-REF-2026-01");

        Map<String,Object> result = service.decide("BUYER_PLATFORM_FEE", "bpf-1", request, actor);

        assertEquals("APPROVED", result.get("reviewStatus"));
        assertEquals(true, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("SET APPROVED=1,ACTIVE=0"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void rejectedDraftRemainsInactiveAndRecordsRejection() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        when(jdbc.queryForList(anyString(), any(Object[].class)))
            .thenReturn(List.of(Map.of("TAX_RULE_ID", "tax-1", "REVIEW_STATUS", "DRAFT")));
        FinancialRuleApprovalRequest request = new FinancialRuleApprovalRequest(
            FinancialContract.ApprovalDecision.REJECT, "Classification evidence incomplete", "CA-REF-2026-02");

        Map<String,Object> result = service.decide("TAX_RULE", "tax-1", request, actor);

        assertEquals("REJECTED", result.get("reviewStatus"));
        assertEquals(false, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("SET APPROVED=0,ACTIVE=0"), any(Object[].class));
    }

    @Test
    void kuTaxProfileDraftPersistsPlaceOfSupplyAndActorWithoutActivating() {
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-test").email("admin@example.test").role("ADMIN").build());
        KuLegalTaxProfileDraftRequest request = new KuLegalTaxProfileDraftRequest(
            "Kura Ventures Private Limited", FinancialContract.TaxRegistrationStatus.PENDING,
            null, "Registered office address", "03", "Kurali, Punjab",
            "KU-2026", "9983", "9983", "9983", "9967",
            FinancialContract.StatutoryAssessment.UNASSESSED,
            FinancialContract.StatutoryAssessment.UNASSESSED,
            LocalDate.of(2026, 10, 1), null, "Pending CA review", "CA-CASE-001");

        Map<String,Object> result = service.createKuTaxProfile(request, actor);

        assertEquals("DRAFT", result.get("reviewStatus"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("INSERT INTO KU_FINANCIAL_TAX_PROFILE"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void repeatingTheSameApprovalIsIdempotentAndDoesNotCreateAnotherAuditEvent() {
        when(jdbc.queryForList(anyString(), any(Object[].class)))
            .thenReturn(List.of(Map.of("RULE_ID", "bpf-1", "REVIEW_STATUS", "APPROVED")));
        FinancialRuleApprovalRequest request = new FinancialRuleApprovalRequest(
            FinancialContract.ApprovalDecision.APPROVE, "Reviewed by CA", "CA-REF-2026-01");

        Map<String,Object> result = service.decide("BUYER_PLATFORM_FEE", "bpf-1", request, actor);

        assertEquals(true, result.get("idempotentReplay"));
        assertEquals(false, result.get("active"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void tieredBuyerFeeIsRejectedUntilItsPersistenceContractIsSupported() {
        BuyerPlatformFeeRuleDraftRequest request = new BuyerPlatformFeeRuleDraftRequest(
            FinancialContract.FeeScope.PLATFORM, null, FinancialContract.FeeModel.TIERED,
            new BigDecimal("1.000"), List.of(), FinancialContract.FeeBasis.ORDER_PAYABLE, null,
            LocalDate.of(2026, 10, 1), null, "Draft", "EVIDENCE-2");

        assertThrows(ApiException.class, () -> service.createBuyerFeeRule(request, actor));
        verifyNoInteractions(jdbc);
    }
}
