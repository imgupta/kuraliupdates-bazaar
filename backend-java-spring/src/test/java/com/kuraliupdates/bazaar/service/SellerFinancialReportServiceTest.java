package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerFinancialReportServiceTest {
    @Mock private JdbcTemplate jdbc;

    @Test
    void reportSeparatesGmvRevenueCashTaxAndUnresolvedFees() {
        when(jdbc.queryForMap(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("FROM ORDERS O LEFT JOIN ORDER_FINANCIAL_SNAPSHOTS")) return Map.of(
                "ORDER_COUNT", 2, "LEGACY_ORDERS_WITHOUT_SNAPSHOT", 1, "SNAPSHOT_ORDER_COUNT", 1,
                "PRODUCT_GMV", new BigDecimal("1000.00"), "DISCOUNTS", new BigDecimal("100.00"),
                "BUYER_DELIVERY_FEES", new BigDecimal("40.00"), "BUYER_PLATFORM_FEES", new BigDecimal("5.00"),
                "TAX_UNASSESSED_ORDERS", 2, "DELIVERY_UNRESOLVED_ORDERS", 2);
            if (sql.contains("FROM SELLER_COMMISSION_LEDGER")) return Map.of(
                "COMMISSION_NET", new BigDecimal("18.00"), "COMMISSION_ACCRUED", new BigDecimal("20.00"),
                "COMMISSION_REVERSED", new BigDecimal("2.00"));
            if (sql.contains("FROM SELLER_ORDER_CHARGES")) return Map.of(
                "SELLER_PLATFORM_FEE_CHARGES", new BigDecimal("7.00"), "SELLER_PLATFORM_FEE_ROWS", 1);
            if (sql.contains("FROM SELLER_BILLING_INVOICES")) return Map.of(
                "INVOICED_GROSS", new BigDecimal("25.00"), "INVOICE_PAID", new BigDecimal("10.00"),
                "OUTSTANDING", new BigDecimal("10.00"), "INVOICE_COUNT", 1);
            if (sql.contains("FROM SELLER_BILLING_CREDIT_NOTES")) return Map.of(
                "CREDIT_NOTES_ISSUED", new BigDecimal("5.00"), "CREDIT_NOTE_COUNT", 1);
            if (sql.contains("FROM DUAL")) return Map.of(
                "VERIFIED_PREPAID_RECEIPTS", new BigDecimal("10.00"),
                "PREPAID_ALLOCATED", new BigDecimal("8.00"), "PREPAID_RESTORED", new BigDecimal("2.00"));
            if (sql.contains("FROM ADMIN_ORDER_REFUNDS")) return Map.of(
                "PROCESSED_ADMIN_REFUNDS", new BigDecimal("12.00"),
                "PENDING_ADMIN_REFUNDS", new BigDecimal("4.00"),
                "ADMIN_COMMISSION_REFUND_BASIS", new BigDecimal("10.00"),
                "PROCESSED_ADMIN_REFUND_COUNT", 1, "PENDING_ADMIN_REFUND_COUNT", 1,
                "PROCESSED_ADMIN_REFUNDS_WITH_UNKNOWN_BASIS", 1);
            if (sql.contains("FROM SELLER_RETURN_CASES")) return Map.of(
                "SELLER_CONFIRMED_RETURN_REFUNDS", new BigDecimal("4.00"), "CONFIRMED_RETURN_COUNT", 1);
            if (sql.contains("FROM ADMIN_ORDER_REFUNDS")) return Map.of(
                "PROCESSED_ADMIN_REFUNDS", new BigDecimal("12.00"),
                "ADMIN_REFUND_PRODUCT_COMMISSION_BASIS", new BigDecimal("10.00"),
                "ADMIN_REFUNDS_WITH_UNKNOWN_BASIS", 1,
                "PROCESSED_ADMIN_REFUND_COUNT", 2);
            if (sql.contains("FROM SELLER_ORDER_ADJUSTMENT_BATCHES")) return Map.of(
                "SELLER_REPORTED_ADJUSTMENT_REFUNDS", new BigDecimal("6.00"), "REPORTED_ADJUSTMENT_REFUND_COUNT", 1);
            throw new AssertionError("Unexpected report SQL: " + sql);
        });
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of(
            "COMPONENT_TYPE", "PRODUCT_GST",
            "CONFIGURED_TAX_AMOUNT", new BigDecimal("0.00"),
            "UNASSESSED_COMPONENTS", 1)));

        Map<String,Object> result = new SellerFinancialReportService(jdbc)
            .summary(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        assertEquals(new BigDecimal("1000.00"), result.get("productGmv"));
        assertEquals(new BigDecimal("18.00"), result.get("commissionRevenueNet"));
        assertEquals(new BigDecimal("7.00"), result.get("sellerPlatformFeeCharges"));
        assertEquals(new BigDecimal("25.00"), result.get("kuRevenueRecognizedFromSellerCharges"));
        assertEquals("UNRESOLVED_PENDING_SUPPLIER_AND_TAX_CLASSIFICATION", result.get("buyerPlatformFeeRecognition"));
        assertEquals("NOT_ASSESSED_FOR_ONE_OR_MORE_ORDERS_OR_COMPONENTS", result.get("taxAssessment"));
        assertEquals(1, result.get("legacyOrdersWithoutSnapshot"));
        assertEquals(false, result.get("sellerReportedRefundsAreIndependentlyVerified"));
        assertEquals(new BigDecimal("12.00"), result.get("processedAdminRefunds"));
        assertEquals(new BigDecimal("10.00"), result.get("adminRefundProductCommissionBasis"));
        assertEquals(1, result.get("adminRefundsWithUnknownCommissionBasis"));
        assertEquals(new BigDecimal("12.00"), result.get("processedAdminRefunds"));
        assertEquals(new BigDecimal("4.00"), result.get("pendingAdminRefunds"));
        assertEquals(false, result.get("adminRefundProviderReferencesAreIndependentlyVerified"));
        assertEquals(1, result.get("processedAdminRefundsWithUnknownBasis"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void rejectsInvalidOrOverlongReportPeriodBeforeDatabaseAccess() {
        SellerFinancialReportService service = new SellerFinancialReportService(jdbc);
        assertThrows(IllegalArgumentException.class,
            () -> service.summary(LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 1)));
        assertThrows(IllegalArgumentException.class,
            () -> service.summary(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 2, 1)));
        verifyNoInteractions(jdbc);
    }
}
