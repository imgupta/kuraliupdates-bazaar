

    @Test
    void adminReadPreservesEveryExistingResponseAlias() {
        Map<String, Object> expected = Map.of(
                "nearbyRadiusKm", new BigDecimal("2"),
                "maxSellersPerBatch", 3,
                "maxRouteKm", new BigDecimal("8"),
                "customerBaseFee", new BigDecimal("35"),
                "customerPerKmFee", BigDecimal.ZERO,
                "riderBasePayout", new BigDecimal("45"),
                "riderPerKmPayout", new BigDecimal("22"),
                "maxWaitMinutes", 15,
                "batchEnabled", 1,
                "flexibleFallback", 1,
                "storePickupEnabled", 1,
                "otpResendTimeoutSeconds", 20,
                "estimatedDeliveryMins", 30,
                "maxActiveOrders", 3,
                "maxPickupStops", 4,
                "maxRouteDetourKm", new BigDecimal("2"),
                "multiOrderBatchingEnabled", 1,
                "independentCheckoutBatchingEnabled", 1,
                "addOrdersAfterRouteStartEnabled", 1,
                "maxDeliveryWindowGapMins", 60,
                "updatedAt", "timestamp");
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
        verify(jdbc).update(contains("UPDATE DELIVERY_CONFIGURATION"), (Object[]) any());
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