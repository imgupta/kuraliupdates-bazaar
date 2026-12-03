package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Road distance adapter. Returns empty when Maps is not configured or any pickup location is unverified. */
@Service
public class GoogleRoutesService {
    private static final Logger log = LoggerFactory.getLogger(GoogleRoutesService.class);
    private static final java.util.concurrent.atomic.LongAdder routeAttempts = new java.util.concurrent.atomic.LongAdder();
    private static final java.util.concurrent.atomic.LongAdder routeSuccesses = new java.util.concurrent.atomic.LongAdder();
    private static final java.util.concurrent.atomic.LongAdder routeFailures = new java.util.concurrent.atomic.LongAdder();
    private final RestClient client = RestClient.builder()
            .baseUrl("https://routes.googleapis.com")
            .build();

    @Value("${google.maps.routes.api-key:${google.maps.api-key:}}")
    private String apiKey;

    public BigDecimal calculateCombinedRouteKm(List<OrderEntity> orders) {
        if (apiKey == null || apiKey.isBlank() || orders == null || orders.isEmpty()) return null;
        OrderEntity first = orders.get(0);
        if (first.getDeliveryLatitude() == null || first.getDeliveryLongitude() == null) return null;

        List<Map<String, Object>> pickups = new ArrayList<>();
        for (OrderEntity order : orders) {
            if (order.getSeller() == null
                    || !Boolean.TRUE.equals(order.getSeller().getLocationVerified())
                    || order.getSeller().getLatitude() == null
                    || order.getSeller().getLongitude() == null) return null;
            Map<String, Object> waypoint = new LinkedHashMap<>();
            waypoint.put("location", Map.of("latLng", Map.of(
                    "latitude", order.getSeller().getLatitude(),
                    "longitude", order.getSeller().getLongitude())));
            pickups.add(waypoint);
        }

        Map<String, Object> origin = waypoint(orders.get(0).getSeller().getLatitude(),
                orders.get(0).getSeller().getLongitude());
        Map<String, Object> destination = waypoint(first.getDeliveryLatitude(), first.getDeliveryLongitude());
        List<Map<String, Object>> intermediates = new ArrayList<>(pickups.subList(1, pickups.size()));
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("origin", origin);
        request.put("destination", destination);
        request.put("intermediates", intermediates);
        request.put("travelMode", "DRIVE");
        request.put("optimizeWaypointOrder", true);
        Map<?, ?> response;
        routeAttempts.increment();
        long startedAt = System.nanoTime();
        try {
            response = client.post().uri("/directions/v2:computeRoutes")
                    .header("X-Goog-Api-Key", apiKey)
                    .header("X-Goog-FieldMask", "routes.distanceMeters")
                    .body(request).retrieve().body(Map.class);
        } catch (Exception ex) {
            routeFailures.increment();
            log.warn("maps_api_usage api=routes outcome=error duration_ms={} error_type={}",
                    (System.nanoTime() - startedAt) / 1_000_000, ex.getClass().getSimpleName());
            return null;
        }
        if (response == null || !(response.get("routes") instanceof List<?> routes) || routes.isEmpty()
                || !(routes.get(0) instanceof Map<?, ?> route)
                || !(route.get("distanceMeters") instanceof Number metres)) {
            routeFailures.increment();
            log.warn("maps_api_usage api=routes outcome=empty_response duration_ms={}",
                    (System.nanoTime() - startedAt) / 1_000_000);
            return null;
        }
        routeSuccesses.increment();
        log.info("maps_api_usage api=routes outcome=success duration_ms={}",
                (System.nanoTime() - startedAt) / 1_000_000);
        return BigDecimal.valueOf(metres.longValue()).divide(BigDecimal.valueOf(1000), 2,
                java.math.RoundingMode.HALF_UP);
    }

    /**
     * Calculates one ordered multi-order route: every seller pickup first, followed by
     * each independent buyer drop-off. Missing or unverified coordinates fail closed.
     */
    public BigDecimal calculateDeliveryRouteKm(List<OrderEntity> orders) {
        return calculateDeliveryRouteKm(orders, null, null, false);
    }

