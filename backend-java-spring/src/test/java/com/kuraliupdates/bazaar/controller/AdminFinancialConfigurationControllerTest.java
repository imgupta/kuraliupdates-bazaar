package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.financial.BuyerPlatformFeeRuleDraftRequest;
import com.kuraliupdates.bazaar.dto.financial.FinancialRuleApprovalRequest;
import com.kuraliupdates.bazaar.dto.financial.KuLegalTaxProfileDraftRequest;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.financial.contract.FinancialContract;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminFinancialConfigurationControllerTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private Authentication actor;
    @InjectMocks private AdminFinancialConfigurationController controller;

    private void admin() {
        when(actor.isAuthenticated()).thenReturn(true);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(actor).getAuthorities();
    }

    @Test
    void buyerFeeDraftIsAlwaysUnapprovedAndInactiveAndCreatesAuditRecord() {
        admin();
        when(actor.getName()).thenReturn("admin-test");
        BuyerPlatformFeeRuleDraftRequest request = new BuyerPlatformFeeRuleDraftRequest(
            FinancialContract.FeeScope.PLATFORM, null, FinancialContract.FeeModel.PERCENTAGE,
            new BigDecimal("1.000"), null, FinancialContract.FeeBasis.ORDER_PAYABLE, null,
            LocalDate.of(2026, 10, 1), null, "CA review pending", "CASE-PR3-001");

        Map<String,Object> result = controller.createBuyerFeeRule(request, actor);

        assertEquals("DRAFT", result.get("reviewStatus"));
        assertEquals(false, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("INSERT INTO BUYER_PLATFORM_FEE_RULES"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void approvalNeverActivatesFinancialRule() {
        admin();
        when(actor.getName()).thenReturn("admin-test");
        when(jdbc.queryForList(anyString(), any(Object[].class)))
            .thenReturn(List.of(Map.of("RULE_ID", "bpf-1", "REVIEW_STATUS", "DRAFT")));
        FinancialRuleApprovalRequest request = new FinancialRuleApprovalRequest(
            FinancialContract.ApprovalDecision.APPROVE, "Reviewed by CA", "CA-REF-2026-01");

        Map<String,Object> result = controller.decide("BUYER_PLATFORM_FEE", "bpf-1", request, actor);

        assertEquals("APPROVED", result.get("reviewStatus"));
        assertEquals(true, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("SET APPROVED=1,ACTIVE=0"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void rejectedDraftRemainsInactiveAndRecordsRejection() {
        admin();
        when(actor.getName()).thenReturn("admin-test");
        when(jdbc.queryForList(anyString(), any(Object[].class)))
            .thenReturn(List.of(Map.of("TAX_RULE_ID", "tax-1", "REVIEW_STATUS", "DRAFT")));
        FinancialRuleApprovalRequest request = new FinancialRuleApprovalRequest(
            FinancialContract.ApprovalDecision.REJECT, "Classification evidence incomplete", "CA-REF-2026-02");

        Map<String,Object> result = controller.decide("TAX_RULE", "tax-1", request, actor);

        assertEquals("REJECTED", result.get("reviewStatus"));
        assertEquals(false, result.get("approved"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("SET APPROVED=0,ACTIVE=0"), any(Object[].class));
    }

    @Test
    void kuTaxProfileDraftPersistsPlaceOfSupplyAndActorWithoutActivating() {
        admin();
        when(actor.getName()).thenReturn("admin-test");
        KuLegalTaxProfileDraftRequest request = new KuLegalTaxProfileDraftRequest(
            "Kura Ventures Private Limited", FinancialContract.TaxRegistrationStatus.PENDING,
            null, "Registered office address", "03", "Kurali, Punjab",
            "KU-2026", "9983", "9983", "9983", "9967",
            FinancialContract.StatutoryAssessment.UNASSESSED,
            FinancialContract.StatutoryAssessment.UNASSESSED,
            LocalDate.of(2026, 10, 1), null, "Pending CA review", "CA-CASE-001");

        Map<String,Object> result = controller.createKuTaxProfile(request, actor);

        assertEquals("DRAFT", result.get("reviewStatus"));
        assertEquals(false, result.get("active"));
        verify(jdbc).update(contains("INSERT INTO KU_FINANCIAL_TAX_PROFILE"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO FINANCIAL_CONFIGURATION_AUDIT"), any(Object[].class));
    }

    @Test
    void repeatingTheSameApprovalIsIdempotentAndDoesNotCreateAnotherAuditEvent() {
        admin();
        when(jdbc.queryForList(anyString(), any(Object[].class)))
            .thenReturn(List.of(Map.of("RULE_ID", "bpf-1", "REVIEW_STATUS", "APPROVED")));
        FinancialRuleApprovalRequest request = new FinancialRuleApprovalRequest(
            FinancialContract.ApprovalDecision.APPROVE, "Reviewed by CA", "CA-REF-2026-01");

        Map<String,Object> result = controller.decide("BUYER_PLATFORM_FEE", "bpf-1", request, actor);

        assertEquals(true, result.get("idempotentReplay"));
        assertEquals(false, result.get("active"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void unauthenticatedActorCannotCreateConfiguration() {
        when(actor.isAuthenticated()).thenReturn(false);
        BuyerPlatformFeeRuleDraftRequest request = new BuyerPlatformFeeRuleDraftRequest(
            FinancialContract.FeeScope.PLATFORM, null, FinancialContract.FeeModel.FIXED,
            new BigDecimal("2.000"), null, FinancialContract.FeeBasis.FIXED_PER_ORDER, null,
            LocalDate.of(2026, 10, 1), null, "Draft", "EVIDENCE-1");

        assertThrows(ApiException.class, () -> controller.createBuyerFeeRule(request, actor));
        verifyNoInteractions(jdbc);
    }

    @Test
    void tieredBuyerFeeIsRejectedUntilItsPersistenceContractIsSupported() {
        admin();
        BuyerPlatformFeeRuleDraftRequest request = new BuyerPlatformFeeRuleDraftRequest(
            FinancialContract.FeeScope.PLATFORM, null, FinancialContract.FeeModel.TIERED,
            new BigDecimal("1.000"), List.of(), FinancialContract.FeeBasis.ORDER_PAYABLE, null,
            LocalDate.of(2026, 10, 1), null, "Draft", "EVIDENCE-2");

        assertThrows(ApiException.class, () -> controller.createBuyerFeeRule(request, actor));
        verifyNoInteractions(jdbc);
    }
}
