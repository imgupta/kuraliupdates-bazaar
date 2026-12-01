package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerBillingDebitNoteServiceTest {
    @Mock private JdbcTemplate jdbc;

    @Test
    void debitNoteIsLinkedIdempotentAndDoesNotRewriteInvoiceTotal() {
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.startsWith("SELECT SELLER_ID FROM SELLER_BILLING_INVOICES")) return Map.of("SELLER_ID", "seller-1");
            if (sql.contains("FOR UPDATE")) return Map.of(
                "SELLER_ID", "seller-1", "TOTAL_AMOUNT", new BigDecimal("100.00"),
                "PAID_AMOUNT", new BigDecimal("20.00"), "STATUS", "PARTIALLY_PAID");
            throw new AssertionError(sql);
        });
        when(jdbc.queryForObject(anyString(), eq(String.class), eq("seller-1"))).thenReturn("seller-1");
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
            .thenReturn(BigDecimal.ZERO, new BigDecimal("5.00"));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        Map<String,Object> result = new SellerBillingDebitNoteService(jdbc).issue(
            "invoice-1", new BigDecimal("5.00"), "Additional agreed commercial charge",
            "debit-note-idempotency-0001", "admin-1");

        assertEquals(new BigDecimal("85.00"), result.get("outstandingAmount"));
        assertEquals("COMMERCIAL_ADJUSTMENT", result.get("documentType"));
        assertEquals("NOT_ASSESSED", result.get("taxStatus"));
        verify(jdbc).update(contains("INSERT INTO SELLER_BILLING_DEBIT_NOTES"), any(Object[].class));
        verify(jdbc, never()).update(contains("SET TOTAL_AMOUNT"), any(Object[].class));
    }

    @Test
    void debitNoteRejectsAmountsWithMoreThanTwoDecimalPlaces() {
        assertThrows(ApiException.class, () -> new SellerBillingDebitNoteService(jdbc).issue(
            "invoice-1", new BigDecimal("1.001"), "Reason", "debit-note-idempotency-0002", "admin-1"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void debitNoteRejectsShortIdempotencyKeys() {
        assertThrows(ApiException.class, () -> new SellerBillingDebitNoteService(jdbc).issue(
            "invoice-1", new BigDecimal("1.00"), "Reason", "short", "admin-1"));
        verifyNoInteractions(jdbc);
    }
}
