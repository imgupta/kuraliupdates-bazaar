package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerBillingInvoiceServiceTest {
    @Mock private JdbcTemplate jdbc;

    @Test
    void previewReadsOnlyTheSelectedSellerPeriodAndDoesNotMutateBillingSources() {
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.of(
            "SELLER_ID", "S-1", "STORE_NAME", "Kurali Store", "EMAIL", "seller@example.test", "GST_NUMBER", ""));
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("FROM SELLER_COMMISSION_LEDGER L")) {
                return List.of(Map.of(
                    "SOURCE_TYPE", "COMMISSION", "SOURCE_ID", "L-1", "ORDER_ID", "O-1",
                    "DESCRIPTION", "Commission", "BASIS_AMOUNT", new BigDecimal("100.00"),
                    "RATE", new BigDecimal("1.00"), "LINE_AMOUNT", new BigDecimal("1.00"),
                    "CREATED_AT", "2026-10-10T10:00:00"));
            }
            return List.of();
        });

        Map<String,Object> result = new SellerBillingInvoiceService(jdbc)
            .previewSellerMonthly("S-1", LocalDate.of(2026, 10, 1));

        assertEquals("COMMERCIAL_STATEMENT", result.get("documentType"));
        assertEquals(false, result.get("statutoryTaxInvoice"));
        assertEquals("NOT_ENABLED", result.get("emailDelivery"));
        assertNull(result.get("taxAmount"));
        assertEquals("NOT_ASSESSED_NOT_ZERO_RATED", result.get("taxStatus"));
        assertEquals(new BigDecimal("1.00"), result.get("totalAmount"));
        assertEquals(true, result.get("canIssue"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
        verify(jdbc, never()).queryForObject(anyString(), eq(String.class), any(Object[].class));
    }

    @Test
    void previewIncludesUnbilledSellerDeliveryChargeLedgerEntries() {
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenReturn(Map.of(
            "SELLER_ID", "S-1", "STORE_NAME", "Kurali Store", "EMAIL", "seller@example.test", "GST_NUMBER", ""));
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("SELLER_DELIVERY_CHARGE_LEDGER")) {
                return List.of(Map.of(
                    "SOURCE_TYPE", "SELLER_DELIVERY_CHARGE", "SOURCE_ID", "SDL-1", "ORDER_ID", "O-DELIVERY-1",
                    "DESCRIPTION", "Seller delivery liability", "BASIS_AMOUNT", new BigDecimal("35.00"),
                    "RATE", BigDecimal.ZERO, "LINE_AMOUNT", new BigDecimal("35.00"),
                    "CREATED_AT", "2026-10-10T10:00:00"));
            }
            return List.of();
        });

        Map<String,Object> result = new SellerBillingInvoiceService(jdbc)
            .previewSellerMonthly("S-1", LocalDate.of(2026, 10, 1));

        assertEquals(new BigDecimal("35.00"), result.get("totalAmount"));
        assertEquals(1, result.get("lineCount"));
        @SuppressWarnings("unchecked")
        List<Map<String,Object>> lines = (List<Map<String,Object>>) result.get("lines");
        assertEquals("SELLER_DELIVERY_CHARGE", lines.get(0).get("SOURCE_TYPE"));
        assertEquals("SDL-1", lines.get(0).get("SOURCE_ID"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void repeatedSellerPeriodIssuanceReturnsExistingInvoiceWithoutCreatingAnother() {
        when(jdbc.queryForObject(anyString(), eq(String.class), eq("S-1"))).thenReturn("S-1");
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
            "INVOICE_ID", "sbi-existing", "STATUS", "ISSUED", "TOTAL_AMOUNT", new BigDecimal("15.00"))));

        Map<String,Object> result = new SellerBillingInvoiceService(jdbc)
            .generateSellerMonthly("S-1", LocalDate.of(2026, 10, 1));

        assertEquals("sbi-existing", result.get("INVOICE_ID"));
        assertEquals(false, result.get("created"));
        assertEquals(true, result.get("idempotentReplay"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void previewRejectsAnOpenBillingMonth() {
        LocalDate currentMonth = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).withDayOfMonth(1);
        assertThrows(IllegalArgumentException.class,
            () -> new SellerBillingInvoiceService(jdbc).previewSellerMonthly("S-1", currentMonth));
        verifyNoInteractions(jdbc);
    }
}
