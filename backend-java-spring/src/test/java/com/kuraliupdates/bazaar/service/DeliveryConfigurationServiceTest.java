package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryConfigurationServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private DeliveryConfigurationService service;

    @Test
    void storePickupRequiresAnExplicitEnabledFlag() {
        when(jdbc.queryForObject(contains("STORE_PICKUP_ENABLED"), eq(Integer.class))).thenReturn(1);
        assertTrue(service.isStorePickupEnabled());
        when(jdbc.queryForObject(contains("STORE_PICKUP_ENABLED"), eq(Integer.class))).thenReturn(null);
        assertFalse(service.isStorePickupEnabled());
    }

    @Test
    void sellerBatchLimitUsesSafeDefaultAndCapsConfiguration() {
        when(jdbc.queryForObject(contains("MAX_SELLERS_PER_BATCH"), eq(Integer.class))).thenReturn(null);
        assertEquals(3, service.maxSellersPerBatch());
        when(jdbc.queryForObject(contains("MAX_SELLERS_PER_BATCH"), eq(Integer.class))).thenReturn(50);
        assertEquals(10, service.maxSellersPerBatch());
    }

    @Test
    void customerDeliveryFeesUseDocumentedDefaultsWhenUnset() {
        when(jdbc.queryForObject(contains("CUSTOMER_BASE_FEE"), eq(BigDecimal.class))).thenReturn(null);
        when(jdbc.queryForObject(contains("CUSTOMER_PER_KM_FEE"), eq(BigDecimal.class))).thenReturn(null);
        assertEquals(new BigDecimal("35"), service.customerBaseFee());
        assertEquals(BigDecimal.ZERO, service.customerPerKmFee());
    }

    @Test
    void adminReadPreservesEveryExistingResponseAlias() {
        Map<String, Object> expected = new java.util.LinkedHashMap<>();
        expected.put("nearbyRadiusKm", new BigDecimal("2"));
        expected.put("maxSellersPerBatch", 3);
        expected.put("maxRouteKm", new BigDecimal("8"));
        expected.put("customerBaseFee", new BigDecimal("35"));
        expected.put("customerPerKmFee", BigDecimal.ZERO);
        expected.put("riderBasePayout", new BigDecimal("45"));
        expected.put("riderPerKmPayout", new BigDecimal("22"));
        expected.put("maxWaitMinutes", 15);
        expected.put("batchEnabled", 1);
        expected.put("flexibleFallback", 1);
        expected.put("storePickupEnabled", 1);
        expected.put("otpResendTimeoutSeconds", 20);
        expected.put("estimatedDeliveryMins", 30);
        expected.put("maxActiveOrders", 3);
        expected.put("maxPickupStops", 4);
        expected.put("maxRouteDetourKm", new BigDecimal("2"));
        expected.put("multiOrderBatchingEnabled", 1);
        expected.put("independentCheckoutBatchingEnabled", 1);
        expected.put("addOrdersAfterRouteStartEnabled", 1);
        expected.put("maxDeliveryWindowGapMins", 60);
        expected.put("updatedAt", "timestamp");
        when(jdbc.queryForMap(contains("SELECT NEARBY_RADIUS_KM"))).thenReturn(expected);
        assertEquals(expected, service.getAdminConfiguration());
    }

    @Test
    void adminUpdatePersistsAllConfigurationFieldsAndReturnsTheReadModel() {
        Map<String, Object> current = Map.of(
                "maxActiveOrders", 3,
                "maxPickupStops", 4,
                "maxRouteDetourKm", new BigDecimal("2"),
                "multiOrderBatchingEnabled", 1,
                "independentCheckoutBatchingEnabled", 1,
                "addOrdersAfterRouteStartEnabled", 1,
                "maxDeliveryWindowGapMins", 60);
        Map<String, Object> expected = Map.of("nearbyRadiusKm", new BigDecimal("2"));
        when(jdbc.queryForMap(contains("SELECT MAX_ACTIVE_ORDERS"))).thenReturn(current);
        when(jdbc.queryForMap(contains("SELECT NEARBY_RADIUS_KM"))).thenReturn(expected);
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("nearbyRadiusKm", 2);
        payload.put("maxSellersPerBatch", 3);
        payload.put("maxRouteKm", 8);
        payload.put("customerBaseFee", 35);
        payload.put("customerPerKmFee", 5);
        payload.put("riderBasePayout", 45);
        payload.put("riderPerKmPayout", 22);
        payload.put("maxWaitMinutes", 15);
        payload.put("batchEnabled", true);
        payload.put("flexibleFallback", true);
        payload.put("storePickupEnabled", true);
        payload.put("otpResendTimeoutSeconds", 20);
        payload.put("estimatedDeliveryMins", 30);
        payload.put("maxDeliveryWindowGapMins", 60);

        assertEquals(expected, service.updateAdminConfiguration(payload));
        verify(jdbc).update(contains("UPDATE DELIVERY_CONFIGURATION"), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void adminUpdateRejectsInvalidRequiredValuesBeforeReadingOrWriting() {
        Map<String, Object> invalid = Map.of("nearbyRadiusKm", "2");
        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.updateAdminConfiguration(invalid));
        assertEquals(400, error.getStatusCode().value());
        assertEquals("nearbyRadiusKm must be numeric", error.getReason());
        verifyNoInteractions(jdbc);
    }

    @Test
    void adminUpdateRejectsInvalidOptionalRouteCapacityValuesBeforeWriting() {
        Map<String, Object> current = Map.of(
                "maxActiveOrders", 3,
                "maxPickupStops", 4,
                "maxRouteDetourKm", new BigDecimal("2"),
                "multiOrderBatchingEnabled", 1,
                "independentCheckoutBatchingEnabled", 1,
                "addOrdersAfterRouteStartEnabled", 1,
                "maxDeliveryWindowGapMins", 60);
        when(jdbc.queryForMap(contains("SELECT MAX_ACTIVE_ORDERS"))).thenReturn(current);
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("nearbyRadiusKm", 2);
        payload.put("maxSellersPerBatch", 3);
        payload.put("maxRouteKm", 8);
        payload.put("customerBaseFee", 35);
        payload.put("customerPerKmFee", 5);
        payload.put("riderBasePayout", 45);
        payload.put("riderPerKmPayout", 22);
        payload.put("maxWaitMinutes", 15);
        payload.put("batchEnabled", true);
        payload.put("flexibleFallback", true);
        payload.put("storePickupEnabled", true);
        payload.put("otpResendTimeoutSeconds", 20);
        payload.put("estimatedDeliveryMins", 30);
        payload.put("maxActiveOrders", 11);

        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.updateAdminConfiguration(payload));
        assertEquals(400, error.getStatusCode().value());
        assertEquals("maxActiveOrders must be between 1 and 10", error.getReason());
        verify(jdbc, never()).update(anyString(), (Object[]) any());
    }

    @Test
    void adminUpdateRejectsInvalidFlagsAndDeliveryWindowGap() {
        Map<String, Object> current = Map.of(
                "maxActiveOrders", 3,
                "maxPickupStops", 4,
                "maxRouteDetourKm", new BigDecimal("2"),
                "multiOrderBatchingEnabled", 1,
                "independentCheckoutBatchingEnabled", 1,
                "addOrdersAfterRouteStartEnabled", 1,
                "maxDeliveryWindowGapMins", 60);
        when(jdbc.queryForMap(contains("SELECT MAX_ACTIVE_ORDERS"))).thenReturn(current);
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("nearbyRadiusKm", 2);
        payload.put("maxSellersPerBatch", 3);
        payload.put("maxRouteKm", 8);
        payload.put("customerBaseFee", 35);
        payload.put("customerPerKmFee", 5);
        payload.put("riderBasePayout", 45);
        payload.put("riderPerKmPayout", 22);
        payload.put("maxWaitMinutes", 15);
        payload.put("batchEnabled", "true");
        payload.put("flexibleFallback", true);
        payload.put("storePickupEnabled", true);
        payload.put("otpResendTimeoutSeconds", 20);
        payload.put("estimatedDeliveryMins", 30);

        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.updateAdminConfiguration(payload));
        assertEquals("batchEnabled must be true or false", error.getReason());
        verify(jdbc, never()).update(anyString(), (Object[]) any());
    }

}