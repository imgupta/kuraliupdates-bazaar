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
