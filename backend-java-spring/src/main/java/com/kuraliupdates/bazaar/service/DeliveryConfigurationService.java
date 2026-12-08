package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Reads operational delivery settings; order lifecycle orchestration stays in OrderService. */
@Service
@RequiredArgsConstructor
public class DeliveryConfigurationService {
    private final JdbcTemplate jdbc;

    public boolean isStorePickupEnabled() {
        Integer enabled = jdbc.queryForObject(
                "SELECT STORE_PICKUP_ENABLED FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
        return Integer.valueOf(1).equals(enabled);
    }

    /** Returns the admin-configured buyer ETA in minutes; null means no promise is configured. */
    public Integer estimatedDeliveryMins() {
        return jdbc.queryForObject(
                "SELECT ESTIMATED_DELIVERY_MINS FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
    }

    public BigDecimal nearbyRadiusKm() {
        return decimalSetting("NEARBY_RADIUS_KM", BigDecimal.valueOf(2));
    }

    public BigDecimal maxRouteKm() {
        return decimalSetting("MAX_ROUTE_KM", BigDecimal.valueOf(8));
    }

    public int maxSellersPerBatch() {
        Integer configured = jdbc.queryForObject(
                "SELECT MAX_SELLERS_PER_BATCH FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
        return configured == null ? 3 : Math.min(configured, 10);
    }

    public BigDecimal customerBaseFee() {
        return decimalSetting("CUSTOMER_BASE_FEE", BigDecimal.valueOf(35));
    }

    public BigDecimal customerPerKmFee() {
        return decimalSetting("CUSTOMER_PER_KM_FEE", BigDecimal.ZERO);
    }

    /** Null means KU delivery commission is intentionally unconfigured; never default it to zero. */
    public BigDecimal deliveryCommissionRate() {
        return jdbc.queryForObject(
                "SELECT KU_DELIVERY_COMMISSION_RATE FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1",
                BigDecimal.class);
    }

    /** Admin read model; aliases and selected fields intentionally match the existing API response. */
    @Transactional(readOnly = true)
    public Map<String, Object> getAdminConfiguration() {
        return jdbc.queryForMap("""
                SELECT NEARBY_RADIUS_KM AS "nearbyRadiusKm",
                       MAX_SELLERS_PER_BATCH AS "maxSellersPerBatch",
                       MAX_ROUTE_KM AS "maxRouteKm",
                       CUSTOMER_BASE_FEE AS "customerBaseFee",
                       CUSTOMER_PER_KM_FEE AS "customerPerKmFee",
                       RIDER_BASE_PAYOUT AS "riderBasePayout",
                       RIDER_PER_KM_PAYOUT AS "riderPerKmPayout",
                       MAX_WAIT_MINUTES AS "maxWaitMinutes",
                       BATCH_ENABLED AS "batchEnabled",
                       FLEXIBLE_FALLBACK AS "flexibleFallback",
                       STORE_PICKUP_ENABLED AS "storePickupEnabled",
                       OTP_RESEND_TIMEOUT_SECONDS AS "otpResendTimeoutSeconds",
                       ESTIMATED_DELIVERY_MINS AS "estimatedDeliveryMins",
                       MAX_ACTIVE_ORDERS AS "maxActiveOrders",
                       MAX_PICKUP_STOPS AS "maxPickupStops",
                       MAX_ROUTE_DETOUR_KM AS "maxRouteDetourKm",
                       MULTI_ORDER_BATCHING_ENABLED AS "multiOrderBatchingEnabled",
                       INDEPENDENT_CHECKOUT_BATCHING_ENABLED AS "independentCheckoutBatchingEnabled",
                       ADD_ORDERS_AFTER_ROUTE_START_ENABLED AS "addOrdersAfterRouteStartEnabled",
                       MAX_DELIVERY_WINDOW_GAP_MINS AS "maxDeliveryWindowGapMins",
                       UPDATED_AT AS "updatedAt"
                  FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID = 1
                """);
    }

    /** Validates and persists the admin configuration without changing delivery/order lifecycle semantics. */
    @Transactional
    public Map<String, Object> updateAdminConfiguration(Map<String, Object> payload) {
        BigDecimal radius = configDecimal(payload, "nearbyRadiusKm", new BigDecimal("0.5"), new BigDecimal("50"));
        BigDecimal maxSellersValue = configDecimal(payload, "maxSellersPerBatch", BigDecimal.ONE, BigDecimal.TEN);
        BigDecimal maxRoute = configDecimal(payload, "maxRouteKm", BigDecimal.ONE, new BigDecimal("100"));
        BigDecimal customerBase = configDecimal(payload, "customerBaseFee", BigDecimal.ZERO, new BigDecimal("10000"));
        BigDecimal customerPerKm = configDecimal(payload, "customerPerKmFee", BigDecimal.ZERO, new BigDecimal("1000"));
        BigDecimal riderBase = configDecimal(payload, "riderBasePayout", BigDecimal.ZERO, new BigDecimal("10000"));
        BigDecimal riderPerKm = configDecimal(payload, "riderPerKmPayout", BigDecimal.ZERO, new BigDecimal("1000"));
        BigDecimal wait = configDecimal(payload, "maxWaitMinutes", BigDecimal.ZERO, new BigDecimal("120"));
        int maxSellers = maxSellersValue.intValueExact();
        int batch = configFlag(payload, "batchEnabled");
        int fallback = configFlag(payload, "flexibleFallback");
        int pickup = configFlag(payload, "storePickupEnabled");
        int otpResendTimeout = configDecimal(payload, "otpResendTimeoutSeconds", new BigDecimal("5"), new BigDecimal("300")).intValueExact();
        int estimatedDeliveryMins = configDecimal(payload, "estimatedDeliveryMins", BigDecimal.ZERO, new BigDecimal("360")).intValueExact();
        Map<String, Object> currentRouteConfig = jdbc.queryForMap("""
                SELECT MAX_ACTIVE_ORDERS AS "maxActiveOrders",
                       MAX_PICKUP_STOPS AS "maxPickupStops",
                       MAX_ROUTE_DETOUR_KM AS "maxRouteDetourKm",
                       MULTI_ORDER_BATCHING_ENABLED AS "multiOrderBatchingEnabled",
                       INDEPENDENT_CHECKOUT_BATCHING_ENABLED AS "independentCheckoutBatchingEnabled",
                       ADD_ORDERS_AFTER_ROUTE_START_ENABLED AS "addOrdersAfterRouteStartEnabled",
                       MAX_DELIVERY_WINDOW_GAP_MINS AS "maxDeliveryWindowGapMins"
                  FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1
                """);
        int maxActiveOrders = optionalConfigDecimal(payload, currentRouteConfig, "maxActiveOrders", BigDecimal.ONE, BigDecimal.TEN).intValueExact();
        int maxPickupStops = optionalConfigDecimal(payload, currentRouteConfig, "maxPickupStops", BigDecimal.ONE, new BigDecimal("20")).intValueExact();
        BigDecimal maxRouteDetour = optionalConfigDecimal(payload, currentRouteConfig, "maxRouteDetourKm", BigDecimal.ZERO, new BigDecimal("20"));
        int multiOrderBatching = optionalConfigFlag(payload, currentRouteConfig, "multiOrderBatchingEnabled");
        int independentBatching = optionalConfigFlag(payload, currentRouteConfig, "independentCheckoutBatchingEnabled");
        int addAfterStart = optionalConfigFlag(payload, currentRouteConfig, "addOrdersAfterRouteStartEnabled");
        Object etaGapValue = payload.containsKey("maxDeliveryWindowGapMins")
                ? payload.get("maxDeliveryWindowGapMins") : currentRouteConfig.get("maxDeliveryWindowGapMins");
        Integer maxDeliveryWindowGap = null;
        if (etaGapValue instanceof Number etaGapNumber) {
            BigDecimal etaGap = new BigDecimal(etaGapNumber.toString());
            if (etaGap.signum() > 0) {
                if (etaGap.compareTo(BigDecimal.ONE) < 0 || etaGap.compareTo(new BigDecimal("240")) > 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "maxDeliveryWindowGapMins must be between 1 and 240, or 0 to leave independent batching disabled");
                }
                maxDeliveryWindowGap = etaGap.intValueExact();
            }
        } else if (etaGapValue != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "maxDeliveryWindowGapMins must be numeric or null");
        }
        jdbc.update("""
                UPDATE DELIVERY_CONFIGURATION
                   SET NEARBY_RADIUS_KM=?, MAX_SELLERS_PER_BATCH=?, MAX_ROUTE_KM=?,
                       CUSTOMER_BASE_FEE=?, CUSTOMER_PER_KM_FEE=?, RIDER_BASE_PAYOUT=?,
                       RIDER_PER_KM_PAYOUT=?, MAX_WAIT_MINUTES=?, BATCH_ENABLED=?,
                       FLEXIBLE_FALLBACK=?, STORE_PICKUP_ENABLED=?, OTP_RESEND_TIMEOUT_SECONDS=?, ESTIMATED_DELIVERY_MINS=?,
                       MAX_ACTIVE_ORDERS=?, MAX_PICKUP_STOPS=?, MAX_ROUTE_DETOUR_KM=?,
                       MULTI_ORDER_BATCHING_ENABLED=?, INDEPENDENT_CHECKOUT_BATCHING_ENABLED=?,
                       ADD_ORDERS_AFTER_ROUTE_START_ENABLED=?, MAX_DELIVERY_WINDOW_GAP_MINS=?,
                       UPDATED_AT=CURRENT_TIMESTAMP
                 WHERE CONFIG_ID=1
                """, radius, maxSellers, maxRoute, customerBase, customerPerKm, riderBase,
                riderPerKm, wait.intValueExact(), batch, fallback, pickup, otpResendTimeout,
                estimatedDeliveryMins == 0 ? null : estimatedDeliveryMins,
                maxActiveOrders, maxPickupStops, maxRouteDetour, multiOrderBatching,
                independentBatching, addAfterStart, maxDeliveryWindowGap);
        return getAdminConfiguration();
    }

    private BigDecimal configDecimal(Map<String, Object> payload, String key, BigDecimal min, BigDecimal max) {
        Object value = payload.get(key);
        if (!(value instanceof Number number)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " must be numeric");
        }
        BigDecimal parsed = new BigDecimal(number.toString());
        if (parsed.compareTo(min) < 0 || parsed.compareTo(max) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " must be between " + min + " and " + max);
        }
        return parsed;
    }

    private BigDecimal optionalConfigDecimal(Map<String, Object> payload, Map<String, Object> current,
            String key, BigDecimal min, BigDecimal max) {
        Object value = payload.containsKey(key) ? payload.get(key) : current.get(key);
        if (!(value instanceof Number number)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " must be numeric");
        }
        BigDecimal parsed = new BigDecimal(number.toString());
        if (parsed.compareTo(min) < 0 || parsed.compareTo(max) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " must be between " + min + " and " + max);
        }
        return parsed;
    }

    private int configFlag(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (!(value instanceof Boolean flag)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " must be true or false");
        }
        return flag ? 1 : 0;
    }

    private int optionalConfigFlag(Map<String, Object> payload, Map<String, Object> current, String key) {
        Object value = payload.containsKey(key) ? payload.get(key) : current.get(key);
        if (value instanceof Boolean flag) return flag ? 1 : 0;
        if (value instanceof Number number && (number.intValue() == 0 || number.intValue() == 1)) return number.intValue();
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " must be true or false");
    }

    private BigDecimal decimalSetting(String column, BigDecimal fallback) {
        // Column names are private constants at call sites; callers cannot supply SQL fragments.
        BigDecimal value = jdbc.queryForObject(
                "SELECT " + column + " FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", BigDecimal.class);
        return value == null ? fallback : value;
    }
}
