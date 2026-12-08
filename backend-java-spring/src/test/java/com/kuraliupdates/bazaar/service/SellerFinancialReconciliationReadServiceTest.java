package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerFinancialReconciliationReadServiceTest {
    @Mock private JdbcTemplate jdbc;


    @Test
    void summaryUsesSellerScopedAggregatesAndNormalizedFilters() {
        Map<String,Object> row = Map.of("ORDER_COUNT", 2);
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenReturn(row);
        Map<String,Object> result = new SellerFinancialReconciliationReadService(jdbc).summary(
            "seller-1", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), " accepted ", " paid ", " issued ");
        assertSame(row, result);
        verify(jdbc).queryForMap(argThat(sql -> sql.contains("WITH COMMISSION_TOTALS") && sql.contains("SELLER_CHARGE_TOTALS")
                && sql.contains("WHERE O.SELLER_ID=?") && sql.contains("AND I.STATUS=?")),
            eq(new Object[]{"seller-1", java.sql.Date.valueOf("2026-12-01"), java.sql.Date.valueOf("2026-12-08"), "ACCEPTED", "PAID", "ISSUED"}));
    }

    @Test
    void issuesAreSellerScopedBoundedAndKeepIssueClassification() {
        List<Map<String,Object>> rows = List.of(Map.of("ISSUE_CODE", "MISSING_FINANCIAL_SNAPSHOT"));
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(rows);
        List<Map<String,Object>> result = new SellerFinancialReconciliationReadService(jdbc).issues(
            "seller-1", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), null, " unpaid ", "not_invoiced");
        assertSame(rows, result);
        verify(jdbc).queryForList(argThat(sql -> sql.contains("MISSING_FINANCIAL_SNAPSHOT") && sql.contains("FETCH FIRST 500 ROWS ONLY")
                && sql.contains("NOT EXISTS") && sql.contains("WHERE O.SELLER_ID=?")),
            eq(new Object[]{"seller-1", java.sql.Date.valueOf("2026-12-01"), java.sql.Date.valueOf("2026-12-08"), "UNPAID"}));
    }

    @Test
    void summaryAndIssuesRejectUnsupportedInvoiceStatusBeforeDatabaseRead() {
        SellerFinancialReconciliationReadService service = new SellerFinancialReconciliationReadService(jdbc);
        assertThrows(ApiException.class, () -> service.summary("seller-1", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), null, null, "UNKNOWN"));
        assertThrows(ApiException.class, () -> service.issues("seller-1", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), null, null, "UNKNOWN"));
        verifyNoInteractions(jdbc);
    }
    @Test
    void paginatedOrdersUseSellerScopedBoundFiltersAndReturnPageMetadata() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(3);
        List<Map<String,Object>> rows = List.of(Map.of("ORDER_ID", "order-1"));
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(rows);

        Map<String,Object> result = new SellerFinancialReconciliationReadService(jdbc).orders(
            "seller-1", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7),
            " accepted_by_seller ", " paid ", " issued ", 2, 25);

        assertSame(rows, result.get("items"));
        assertEquals(3, result.get("total"));
        assertEquals(2, result.get("page"));
        assertEquals(25, result.get("size"));
        verify(jdbc).queryForObject(contains("WHERE O.SELLER_ID=? AND O.PLACED_AT>=? AND O.PLACED_AT<?"),
            eq(Integer.class), eq(new Object[]{"seller-1", java.sql.Date.valueOf("2026-12-01"),
                java.sql.Date.valueOf("2026-12-08"), "ACCEPTED_BY_SELLER", "PAID", "ISSUED"}));
        verify(jdbc).queryForList(contains("OFFSET ? ROWS FETCH NEXT ? ROWS ONLY"),
            eq(new Object[]{"seller-1", java.sql.Date.valueOf("2026-12-01"),
                java.sql.Date.valueOf("2026-12-08"), "ACCEPTED_BY_SELLER", "PAID", "ISSUED", 50, 25}));
    }

    @Test
    void notInvoicedFilterUsesScopedNotExistsWithoutExtraBind() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        new SellerFinancialReconciliationReadService(jdbc).orders(
            "seller-1", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1),
            null, null, "not_invoiced", 0, 50);

        verify(jdbc).queryForObject(contains("NOT EXISTS"), eq(Integer.class),
            eq(new Object[]{"seller-1", java.sql.Date.valueOf("2026-12-01"),
                java.sql.Date.valueOf("2026-12-02")}));
    }

    @Test
    void unsupportedInvoiceStatusFilterIsRejectedBeforeDatabaseRead() {
        assertThrows(ApiException.class, () -> new SellerFinancialReconciliationReadService(jdbc).orders(
            "seller-1", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1),
            null, null, "UNKNOWN", 0, 50));
        verifyNoInteractions(jdbc);
    }

    @Test
    void sellerSearchUsesBoundParametersAndReturnsRows() {
        List<Map<String,Object>> rows = List.of(Map.of("SELLER_ID", "seller-1"));
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(rows);
        assertSame(rows, new SellerFinancialReconciliationReadService(jdbc).sellers("KURALI"));
        verify(jdbc).queryForList(contains("UPPER(SELLER_ID) LIKE ?"), eq(new Object[]{"%KURALI%", "%KURALI%", "%KURALI%", "%KURALI%"}));
    }

    @Test
    void emptySellerSearchUsesBoundedDefaultListing() {
        List<Map<String,Object>> rows = List.of(Map.of("SELLER_ID", "seller-1"));
        when(jdbc.queryForList(anyString())).thenReturn(rows);
        assertSame(rows, new SellerFinancialReconciliationReadService(jdbc).sellers(""));
        verify(jdbc).queryForList(contains("FETCH FIRST 50 ROWS ONLY"));
    }

    @Test
    void orderDetailIsSellerScopedAndReturnsFinancialComponentsAndLedgers() {
        when(jdbc.queryForList(contains("FROM ORDER_FINANCIAL_SNAPSHOTS"), any(Object[].class)))
            .thenReturn(List.of(Map.of("ORDER_ID", "order-1")));
        when(jdbc.queryForList(contains("FROM ORDER_FINANCIAL_COMPONENTS"), any(Object[].class)))
            .thenReturn(List.of(Map.of("COMPONENT_KEY", "PRODUCT")));
        when(jdbc.queryForList(contains("FROM SELLER_COMMISSION_LEDGER"), any(Object[].class)))
            .thenReturn(List.of(Map.of("LEDGER_ID", "ledger-1")));
        when(jdbc.queryForList(contains("FROM SELLER_ORDER_CHARGES"), any(Object[].class)))
            .thenReturn(List.of(Map.of("CHARGE_ID", "charge-1")));

        Map<String,Object> result = new SellerFinancialReconciliationReadService(jdbc).orderDetail("seller-1", "order-1");

        assertTrue(result.containsKey("snapshot"));
        assertEquals(1, ((List<?>) result.get("components")).size());
        assertEquals(1, ((List<?>) result.get("commissionLedger")).size());
        assertEquals(1, ((List<?>) result.get("sellerCharges")).size());
        verify(jdbc).queryForList(contains("WHERE O.SELLER_ID=? AND O.ORDER_ID=?"), eq(new Object[]{"seller-1", "order-1"}));
    }

    @Test
    void missingSellerScopedSnapshotReturnsNotFoundWithoutReadingFinancialChildren() {
        when(jdbc.queryForList(contains("FROM ORDER_FINANCIAL_SNAPSHOTS"), any(Object[].class))).thenReturn(List.of());
        ApiException error = assertThrows(ApiException.class,
            () -> new SellerFinancialReconciliationReadService(jdbc).orderDetail("seller-1", "order-404"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(jdbc, times(1)).queryForList(anyString(), any(Object[].class));
    }

    @Test
    void missingInvoiceNoticeReturnsExplicitNotQueuedState() {
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        assertEquals(Map.of("invoiceId", "inv-1", "status", "NOT_QUEUED", "deliveryEnabled", false, "sent", false),
            new SellerFinancialReconciliationReadService(jdbc).emailStatus("inv-1"));
    }

    @Test
    void existingInvoiceNoticeIsNeverReportedAsDeliveredWhenWorkerIsDisabled() {
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of("STATUS", "PENDING", "ATTEMPTS", 0)));
        Map<String,Object> result = new SellerFinancialReconciliationReadService(jdbc).emailStatus("inv-1");
        assertEquals("PENDING", result.get("STATUS"));
        assertEquals(false, result.get("deliveryEnabled"));
        assertEquals(false, result.get("sent"));
        assertTrue(String.valueOf(result.get("notice")).contains("not delivered"));
    }
    @Test
    void invoiceSellerLookupReturnsOwningSellerIdUsingBoundInvoiceId() {
        when(jdbc.queryForList(anyString(), any(Object[].class)))
            .thenReturn(List.of(Map.of("SELLER_ID", "seller-1")));
        assertEquals("seller-1",
            new SellerFinancialReconciliationReadService(jdbc).invoiceSellerId("invoice-1"));
        verify(jdbc).queryForList(
            eq("SELECT SELLER_ID FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=?"),
            eq(new Object[]{"invoice-1"}));
    }

    @Test
    void missingInvoiceSellerLookupPreservesNotFoundBehavior() {
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        ApiException error = assertThrows(ApiException.class,
            () -> new SellerFinancialReconciliationReadService(jdbc).invoiceSellerId("missing"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
    }
}
