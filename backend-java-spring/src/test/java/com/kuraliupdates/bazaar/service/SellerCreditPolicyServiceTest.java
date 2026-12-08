package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerCreditPolicyServiceTest {
    @Mock private JdbcTemplate jdbc;

    @Test
    void postpaidCannotBeSelectedWithoutExplicitAdminApproval() {
        when(jdbc.queryForObject(anyString(), eq(String.class), eq("S-1"))).thenReturn("S-1");
        SellerCreditPolicyService service = new SellerCreditPolicyService(jdbc);
        var change = new SellerCreditPolicyService.PolicyChange(
                "POSTPAID", BigDecimal.ZERO, new BigDecimal("500.00"),
                7, 3, false, false, null, "Requested postpaid", "FIN-APPROVAL-REF");

        assertThrows(IllegalArgumentException.class, () -> service.updatePolicy("S-1", change, "admin"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void postpaidRequiresNonNegativeCreditLimitAndDueGraceBounds() {
        when(jdbc.queryForObject(anyString(), eq(String.class), eq("S-1"))).thenReturn("S-1");
        SellerCreditPolicyService service = new SellerCreditPolicyService(jdbc);
        var change = new SellerCreditPolicyService.PolicyChange(
                "POSTPAID", BigDecimal.ZERO, new BigDecimal("-1.00"),
                7, 3, true, false, null, "Approved terms", "FIN-APPROVAL-REF");

        assertThrows(IllegalArgumentException.class, () -> service.updatePolicy("S-1", change, "admin"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void dueAndGraceDaysMustRemainWithinConfiguredSafetyBounds() {
        when(jdbc.queryForObject(anyString(), eq(String.class), eq("S-1"))).thenReturn("S-1");
        SellerCreditPolicyService service = new SellerCreditPolicyService(jdbc);
        var change = new SellerCreditPolicyService.PolicyChange(
                "PREPAID", BigDecimal.ZERO, BigDecimal.ZERO,
                0, 3, false, false, null, "Policy change", "OPS-REF");

        assertThrows(IllegalArgumentException.class, () -> service.updatePolicy("S-1", change, "admin"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void warnOnlyPersistsNoticeWithoutBlockingNewAcceptance() {
        stubPrepaidAssessment("WARN_ONLY");
        SellerCreditPolicyService service = new SellerCreditPolicyService(jdbc);

        assertDoesNotThrow(() -> service.checkOrderAcceptance("S-1", "O-1"));

        verify(jdbc).update(contains("INSERT INTO SELLER_CREDIT_NOTICES"), any(Object[].class));
    }

    @Test
    void enforceBlocksOnlyAfterPersistingTheAcceptanceNotice() {
        stubPrepaidAssessment("ENFORCE");
        SellerCreditPolicyService service = new SellerCreditPolicyService(jdbc);

        assertThrows(SellerCreditEnforcementException.class,
                () -> service.checkOrderAcceptance("S-1", "O-2"));

        verify(jdbc).update(contains("INSERT INTO SELLER_CREDIT_NOTICES"), any(Object[].class));
        Transactional tx = assertDoesNotThrow(() ->
                SellerCreditPolicyService.class.getMethod("checkOrderAcceptance", String.class, String.class)
                        .getAnnotation(Transactional.class));
        assertTrue(java.util.Arrays.asList(tx.noRollbackFor()).contains(SellerCreditEnforcementException.class));
    }

    @Test
    void postpaidExposureIncludesUnpaidInvoicesBeforeApplyingCreditLimit() {
        when(jdbc.queryForObject(contains("FOR UPDATE"), eq(String.class), eq("S-2"))).thenReturn("S-2");
        when(jdbc.queryForMap(anyString(), eq("S-2"))).thenReturn(Map.of(
                "SELLER_ID", "S-2", "BILLING_MODE", "POSTPAID",
                "MIN_PREPAID_BALANCE", BigDecimal.ZERO,
                "CREDIT_LIMIT", new BigDecimal("120.00"), "DUE_DAYS", 7, "GRACE_DAYS", 3,
                "POSTPAID_APPROVED", 1, "ADMIN_PAUSED", 0));
        when(jdbc.queryForObject(contains("ENFORCEMENT_MODE"), eq(String.class))).thenReturn("ENFORCE");
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), eq("S-2")))
                .thenReturn(BigDecimal.ZERO, new BigDecimal("50.00"), BigDecimal.ZERO,
                        BigDecimal.ZERO, new BigDecimal("100.00"), BigDecimal.ZERO);
        when(jdbc.queryForObject(contains("SELECT COUNT(*)"), eq(Integer.class), eq("S-2"), eq(3)))
                .thenReturn(0);
        SellerCreditPolicyService service = new SellerCreditPolicyService(jdbc);

        assertThrows(SellerCreditEnforcementException.class,
                () -> service.checkOrderAcceptance("S-2", "O-POSTPAID"));

        verify(jdbc).update(contains("INSERT INTO SELLER_CREDIT_NOTICES"), any(Object[].class));
    }

    @Test
    void validPolicyUpdateWritesSellerScopedPolicyAndActorAudit() {
        Map<String,Object> old = Map.of("SELLER_ID", "S-1", "BILLING_MODE", "PREPAID",
                "MIN_PREPAID_BALANCE", new BigDecimal("10.00"), "CREDIT_LIMIT", BigDecimal.ZERO,
                "DUE_DAYS", 7, "GRACE_DAYS", 3, "ADMIN_PAUSED", 0);
        when(jdbc.queryForObject(contains("FOR UPDATE"), eq(String.class), eq("S-1"))).thenReturn("S-1");
        Map<String,Object> updated = Map.of("SELLER_ID", "S-1", "BILLING_MODE", "POSTPAID",
                "MIN_PREPAID_BALANCE", BigDecimal.ZERO, "CREDIT_LIMIT", new BigDecimal("500.00"),
                "DUE_DAYS", 14, "GRACE_DAYS", 5, "ADMIN_PAUSED", 0);
        when(jdbc.queryForMap(anyString(), eq("S-1"))).thenReturn(old, updated);
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), eq("S-1")))
                .thenReturn(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        when(jdbc.queryForObject(contains("SELECT COUNT(*)"), eq(Integer.class), eq("S-1"), eq(5))).thenReturn(0);
        when(jdbc.queryForObject(contains("ENFORCEMENT_MODE"), eq(String.class))).thenReturn("WARN_ONLY");
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);
        var change = new SellerCreditPolicyService.PolicyChange("POSTPAID", new BigDecimal("0.00"),
                new BigDecimal("500.00"), 14, 5, true, false, null,
                "Approved postpaid terms", "CREDIT-APPROVAL-1");

        Map<String,Object> result = new SellerCreditPolicyService(jdbc).updatePolicy("S-1", change, "admin-user-1");

        assertEquals("POSTPAID", result.get("BILLING_MODE"));
        assertEquals("WARN_ONLY", result.get("enforcementMode"));
        verify(jdbc).update(contains("MERGE INTO SELLER_CREDIT_POLICIES"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO SELLER_CREDIT_AUDIT"), any(Object[].class));
    }

    @Test
    void validGlobalEnforcementChangeIsAuditedAndDoesNotAutoPauseSellers() {
        when(jdbc.queryForObject(contains("ENFORCEMENT_MODE"), eq(String.class))).thenReturn("OFF");
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String,Object> result = new SellerCreditPolicyService(jdbc).updateEnforcementMode(
                "warn_only", "Pilot warning mode", "EVIDENCE-2", "admin-user-1");

        assertEquals("WARN_ONLY", result.get("enforcementMode"));
        assertEquals("OFF", result.get("previousMode"));
        assertEquals(false, result.get("automaticSellerPause"));
        verify(jdbc).update(contains("UPDATE SELLER_CREDIT_ENFORCEMENT_CONFIG"), any(Object[].class));
        verify(jdbc).update(contains("INSERT INTO SELLER_CREDIT_AUDIT"), any(Object[].class));
    }

    @Test
    void sellerCreditNoticesAreBoundedToOwnerAndReadAcknowledgementIsSellerScoped() {
        when(jdbc.queryForList(contains("FROM SELLER_CREDIT_NOTICES"), eq("S-1"))).thenReturn(java.util.List.of());
        when(jdbc.update(contains("UPDATE SELLER_CREDIT_NOTICES"), eq("N-1"), eq("S-1"))).thenReturn(1);
        SellerCreditPolicyService service = new SellerCreditPolicyService(jdbc);

        assertTrue(service.sellerNotices("S-1").isEmpty());
        service.markNoticeRead("S-1", "N-1");

        verify(jdbc).queryForList(contains("WHERE SELLER_ID=?"), eq("S-1"));
        verify(jdbc).update(contains("WHERE NOTICE_ID=? AND SELLER_ID=?"), eq("N-1"), eq("S-1"));
    }

    @Test
    void sellerCreditNoticeReadRejectsForeignNoticeWithoutCrossSellerUpdate() {
        when(jdbc.update(contains("UPDATE SELLER_CREDIT_NOTICES"), eq("N-2"), eq("S-1"))).thenReturn(0);

        assertThrows(IllegalArgumentException.class,
                () -> new SellerCreditPolicyService(jdbc).markNoticeRead("S-1", "N-2"));

        verify(jdbc).update(contains("WHERE NOTICE_ID=? AND SELLER_ID=?"), eq("N-2"), eq("S-1"));
    }

    @Test
    void adminPauseRequiresReasonAndGlobalGateRequiresReasonAndEvidence() {
        when(jdbc.queryForObject(contains("FOR UPDATE"), eq(String.class), eq("S-1"))).thenReturn("S-1");
        when(jdbc.queryForMap(anyString(), eq("S-1"))).thenReturn(Map.of("SELLER_ID", "S-1"));
        var pause = new SellerCreditPolicyService.PolicyChange("PREPAID", BigDecimal.ZERO,
                BigDecimal.ZERO, 7, 3, false, true, " ", "Pause", "EVIDENCE");

        assertThrows(IllegalArgumentException.class,
                () -> new SellerCreditPolicyService(jdbc).updatePolicy("S-1", pause, "admin-1"));
        assertThrows(IllegalArgumentException.class,
                () -> new SellerCreditPolicyService(jdbc).updateEnforcementMode("ENFORCE", " ", "EVIDENCE", "admin-1"));
        assertThrows(IllegalArgumentException.class,
                () -> new SellerCreditPolicyService(jdbc).updateEnforcementMode("ENFORCE", "Reason", " ", "admin-1"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    private void stubPrepaidAssessment(String gate) {
        when(jdbc.queryForObject(contains("FOR UPDATE"), eq(String.class), eq("S-1"))).thenReturn("S-1");
        when(jdbc.queryForMap(anyString(), eq("S-1"))).thenReturn(Map.of(
                "SELLER_ID", "S-1", "BILLING_MODE", "PREPAID",
                "MIN_PREPAID_BALANCE", new BigDecimal("10.00"),
                "CREDIT_LIMIT", BigDecimal.ZERO, "DUE_DAYS", 7, "GRACE_DAYS", 3,
                "POSTPAID_APPROVED", 0, "ADMIN_PAUSED", 0));
        when(jdbc.queryForObject(contains("ENFORCEMENT_MODE"), eq(String.class))).thenReturn(gate);
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), eq("S-1")))
                .thenReturn(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        when(jdbc.queryForObject(contains("SELECT COUNT(*)"), eq(Integer.class), eq("S-1"), eq(3)))
                .thenReturn(0);
    }
}
