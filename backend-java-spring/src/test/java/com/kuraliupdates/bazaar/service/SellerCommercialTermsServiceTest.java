package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerCommercialTermsServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerCommercialTermsService service;

    @Test
    void persistsNormalizedTermsForAnExistingSeller() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        var result = service.updateTerms(
                "SELLER-1", " hybrid ", new BigDecimal("2.00"),
                new BigDecimal("299.00"), LocalDate.of(2026, 12, 1), "admin");

        assertEquals("HYBRID", result.get("pricingModel"));
        assertEquals(LocalDate.of(2026, 12, 1), result.get("effectiveFrom"));
        verify(jdbc).update(contains("MERGE INTO SELLER_COMMERCIAL_TERMS"), any(Object[].class));
    }

    @Test
    void rejectsInvalidPricingModelAndRatesBeforeDatabaseAccess() {
        ApiException error = assertThrows(ApiException.class, () -> service.updateTerms(
                "SELLER-1", "UNKNOWN", new BigDecimal("101"), BigDecimal.ZERO,
                null, "admin"));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(jdbc);
    }

    @Test
    void requiresPositiveSubscriptionFeeAndHybridCommission() {
        assertThrows(ApiException.class, () -> service.updateTerms(
                "SELLER-1", "SUBSCRIPTION", BigDecimal.ZERO, BigDecimal.ZERO, null, "admin"));
        assertThrows(ApiException.class, () -> service.updateTerms(
                "SELLER-1", "HYBRID", BigDecimal.ZERO, new BigDecimal("299"), null, "admin"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsUnknownSellerWithoutWritingCommercialTerms() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);

        ApiException error = assertThrows(ApiException.class, () -> service.updateTerms(
                "MISSING", "COMMISSION", new BigDecimal("2.00"), BigDecimal.ZERO, null, "admin"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
