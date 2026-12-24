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
                    "SOURCE_TYPE", "DELIVERY_CHARGE", "SOURCE_ID", "SDL-1", "ORDER_ID", "O-DELIVERY-1",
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
        assertEquals("DELIVERY_CHARGE", lines.get(0).get("SOURCE_TYPE"));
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
    void monthlyIssuanceSkipsExistingSellerPeriodWithoutDuplicateInvoiceOrOutboxWrite() {
        LocalDate period = LocalDate.of(2026, 10, 1);
        when(jdbc.queryForList("SELECT SELLER_ID FROM SELLERS ORDER BY SELLER_ID", String.class))
                .thenReturn(List.of("S-1"));
        when(jdbc.queryForObject(contains("FOR UPDATE"), eq(String.class), eq("S-1"))).thenReturn("S-1");
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
                "INVOICE_ID", "sbi-existing", "STATUS", "ISSUED", "TOTAL_AMOUNT", new BigDecimal("15.00"))));

        Map<String,Object> result = new SellerBillingInvoiceService(jdbc).generateMonthly(period);

        assertEquals(0, result.get("created"));
        assertEquals(1, result.get("skipped"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void monthlyIssuanceRejectsCurrentOpenMonthBeforeDatabaseAccess() {
        LocalDate currentMonth = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).withDayOfMonth(1);

        assertThrows(IllegalArgumentException.class,
                () -> new SellerBillingInvoiceService(jdbc).generateMonthly(currentMonth));

        verifyNoInteractions(jdbc);
    }

    @Test
    void sellerInvoicePdfRendersOnlyInvoiceAndLinesOwnedByRequestedSeller() {
        Map<String,Object> invoice = new java.util.HashMap<>();
        invoice.put("INVOICE_ID", "sbi-1");
        invoice.put("SELLER_ID", "seller-1");
        invoice.put("STORE_NAME", "Kurali Store");
        invoice.put("PERIOD_START", "2026-10-01");
        invoice.put("PERIOD_END", "2026-10-31");
        invoice.put("SUBTOTAL", new BigDecimal("100.00"));
        invoice.put("TAX_AMOUNT", null);
        invoice.put("TOTAL_AMOUNT", new BigDecimal("100.00"));
        invoice.put("PAID_AMOUNT", BigDecimal.ZERO);
        invoice.put("DOCUMENT_TYPE", "COMMERCIAL_STATEMENT");
        invoice.put("TAX_STATUS", "NOT_ASSESSED_NOT_ZERO_RATED");
        invoice.put("STATUTORY_ENABLED", 0);
        invoice.put("ISSUER_TYPE", "PLATFORM");
        invoice.put("CREDIT_NOTE_AMOUNT", BigDecimal.ZERO);
        invoice.put("DEBIT_NOTE_AMOUNT", BigDecimal.ZERO);
        invoice.put("OUTSTANDING_AMOUNT", new BigDecimal("100.00"));
        invoice.put("STATUS", "ISSUED");
        invoice.put("DUE_DATE", "2026-11-07");
        invoice.put("ISSUED_AT", "2026-11-01T10:00:00");
        when(jdbc.queryForMap(contains("FROM SELLER_BILLING_INVOICES I JOIN SELLERS"), any(Object[].class)))
                .thenReturn(invoice);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        byte[] pdf = new SellerBillingInvoiceService(jdbc).renderInvoicePdf("sbi-1", "seller-1");

        String header = new String(pdf, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(header.startsWith("%PDF-"));
        verify(jdbc).queryForMap(contains("WHERE I.INVOICE_ID=? AND I.SELLER_ID=?"), any(Object[].class));
    }

    @Test
    void sellerInvoiceDetailReturnsOnlySellerScopedLinesAndCreditDebitOutstandingProjection() {
        List<Map<String, Object>> lines = List.of(Map.of("SOURCE_ID", "line-1"));
        Map<String, Object> invoice = Map.of("INVOICE_ID", "invoice-1",
                "CREDIT_NOTE_AMOUNT", new BigDecimal("5.00"),
                "DEBIT_NOTE_AMOUNT", new BigDecimal("2.00"),
                "OUTSTANDING_AMOUNT", new BigDecimal("17.00"));
        when(jdbc.queryForList(contains("SELLER_BILLING_INVOICE_LINES"), any(Object[].class))).thenReturn(lines);
        when(jdbc.queryForMap(contains("FROM SELLER_BILLING_INVOICES I WHERE"), any(Object[].class))).thenReturn(invoice);

        Map<String, Object> result = new SellerBillingInvoiceService(jdbc)
                .sellerInvoiceDetail("invoice-1", "seller-1");

        assertEquals(invoice, result.get("invoice"));
        assertEquals(lines, result.get("lines"));
        verify(jdbc, never()).queryForObject(anyString(), eq(Integer.class), any(Object[].class));
    }

    @Test
    void sellerInvoiceDetailReturnsNotFoundWhenNoLinesAndInvoiceIsNotOwned() {
        when(jdbc.queryForList(contains("SELLER_BILLING_INVOICE_LINES"), any(Object[].class))).thenReturn(List.of());
        when(jdbc.queryForObject(contains("SELECT COUNT(*) FROM SELLER_BILLING_INVOICES"),
                eq(Integer.class), any(Object[].class))).thenReturn(0);

        assertThrows(com.kuraliupdates.bazaar.exception.ApiException.class,
                () -> new SellerBillingInvoiceService(jdbc).sellerInvoiceDetail("invoice-1", "seller-1"));
    }

    @Test
    void previewRejectsAnOpenBillingMonth() {
        LocalDate currentMonth = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).withDayOfMonth(1);
        assertThrows(IllegalArgumentException.class,
            () -> new SellerBillingInvoiceService(jdbc).previewSellerMonthly("S-1", currentMonth));
        verifyNoInteractions(jdbc);
    }
}
