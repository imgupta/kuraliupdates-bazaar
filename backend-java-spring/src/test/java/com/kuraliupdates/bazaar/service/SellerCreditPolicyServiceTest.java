package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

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
    void postpaidRequiresReasonableCreditLimitAndDueGraceBounds() {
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
}
