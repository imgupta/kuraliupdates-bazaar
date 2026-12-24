package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderFinancialReadServiceTest {
    @Mock private JdbcTemplate jdbc;

    @Test
    void buyerSummaryIsScopedToTheAuthenticatedBuyerAndReadsPersistedSnapshot() {
        Map<String, Object> header = Map.ofEntries(
                Map.entry("SNAPSHOT_ID", "OFS-1"),
                Map.entry("ORDER_ID", "O-1"),
                Map.entry("SNAPSHOT_VERSION", 1),
                Map.entry("CURRENCY_CODE", "INR"),
                Map.entry("PRODUCT_SUBTOTAL", new BigDecimal("100.00")),
                Map.entry("BILL_DISCOUNT_AMOUNT", BigDecimal.ZERO),
                Map.entry("COUPON_DISCOUNT_AMOUNT", BigDecimal.ZERO),
                Map.entry("BUYER_DELIVERY_FEE", new BigDecimal("20.00")),
                Map.entry("BUYER_PLATFORM_FEE", BigDecimal.ZERO),
                Map.entry("PRODUCT_TAX_AMOUNT", BigDecimal.ZERO),
                Map.entry("BUYER_SERVICE_TAX_AMOUNT", BigDecimal.ZERO),
                Map.entry("ORDER_TOTAL", new BigDecimal("120.00")),
                Map.entry("TAX_STATUS", "UNCONFIGURED"),
                Map.entry("SNAPSHOT_HASH", "abc"),
                Map.entry("CREATED_AT", "2026-11-30T10:00:00"),
                Map.entry("SELLER_ID", "S-1")
        );
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("O.BUYER_USER_ID=?")) {
                assertEquals("O-1", invocation.getArgument(1));
                assertEquals("BUYER-1", invocation.getArgument(2));
                return List.of(header);
            }
            return List.of();
        });

        Map<String, Object> result = new OrderFinancialReadService(jdbc).buyerSummary("O-1", "BUYER-1");

        assertEquals("OFS-1", result.get("snapshotId"));
        assertEquals("UNCONFIGURED", result.get("taxStatus"));
        assertEquals(new BigDecimal("120.00"), result.get("buyerPayable"));
        verify(jdbc, times(2)).queryForList(anyString(), any(Object[].class));
    }

    @Test
    void sellerSummaryIsScopedToSellerAndIncludesOnlyPersistedSellerCharges() {
        Map<String,Object> header = new java.util.HashMap<>();
        header.put("SNAPSHOT_ID", "OFS-1");
        header.put("ORDER_ID", "O-1");
        header.put("SNAPSHOT_VERSION", 1);
        header.put("CURRENCY_CODE", "INR");
        header.put("PRODUCT_SUBTOTAL", new BigDecimal("100.00"));
        header.put("BILL_DISCOUNT_AMOUNT", BigDecimal.ZERO);
        header.put("COUPON_DISCOUNT_AMOUNT", BigDecimal.ZERO);
        header.put("BUYER_DELIVERY_FEE", new BigDecimal("20.00"));
        header.put("BUYER_PLATFORM_FEE", BigDecimal.ZERO);
        header.put("PRODUCT_TAX_AMOUNT", BigDecimal.ZERO);
        header.put("BUYER_SERVICE_TAX_AMOUNT", BigDecimal.ZERO);
        header.put("ORDER_TOTAL", new BigDecimal("120.00"));
        header.put("TAX_STATUS", "UNCONFIGURED");
        header.put("SNAPSHOT_HASH", "abc");
        header.put("CREATED_AT", "2026-11-30T10:00:00");
        header.put("COMMISSION_BASIS_AMOUNT", new BigDecimal("100.00"));
        header.put("COMMISSION_BASIS_STATUS", "CONFIGURED");
        header.put("COMMISSION_PRICING_MODEL", "COMMISSION");
        header.put("COMMISSION_RATE", new BigDecimal("2.00"));
        header.put("SELLER_PLATFORM_FEE_MODEL", "NONE");
        header.put("SELLER_PLATFORM_FEE_VALUE", BigDecimal.ZERO);
        header.put("SELLER_PLATFORM_FEE_ACTIVE", 0);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("O.SELLER_ID=?")) {
                assertEquals("O-1", invocation.getArgument(1));
                assertEquals("SELLER-1", invocation.getArgument(2));
                return List.of(header);
            }
            return List.of();
        });

        Map<String,Object> result = new OrderFinancialReadService(jdbc).sellerSummary("O-1", "SELLER-1");

        assertEquals(new BigDecimal("100.00"), result.get("sellerProductSaleValue"));
        assertEquals(List.of(), result.get("sellerCharges"));
        assertEquals(new BigDecimal("0.00"), result.get("sellerChargesTotal"));
        verify(jdbc, times(4)).queryForList(anyString(), any(Object[].class));
    }

    @Test
    void sellerCannotReadAnotherSellersSnapshot() {
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        assertThrows(com.kuraliupdates.bazaar.exception.ApiException.class,
                () -> new OrderFinancialReadService(jdbc).sellerSummary("O-1", "OTHER-SELLER"));
        verify(jdbc, times(1)).queryForList(anyString(), any(Object[].class));
    }

    @Test
    void buyerCannotReadAnotherUsersSnapshot() {
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        assertThrows(com.kuraliupdates.bazaar.exception.ApiException.class,
                () -> new OrderFinancialReadService(jdbc).buyerSummary("O-1", "OTHER-BUYER"));
        verify(jdbc, times(1)).queryForList(anyString(), any(Object[].class));
    }
}