    /**
     * For a route already in progress, calculate only the remaining seller pickups and
     * buyer drop-offs from the rider's latest verified GPS position. Missing GPS fails closed.
     */
    public BigDecimal calculateDeliveryRouteKm(List<OrderEntity> orders, BigDecimal riderLatitude,
            BigDecimal riderLongitude, boolean routeStarted) {
        if (apiKey == null || apiKey.isBlank() || orders == null || orders.isEmpty()) return null;
        if (routeStarted && (riderLatitude == null || riderLongitude == null)) return null;
        Map<String, OrderEntity> sellerStops = new LinkedHashMap<>();
        Map<String, OrderEntity> buyerStops = new LinkedHashMap<>();
        for (OrderEntity order : orders) {
            if (order.getDeliveryLatitude() == null || order.getDeliveryLongitude() == null) return null;
            boolean sellerPickupPending = !routeStarted
                    || "ASSIGNED_TO_DELIVERY".equalsIgnoreCase(order.getStatus());
            if (sellerPickupPending) {
                if (order.getSeller() == null
                        || !Boolean.TRUE.equals(order.getSeller().getLocationVerified())
                        || order.getSeller().getLatitude() == null
                        || order.getSeller().getLongitude() == null) return null;
                sellerStops.putIfAbsent(order.getOrderId(), order);
            }
            String buyerKey = order.getCheckoutGroupId() == null || order.getCheckoutGroupId().isBlank()
                    ? order.getOrderId() : order.getCheckoutGroupId();
            buyerStops.putIfAbsent(buyerKey, order);
        }
        List<OrderEntity> sellers = new ArrayList<>(sellerStops.values());
        List<OrderEntity> buyers = new ArrayList<>(buyerStops.values());
        if (buyers.isEmpty()) return null;

        Map<String, Object> origin;
        if (routeStarted) {
            origin = waypoint(riderLatitude, riderLongitude);
        } else {
            if (sellers.isEmpty()) return null;
            origin = waypoint(sellers.get(0).getSeller().getLatitude(),
                    sellers.get(0).getSeller().getLongitude());
        }
        OrderEntity lastBuyer = buyers.get(buyers.size() - 1);
        Map<String, Object> destination = waypoint(lastBuyer.getDeliveryLatitude(), lastBuyer.getDeliveryLongitude());
        List<Map<String, Object>> intermediates = new ArrayList<>();
        for (int i = routeStarted ? 0 : 1; i < sellers.size(); i++) {
            OrderEntity seller = sellers.get(i);
            intermediates.add(waypoint(seller.getSeller().getLatitude(), seller.getSeller().getLongitude()));
        }
        for (int i = 0; i < buyers.size() - 1; i++) {
            OrderEntity buyer = buyers.get(i);
            intermediates.add(waypoint(buyer.getDeliveryLatitude(), buyer.getDeliveryLongitude()));
        }
        // Google Routes supports at most 25 intermediate waypoints. Reject oversized
        // admin configurations instead of silently dropping required pickup/drop-off stops.
        if (intermediates.size() > 25) return null;
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("origin", origin);
        request.put("destination", destination);
        request.put("intermediates", intermediates);
        request.put("travelMode", "DRIVE");
        request.put("optimizeWaypointOrder", false);
        routeAttempts.increment();
        long startedAt = System.nanoTime();
        try {
            Map<?, ?> response = client.post().uri("/directions/v2:computeRoutes")
                    .header("X-Goog-Api-Key", apiKey)
                    .header("X-Goog-FieldMask", "routes.distanceMeters")
                    .body(request).retrieve().body(Map.class);
            if (response == null || !(response.get("routes") instanceof List<?> routes) || routes.isEmpty()
                    || !(routes.get(0) instanceof Map<?, ?> route)
                    || !(route.get("distanceMeters") instanceof Number metres)) {
                routeFailures.increment();
                log.warn("maps_api_usage api=routes outcome=empty_multi_order_response duration_ms={}",
                        (System.nanoTime() - startedAt) / 1_000_000);
                return null;
            }
            routeSuccesses.increment();
            log.info("maps_api_usage api=routes outcome=success_multi_order duration_ms={}",
                    (System.nanoTime() - startedAt) / 1_000_000);
            return BigDecimal.valueOf(metres.longValue()).divide(BigDecimal.valueOf(1000), 2,
                    java.math.RoundingMode.HALF_UP);
        } catch (Exception ex) {
            routeFailures.increment();
            log.warn("maps_api_usage api=routes outcome=multi_order_error duration_ms={} error_type={}",
                    (System.nanoTime() - startedAt) / 1_000_000, ex.getClass().getSimpleName());
            return null;
        }
    }

    /** Process-local counters; Google Cloud API Metrics remains the billing source of truth. */
    public Map<String, Long> usageSnapshot() {
        return Map.of("routesAttempts", routeAttempts.sum(), "routesSuccesses", routeSuccesses.sum(),
                "routesFailures", routeFailures.sum());
    }

    private Map<String, Object> waypoint(BigDecimal latitude, BigDecimal longitude) {
        return Map.of("location", Map.of("latLng", Map.of("latitude", latitude, "longitude", longitude)));
    }
}
