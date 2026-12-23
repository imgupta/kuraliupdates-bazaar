package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerBillingCreditNoteService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerBillingCreditNoteTest {
    @Mock private AuthService authService;
    @Mock private SellerRepository sellers;
    @Mock private JdbcTemplate jdbc;
    @Mock private Authentication actor;
    private SellerBillingCompletionController controller;

    @BeforeEach
    void setUp() {
        SellerBillingCreditNoteService creditNoteService = new SellerBillingCreditNoteService(jdbc);
        controller = new SellerBillingCompletionController(authService, sellers, null, null, null, null, creditNoteService);
    }

    private void admin() {
        when(actor.isAuthenticated()).thenReturn(true);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(actor).getAuthorities();
        when(actor.getPrincipal()).thenReturn(UserEntity.builder().userId("admin-1").email("admin@example.test").role("ADMIN").build());
    }

    private void invoiceRows() {
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.startsWith("SELECT SELLER_ID FROM SELLER_BILLING_INVOICES")) return Map.of("SELLER_ID", "seller-1");
            if (sql.startsWith("SELECT SELLER_ID,TOTAL_AMOUNT,PAID_AMOUNT")) return Map.of(
                "SELLER_ID", "seller-1", "TOTAL_AMOUNT", new BigDecimal("100.00"),
                "PAID_AMOUNT", new BigDecimal("80.00"));
            throw new AssertionError("Unexpected query: " + sql);
        });
        when(jdbc.queryForObject(anyString(), eq(String.class), any(Object[].class))).thenReturn("seller-1");
    }

    @Test
    void creditNoteRestoresPreviouslyAllocatedPrepaidAndReconcilesInvoiceBalance() {
        admin();
        invoiceRows();
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("WHERE CREDIT_NOTE_ID=?")) return List.of();
            if (sql.contains("FROM SELLER_BILLING_ALLOCATIONS")) return List.of(Map.of(
                "ALLOCATION_ID", "allocation-1", "AMOUNT", new BigDecimal("30.00"),
                "RESTORED_AMOUNT", new BigDecimal("0.00")));
            throw new AssertionError("Unexpected query: " + sql);
        });
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
            .thenReturn(BigDecimal.ZERO);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String,Object> result = controller.creditNote("invoice-1",
            new SellerBillingCompletionController.CreditNoteRequest(
                new BigDecimal("50.00"), "Order charge correction", "credit-note-idempotency-0001"), actor);

        assertEquals(new BigDecimal("30.00"), result.get("prepaidRestored"));
        assertEquals(new BigDecimal("0.00"), result.get("outstandingAmount"));
        assertEquals(false, result.get("idempotentReplay"));
        org.mockito.ArgumentCaptor<Object[]> ledgerArgs = org.mockito.ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("INSERT INTO SELLER_PREPAID_LEDGER"), ledgerArgs.capture());
        Object[] restoredEntry = ledgerArgs.getValue();
        assertTrue(java.util.Arrays.stream(restoredEntry)
            .anyMatch(v -> String.valueOf(v).startsWith("CREDIT_NOTE:")));
        assertTrue(String.valueOf(restoredEntry[3]).length() <= 100);
        verify(jdbc).update(contains("UPDATE SELLER_BILLING_INVOICES SET PAID_AMOUNT"), any(Object[].class));
    }

    @Test
    void repeatedCreditNoteRequestReturnsExistingNoteWithoutRestoringTwice() {
        admin();
        invoiceRows();
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("WHERE CREDIT_NOTE_ID=?")) return List.of(Map.of(
                "CREDIT_NOTE_ID", "existing-cn", "INVOICE_ID", "invoice-1",
                "AMOUNT", new BigDecimal("50.00"), "REASON", "Order charge correction", "STATUS", "ISSUED"));
            throw new AssertionError("No further allocation lookup is expected on replay: " + sql);
        });
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
            .thenReturn(new BigDecimal("30.00"), new BigDecimal("50.00"));

        Map<String,Object> result = controller.creditNote("invoice-1",
            new SellerBillingCompletionController.CreditNoteRequest(
                new BigDecimal("50.00"), "Order charge correction", "credit-note-idempotency-0001"), actor);

        assertEquals(new BigDecimal("30.00"), result.get("prepaidRestored"));
        assertEquals(true, result.get("idempotentReplay"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
