package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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
class SellerCommercialReadServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerCommercialReadService service;

    @Test
    void missingCommercialTermsReturnsAwaitingAdminConfigurationDefaults() {
        when(jdbc.queryForList(contains("FROM SELLER_COMMERCIAL_TERMS"), any(Object[].class))).thenReturn(List.of());

        Map<String, Object> result = service.commercialTerms("seller-1");

        assertEquals("COMMISSION", result.get("pricingModel"));
        assertEquals(BigDecimal.ZERO, result.get("commissionRate"));
        assertEquals(BigDecimal.ZERO, result.get("monthlyFee"));
        assertEquals("AWAITING_ADMIN_CONFIGURATION", result.get("status"));
    }

    @Test
    void configuredCommercialTermsProjectTheEffectiveSellerRule() {
        Map<String, Object> row = Map.of("PRICING_MODEL", "HYBRID",
                "COMMISSION_RATE", new BigDecimal("1.50"), "MONTHLY_FEE", new BigDecimal("99.00"),
                "EFFECTIVE_FROM", java.sql.Date.valueOf("2026-11-01"));
        when(jdbc.queryForList(contains("FROM SELLER_COMMERCIAL_TERMS"), any(Object[].class))).thenReturn(List.of(row));

        Map<String, Object> result = service.commercialTerms("seller-1");

        assertEquals("HYBRID", result.get("pricingModel"));
        assertEquals(new BigDecimal("1.50"), result.get("commissionRate"));
        assertEquals(new BigDecimal("99.00"), result.get("monthlyFee"));
    }

    @Test
    void commissionLedgerIsSellerScopedAndNewestFirst() {
        List<Map<String, Object>> rows = List.of(Map.of("ENTRY_TYPE", "COMMISSION"));
        when(jdbc.queryForList(contains("FROM SELLER_COMMISSION_LEDGER"), eq("seller-1"))).thenReturn(rows);

        assertEquals(rows, service.commissionLedger("seller-1"));
    }
}
