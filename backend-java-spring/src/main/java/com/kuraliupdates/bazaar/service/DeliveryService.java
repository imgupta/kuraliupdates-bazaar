package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.DeliveryAgentEntity;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
public class DeliveryService {
    private static final Set<String> VEHICLE_TYPES = Set.of("Bike", "Scooter", "Electric Bike", "Auto / Van");

    private final DeliveryAgentRepository agentRepository;
    private final OrderRepository orderRepository;
    private final JdbcTemplate jdbc;
    private final SellerCommercialLedgerService sellerCommercialLedgerService;
    private final DeliveryChargeAccountingService deliveryChargeAccountingService;
    private final AtomicInteger resendGuardCleanupCounter = new AtomicInteger();
    private final SecureRandom secureRandom = new SecureRandom();
    private final GoogleRoutesService googleRoutesService;
    @Transactional
    public DeliveryAgentEntity updateAvailability(com.kuraliupdates.bazaar.entity.UserEntity user, boolean available) {
        DeliveryAgentEntity agent = findAgentForUser(user);
        requireActive(agent);
        agent.setAvailableForJobs(available);
        return agentRepository.save(agent);
    }

    @Transactional(readOnly = true)
    // Resolve the agent profile from the authenticated account; caller-supplied agent IDs are never authority.
    public DeliveryAgentEntity currentAgent(com.kuraliupdates.bazaar.entity.UserEntity user) {
        return findAgentForUser(user);
    }

    @Transactional(readOnly = true)
    public List<OrderEntity> availableJobs(com.kuraliupdates.bazaar.entity.UserEntity user) {
        DeliveryAgentEntity agent = findAgentForUser(user);
        requireActive(agent);
        if (Boolean.FALSE.equals(agent.getAvailableForJobs())) return List.of();
        // Keep checkout readiness in one repository query. The previous
        // per-order group lookup caused repeated reads for large ready queues.
        // The query preserves standalone/single-seller jobs and withholds every
        // child of a multi-seller checkout until all children are ready,
        // unassigned and delivery-mode.
        return orderRepository.findDispatchableReadyJobs();
    }

    @Transactional(readOnly = true)
    public List<OrderEntity> assignedJobs(com.kuraliupdates.bazaar.entity.UserEntity user) {
        DeliveryAgentEntity agent = findAgentForUser(user);
        requireActive(agent);
        return orderRepository.findByDeliveryAgent_AgentId(agent.getAgentId()).stream()
                .filter(order -> "ASSIGNED_TO_DELIVERY".equalsIgnoreCase(order.getStatus())
                        || "PICKED_UP".equalsIgnoreCase(order.getStatus()))
                .filter(order -> !"STORE_PICKUP".equalsIgnoreCase(order.getFulfilmentMode()))
                .toList();
    }

    @Transactional
    public OrderEntity claim(String orderId, String agentId, com.kuraliupdates.bazaar.entity.UserEntity user) {
        DeliveryAgentEntity authenticatedAgent = findAgentForUser(user);
        requireActive(authenticatedAgent);
        requireAvailable(authenticatedAgent);
        if (!authenticatedAgent.getAgentId().equals(agentId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only claim orders for your own delivery profile");
        }
        lockAgentForClaim(authenticatedAgent);

        // Serialize competing claims so only one active agent can win a READY_FOR_PICKUP order.
        OrderEntity order = orderRepository.findLockedByOrderId(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if ("STORE_PICKUP".equalsIgnoreCase(order.getFulfilmentMode())) {
            throw new ApiException(HttpStatus.CONFLICT, "Store-pickup orders are collected by the buyer and cannot be claimed by a rider");
        }
        if (!"READY_FOR_PICKUP".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Order is not available for pickup");
        }

        assertBatchCapacity(authenticatedAgent, List.of(order));
        order.setDeliveryAgent(authenticatedAgent);
        order.setStatus("ASSIGNED_TO_DELIVERY");
        order.setCombinedDeliveryBatchId(null);
        if (order.getRiderPayoutSnapshot() == null) {
            BigDecimal base = configuredPayout("RIDER_BASE_PAYOUT", BigDecimal.valueOf(45));
            BigDecimal perKm = configuredPayout("RIDER_PER_KM_PAYOUT", BigDecimal.valueOf(22));
            BigDecimal distance = order.getDistanceKm() == null ? BigDecimal.ZERO : order.getDistanceKm();
            order.setRiderPayoutSnapshot(base.add(distance.multiply(perKm)).setScale(2, java.math.RoundingMode.HALF_UP));
            order.setRiderPayoutSnapshottedAt(LocalDateTime.now());
        }
        order.setUpdatedAt(LocalDateTime.now());
        OrderEntity saved = orderRepository.save(order);
        refreshActiveRoute(authenticatedAgent);
        return saved;
    }

    @Transactional
    public List<OrderEntity> claimCheckoutGroup(String checkoutGroupId, String agentId,
            com.kuraliupdates.bazaar.entity.UserEntity user) {
        DeliveryAgentEntity agent = findAgentForUser(user);
        requireActive(agent);
        requireAvailable(agent);
        if (!agent.getAgentId().equals(agentId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only claim jobs for your own delivery profile");
        }
        lockAgentForClaim(agent);
        Integer batchEnabled = jdbc.queryForObject(
                "SELECT BATCH_ENABLED FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
        if (!Integer.valueOf(1).equals(batchEnabled)) {
            throw new ApiException(HttpStatus.CONFLICT, "Combined delivery is currently disabled");
        }
        List<OrderEntity> orders = orderRepository.findLockedByCheckoutGroupId(checkoutGroupId);
        if (orders.size() < 2) throw new ApiException(HttpStatus.NOT_FOUND, "Combined checkout was not found");
        Integer maxSellers = jdbc.queryForObject(
                "SELECT MAX_SELLERS_PER_BATCH FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
        if (maxSellers != null && orders.size() > maxSellers) {
            throw new ApiException(HttpStatus.CONFLICT, "This checkout exceeds the configured combined-delivery seller limit");
        }
        if (orders.stream().anyMatch(o -> "STORE_PICKUP".equalsIgnoreCase(o.getFulfilmentMode()))) {
            throw new ApiException(HttpStatus.CONFLICT, "Store-pickup checkout cannot be claimed by a rider");
        }
        if (orders.stream().anyMatch(o -> !"READY_FOR_PICKUP".equals(o.getStatus()) || o.getDeliveryAgent() != null)) {
            throw new ApiException(HttpStatus.CONFLICT, "Every seller order must be ready and unassigned before a combined claim");
        }
        // Checkout persists a verified route snapshot on the first sub-order.
        // Reuse it at claim time; calculate only for legacy groups without a snapshot.
        BigDecimal routeKm = orders.stream().map(OrderEntity::getDistanceKm)
                .filter(java.util.Objects::nonNull).filter(distance -> distance.signum() > 0)
                .findFirst().orElse(null);
        if (routeKm == null) {
            routeKm = googleRoutesService.calculateCombinedRouteKm(orders);
        }
        if (routeKm == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "A verified Google Maps road route is unavailable. Claim these seller orders as separate delivery jobs.");
        }
        BigDecimal maxRouteKm = jdbc.queryForObject(
                "SELECT MAX_ROUTE_KM FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", BigDecimal.class);
        if (maxRouteKm != null && routeKm.compareTo(maxRouteKm) > 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Combined road route exceeds the configured limit. Claim these seller orders as separate delivery jobs.");
        }
        assertBatchCapacity(agent, orders);
        String sharedOtp = String.format("%04d", secureRandom.nextInt(10_000));
        LocalDateTime now = LocalDateTime.now();
        BigDecimal groupPayout = configuredPayout("RIDER_BASE_PAYOUT", BigDecimal.valueOf(45))
                .add(routeKm.multiply(configuredPayout("RIDER_PER_KM_PAYOUT", BigDecimal.valueOf(22))))
                .setScale(2, java.math.RoundingMode.HALF_UP);
        for (int i = 0; i < orders.size(); i++) {
            OrderEntity order = orders.get(i);
            order.setDeliveryAgent(agent);
            order.setStatus("ASSIGNED_TO_DELIVERY");
            order.setDeliveryOtp(sharedOtp);
            order.setCombinedDeliveryBatchId(checkoutGroupId);
            order.setDistanceKm(i == 0 ? routeKm : BigDecimal.ZERO);
            order.setRiderPayoutSnapshot(i == 0 ? groupPayout : BigDecimal.ZERO);
            order.setRiderPayoutSnapshottedAt(now);
            order.setUpdatedAt(now);
        }
        List<OrderEntity> saved = orderRepository.saveAll(orders);
        refreshActiveRoute(agent);
        return saved;
    }

    /** Confirms collection at one seller stop without completing the whole checkout. */
    @Transactional
    public OrderEntity confirmSellerPickup(String orderId, com.kuraliupdates.bazaar.entity.UserEntity user) {
        DeliveryAgentEntity agent = findAgentForUser(user);
        requireActive(agent);
        lockAgentForClaim(agent);
        OrderEntity order = orderRepository.findLockedByOrderId(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Seller order not found"));
        if (order.getDeliveryAgent() == null
                || !order.getDeliveryAgent().getAgentId().equals(agent.getAgentId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This pickup is not assigned to your delivery profile");
        }
        if (!"ASSIGNED_TO_DELIVERY".equals(order.getStatus()) && !"PICKED_UP".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "This seller order is not awaiting pickup");
        }
        order.setStatus("PICKED_UP");
        order.setFulfilmentStatus("PICKED_UP_BY_RIDER");
        order.setUpdatedAt(LocalDateTime.now());
        OrderEntity saved = orderRepository.save(order);
        refreshRouteStopForPickup(order);
        refreshActiveRoute(agent);
        return saved;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> currentRoute(com.kuraliupdates.bazaar.entity.UserEntity user) {
        DeliveryAgentEntity agent = findAgentForUser(user);
        requireActive(agent);
        List<Map<String, Object>> routes = jdbc.queryForList("""
                SELECT ROUTE_ID AS "routeId", STATUS AS "status", TOTAL_DISTANCE_KM AS "totalDistanceKm",
                       ROUTE_REVISION AS "revision", CREATED_AT AS "createdAt", STARTED_AT AS "startedAt"
                  FROM DELIVERY_ROUTES WHERE AGENT_ID=? AND STATUS IN ('OPEN','IN_PROGRESS')
                """, agent.getAgentId());
        if (routes.isEmpty()) return Map.of("active", false, "stops", List.of(), "orders", List.of());
        Map<String, Object> route = routes.get(0);
        String routeId = String.valueOf(route.get("routeId"));
        List<Map<String, Object>> stops = jdbc.queryForList("""
                SELECT STOP_ID AS "stopId", STOP_SEQUENCE AS "sequence", STOP_TYPE AS "type",
                       ORDER_ID AS "orderId", BUYER_ORDER_KEY AS "buyerOrderKey", LABEL AS "label",
                       ADDRESS AS "address", LOCALITY AS "locality", LATITUDE AS "latitude",
                       LONGITUDE AS "longitude", STATUS AS "status", COMPLETED_AT AS "completedAt"
                  FROM DELIVERY_ROUTE_STOPS WHERE ROUTE_ID=? ORDER BY STOP_SEQUENCE
                """, routeId);
        List<Map<String, Object>> orders = jdbc.queryForList("""
                SELECT o.ORDER_ID AS "orderId", r.BUYER_ORDER_KEY AS "buyerOrderKey",
                       o.STATUS AS "status", o.CHECKOUT_GROUP_ID AS "checkoutGroupId",
                       o.ESTIMATED_DELIVERY_MINS AS "estimatedDeliveryMins", o.PLACED_AT AS "placedAt"
                  FROM DELIVERY_ROUTE_ORDERS r JOIN ORDERS o ON o.ORDER_ID=r.ORDER_ID
                 WHERE r.ROUTE_ID=? ORDER BY o.PLACED_AT, o.ORDER_ID
                """, routeId);
        return Map.of("active", true, "route", route, "stops", stops, "orders", orders);
    }

    @Transactional
    public Map<String, Object> resendDeliveryOtp(String orderId, com.kuraliupdates.bazaar.entity.UserEntity user) {
        DeliveryAgentEntity authenticatedAgent = findAgentForUser(user);
        requireActive(authenticatedAgent);
        // Keep the same agent-before-order lock order used by claim, pickup and
        // delivery completion so OTP rotation cannot race route lifecycle changes.
        lockAgentForClaim(authenticatedAgent);
        OrderEntity order = orderRepository.findLockedByOrderId(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));

        if (order.getDeliveryAgent() == null
                || !order.getDeliveryAgent().getAgentId().equals(authenticatedAgent.getAgentId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This order is not assigned to your delivery profile");
        }
        if (!"ASSIGNED_TO_DELIVERY".equals(order.getStatus()) && !"PICKED_UP".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Delivery OTP can only be resent for an active delivery");
        }

        boolean combined = order.getCombinedDeliveryBatchId() != null;
        if (combined && !order.getCombinedDeliveryBatchId().equals(order.getCheckoutGroupId())) {
            throw new ApiException(HttpStatus.CONFLICT, "Combined delivery group reference is inconsistent");
        }

        List<OrderEntity> group = List.of();
        if (combined) {
            group = orderRepository.findLockedByCheckoutGroupId(order.getCheckoutGroupId());
            if (group.size() < 2 || group.stream().noneMatch(item -> orderId.equals(item.getOrderId()))) {
                throw new ApiException(HttpStatus.CONFLICT, "Combined delivery group is no longer available");
            }
            for (OrderEntity groupedOrder : group) {
                if (!order.getCombinedDeliveryBatchId().equals(groupedOrder.getCombinedDeliveryBatchId())
                        || groupedOrder.getDeliveryAgent() == null
                        || !groupedOrder.getDeliveryAgent().getAgentId().equals(authenticatedAgent.getAgentId())
                        || (!"ASSIGNED_TO_DELIVERY".equals(groupedOrder.getStatus())
                            && !"PICKED_UP".equals(groupedOrder.getStatus()))) {
                    throw new ApiException(HttpStatus.CONFLICT, "Combined delivery group is no longer consistently assigned");
                }
            }
        }

        // The database guard is shared by every application instance and uses the
        // database clock. The old ConcurrentHashMap cooldown was process-local and
        // reset on restart, so separate Render instances could resend immediately.
        String resendKey = combined
                ? "batch:" + order.getCombinedDeliveryBatchId()
                : "order:" + orderId;
        DeliveryOtpResendGuard.requireAllowed(jdbc, resendGuardCleanupCounter, resendKey);

        String newOtp = String.format("%04d", secureRandom.nextInt(10_000));
        LocalDateTime now = LocalDateTime.now();
        if (combined) {
            for (OrderEntity groupedOrder : group) {
                groupedOrder.setDeliveryOtp(newOtp);
                groupedOrder.setUpdatedAt(now);
            }
            orderRepository.saveAll(group);
        } else {
            order.setDeliveryOtp(newOtp);
            order.setUpdatedAt(now);
            orderRepository.save(order);
        }
        return Map.of("success", true, "message", "A new delivery OTP is now available in the customer app.");
    }

    @Transactional
    public Map<String, Object> verifyDeliveryOtp(String orderId, String enteredOtp, com.kuraliupdates.bazaar.entity.UserEntity user) {
        DeliveryAgentEntity authenticatedAgent = findAgentForUser(user);
        requireActive(authenticatedAgent);
        lockAgentForClaim(authenticatedAgent);
        if (enteredOtp == null || !enteredOtp.matches("\\d{4}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Delivery OTP must be 4 digits");
        }

        // Serialize verification for a given order. The lock ensures a concurrent
        // replay cannot pass the status check and credit payout a second time.
        OrderEntity order = orderRepository.findLockedForDeliveryVerification(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));

        DeliveryAgentEntity agent = order.getDeliveryAgent();
        if (agent == null) {
            throw new ApiException(HttpStatus.CONFLICT, "Order has not been assigned to a delivery partner");
        }
        if (!agent.getAgentId().equals(authenticatedAgent.getAgentId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This order is not assigned to your delivery profile");
        }
        if ("DELIVERED".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Order has already been delivered");
        }
        if (!"PICKED_UP".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Confirm collection from the seller before completing customer delivery");
        }
        if (!enteredOtp.equals(order.getDeliveryOtp())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid Delivery OTP");
        }

        List<OrderEntity> checkoutOrders = order.getCheckoutGroupId() == null
                ? List.of(order)
                : orderRepository.findLockedByCheckoutGroupId(order.getCheckoutGroupId());
        // A seller-fault cancellation after pickup must not strand the other
        // seller orders in the shared checkout. Exclude cancelled children from
        // the shared-OTP completion set while retaining them in persisted route
        // accounting so the rider payout can still settle once the route closes.
        List<OrderEntity> activeCheckoutOrders = checkoutOrders.stream()
                .filter(deliveryOrder -> !"CANCELLED".equalsIgnoreCase(deliveryOrder.getStatus()))
                .toList();
        boolean combinedClaim = checkoutOrders.size() > 1 && !activeCheckoutOrders.isEmpty()
                && activeCheckoutOrders.stream().allMatch(deliveryOrder ->
                    order.getCheckoutGroupId().equals(deliveryOrder.getCombinedDeliveryBatchId())
                    && deliveryOrder.getDeliveryAgent() != null
                    && deliveryOrder.getDeliveryAgent().getAgentId().equals(authenticatedAgent.getAgentId())
                    && enteredOtp.equals(deliveryOrder.getDeliveryOtp())
                    && "PICKED_UP".equals(deliveryOrder.getStatus()));
        if (order.getCombinedDeliveryBatchId() != null && !combinedClaim) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Collect every active seller order in this combined route before completing the customer delivery");
        }
        // Separate-job fallback remains valid: only complete the individually assigned order.
        List<OrderEntity> deliveryOrders = combinedClaim ? activeCheckoutOrders : List.of(order);
        LocalDateTime deliveredAt = LocalDateTime.now();
        for (OrderEntity deliveryOrder : deliveryOrders) {
            deliveryOrder.setStatus("DELIVERED");
            deliveryOrder.setDeliveredAt(deliveredAt);
            deliveryOrder.setPaymentStatus("COD".equalsIgnoreCase(deliveryOrder.getPaymentMethod())
                    ? "PAID" : deliveryOrder.getPaymentStatus());
            deliveryOrder.setUpdatedAt(deliveredAt);
        }
        if (combinedClaim) orderRepository.saveAll(deliveryOrders);
        else orderRepository.save(order);
        // Accrue the platform commission only after delivery and payment are both final.
        // The unique (ORDER_ID, ENTRY_TYPE) index in V54 makes this safe on retries.
        for (OrderEntity deliveryOrder : deliveryOrders) {
            sellerCommercialLedgerService.accrueCommission(deliveryOrder, deliveredAt);
        }

        // Seller delivery liabilities accrue independently at each OTP-verified checkout delivery.
        deliveryChargeAccountingService.accrueSellerLiabilitiesAtDelivery(deliveryOrders, deliveredAt);

        // Rider payout is a single accrual for the persisted route, not one payout
        // for every independent checkout attached to that route.
        String routeId = null;
        try {
            routeId = jdbc.queryForObject(
                    "SELECT ROUTE_ID FROM DELIVERY_ROUTE_ORDERS WHERE ORDER_ID=? FETCH FIRST 1 ROW ONLY",
                    String.class, orderId);
        } catch (org.springframework.dao.EmptyResultDataAccessException ignored) {
            // Legacy delivery rows may not have a persisted route projection.
        }
        List<OrderEntity> routeOrders = List.of();
        if (routeId != null) {
            List<String> routeOrderIds = jdbc.queryForList(
                    "SELECT ORDER_ID FROM DELIVERY_ROUTE_ORDERS WHERE ROUTE_ID=? ORDER BY ADDED_AT, ORDER_ID",
                    String.class, routeId);
            routeOrders = orderRepository.findAllById(routeOrderIds);
        }
        if (routeOrders.isEmpty()) routeOrders = deliveryOrders;

        BigDecimal payout = routeId == null ? null
                : deliveryChargeAccountingService.accrueRoutePayoutAndCreditAgent(
                        routeOrders, agent.getAgentId(), routeId, deliveredAt);
        boolean routeAccounting = routeId != null && payout != null;
        if (!routeAccounting) {
            // Historical deliveries without a persisted route retain the established
            // per-checkout payout fallback. Persisted routes, including legacy
            // unconfigured routes, settle once from all route orders in accounting.
            if (deliveryOrders.stream().allMatch(deliveryOrder -> deliveryOrder.getRiderPayoutSnapshot() != null)) {
                payout = deliveryOrders.stream().map(OrderEntity::getRiderPayoutSnapshot)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
            } else {
                BigDecimal distance = deliveryOrders.stream().map(OrderEntity::getDistanceKm)
                        .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
                payout = configuredPayout("RIDER_BASE_PAYOUT", BigDecimal.valueOf(45))
                        .add(distance.multiply(configuredPayout("RIDER_PER_KM_PAYOUT", BigDecimal.valueOf(22))))
                        .setScale(2, java.math.RoundingMode.HALF_UP);
                deliveryOrders.forEach(deliveryOrder -> {
                    deliveryOrder.setRiderPayoutSnapshot(BigDecimal.ZERO);
                    deliveryOrder.setRiderPayoutSnapshottedAt(deliveredAt);
                });
                deliveryOrders.get(0).setRiderPayoutSnapshot(payout);
            }
            agent.setTotalTrips(agent.getTotalTrips() + 1);
            agent.setTodayEarnings(agent.getTodayEarnings().add(payout));
            agent.setTotalEarnings(agent.getTotalEarnings().add(payout));
            agentRepository.save(agent);
        }
        // For a persisted route, the accounting service credits rider earnings
        // only when its unique route payout is first created. Zero means pending.
        jdbc.update("""
                UPDATE DELIVERY_ROUTE_STOPS SET STATUS='COMPLETED', COMPLETED_AT=CURRENT_TIMESTAMP
                 WHERE ROUTE_ID IN (SELECT ROUTE_ID FROM DELIVERY_ROUTE_ORDERS WHERE ORDER_ID=?)
                   AND STOP_TYPE='BUYER_DROPOFF' AND BUYER_ORDER_KEY=?
                """, orderId, buyerOrderKey(order));
        refreshActiveRoute(agent);

        return Map.of("success", true, "message",
                routeAccounting && payout.signum() == 0
                        ? "Delivery completed; rider payout remains pending until the persisted route is complete."
                        : "Delivery completed and rider payout accounting updated.",
                "completedOrders", deliveryOrders.size());
    }

    private void lockAgentForClaim(DeliveryAgentEntity agent) {
        // Agent-level lock serializes claims for different orders across all app instances.
        // It must be acquired before candidate-order locks to keep lock ordering consistent.
        jdbc.query("SELECT AGENT_ID FROM DELIVERY_AGENTS WHERE AGENT_ID = ? FOR UPDATE",
                (ResultSetExtractor<String>) resultSet -> {
                    if (!resultSet.next()) {
                        throw new ApiException(HttpStatus.FORBIDDEN, "Delivery profile is no longer available");
                    }
                    return resultSet.getString(1);
                }, agent.getAgentId());
    }

    private void assertBatchCapacity(DeliveryAgentEntity agent, List<OrderEntity> candidateOrders) {
        List<OrderEntity> active = orderRepository.findByDeliveryAgent_AgentId(agent.getAgentId()).stream()
                .filter(this::isActiveDeliveryOrder)
                .toList();
        Set<String> buyerOrderKeys = new java.util.HashSet<>();
        active.forEach(order -> buyerOrderKeys.add(buyerOrderKey(order)));
        candidateOrders.forEach(order -> buyerOrderKeys.add(buyerOrderKey(order)));

        Integer configuredOrders = jdbc.queryForObject(
                "SELECT MAX_ACTIVE_ORDERS FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
        Integer configuredStops = jdbc.queryForObject(
                "SELECT MAX_PICKUP_STOPS FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
        Integer batchingEnabled = jdbc.queryForObject(
                "SELECT MULTI_ORDER_BATCHING_ENABLED FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
        Integer independentEnabled = jdbc.queryForObject(
                "SELECT INDEPENDENT_CHECKOUT_BATCHING_ENABLED FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
        Integer addAfterStartEnabled = jdbc.queryForObject(
                "SELECT ADD_ORDERS_AFTER_ROUTE_START_ENABLED FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", Integer.class);
        int maxOrders = configuredOrders == null ? 3 : Math.max(1, Math.min(configuredOrders, 10));
        int maxStops = configuredStops == null ? 4 : Math.max(1, Math.min(configuredStops, 20));
        if (Integer.valueOf(0).equals(batchingEnabled)) maxOrders = 1;
        int pickupStops = active.size() + candidateOrders.size();
        Set<String> activeBuyerOrderKeys = active.stream().map(this::buyerOrderKey)
                .collect(java.util.stream.Collectors.toSet());
        boolean addsIndependentCheckout = candidateOrders.stream()
                .map(this::buyerOrderKey).anyMatch(key -> !activeBuyerOrderKeys.contains(key));
        if (!active.isEmpty() && addsIndependentCheckout && Integer.valueOf(0).equals(independentEnabled)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Combining independent buyer checkouts is disabled by Admin");
        }
        Integer startedRouteCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM DELIVERY_ROUTES WHERE AGENT_ID=? AND STATUS='IN_PROGRESS'",
                Integer.class, agent.getAgentId());
        boolean routeStarted = Integer.valueOf(1).equals(startedRouteCount)
                || active.stream().anyMatch(order ->
                        "PICKED_UP".equalsIgnoreCase(order.getStatus())
                                || "OUT_FOR_DELIVERY".equalsIgnoreCase(order.getStatus()));
        if (routeStarted && addsIndependentCheckout && Integer.valueOf(0).equals(addAfterStartEnabled)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Admin has disabled adding orders after the route has started");
        }
        if (buyerOrderKeys.size() > maxOrders) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Your active route is at capacity for buyer orders (" + maxOrders + ")");
        }
        if (pickupStops > maxStops) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Your active route exceeds the configured seller pickup stop limit (" + maxStops + ")");
        }
        if (!active.isEmpty() && addsIndependentCheckout) {
            List<OrderEntity> timeWindowOrders = new java.util.ArrayList<>(active);
            timeWindowOrders.addAll(candidateOrders);
            validateDeliveryWindow(timeWindowOrders);
            List<OrderEntity> currentRouteOrders = new java.util.ArrayList<>(active);
            List<OrderEntity> proposedRouteOrders = new java.util.ArrayList<>(active);
            proposedRouteOrders.addAll(candidateOrders);
            BigDecimal currentRouteKm = routeStarted
                    ? googleRoutesService.calculateDeliveryRouteKm(currentRouteOrders,
                            agent.getCurrentLatitude(), agent.getCurrentLongitude(), true)
                    : googleRoutesService.calculateDeliveryRouteKm(currentRouteOrders);
            BigDecimal proposedRouteKm = routeStarted
                    ? googleRoutesService.calculateDeliveryRouteKm(proposedRouteOrders,
                            agent.getCurrentLatitude(), agent.getCurrentLongitude(), true)
                    : googleRoutesService.calculateDeliveryRouteKm(proposedRouteOrders);
            if (currentRouteKm == null || proposedRouteKm == null) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "A verified road route for this multi-order delivery is unavailable. The order cannot be added safely.");
            }
            BigDecimal maxRouteKm = jdbc.queryForObject(
                    "SELECT MAX_ROUTE_KM FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", BigDecimal.class);
            BigDecimal maxDetourKm = jdbc.queryForObject(
                    "SELECT MAX_ROUTE_DETOUR_KM FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", BigDecimal.class);
            if (maxRouteKm != null && proposedRouteKm.compareTo(maxRouteKm) > 0) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Adding this order would exceed the configured total route distance");
            }
            BigDecimal addedDistance = proposedRouteKm.subtract(currentRouteKm).max(BigDecimal.ZERO);
            if (maxDetourKm != null && addedDistance.compareTo(maxDetourKm) > 0) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "This order is outside the configured additional route detour");
            }
        }
    }

    private void validateDeliveryWindow(List<OrderEntity> orders) {
        Map<String, OrderEntity> buyers = new LinkedHashMap<>();
        orders.forEach(order -> buyers.putIfAbsent(buyerOrderKey(order), order));
        List<LocalDateTime> expectedDeliveryTimes = buyers.values().stream().map(order -> {
            if (order.getPlacedAt() == null) return null;
            Integer eta = order.getEstimatedDeliveryMins();
            if (eta == null || eta <= 0) {
                Integer configuredEta = jdbc.queryForObject(
                        "SELECT ESTIMATED_DELIVERY_MINS FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1",
                        Integer.class);
                eta = configuredEta;
            }
            return eta == null || eta <= 0 ? null : order.getPlacedAt().plusMinutes(eta);
        }).toList();
        if (expectedDeliveryTimes.stream().anyMatch(java.util.Objects::isNull)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Delivery ETA is not available for every order; this route cannot be combined safely");
        }
        LocalDateTime earliest = expectedDeliveryTimes.stream().min(LocalDateTime::compareTo).orElseThrow();
        LocalDateTime latest = expectedDeliveryTimes.stream().max(LocalDateTime::compareTo).orElseThrow();
        Integer maxGap = jdbc.queryForObject(
                "SELECT MAX_DELIVERY_WINDOW_GAP_MINS FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1",
                Integer.class);
        if (maxGap == null || maxGap < 1) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Admin must configure the maximum buyer ETA gap before combining independent checkouts");
        }
        int allowedGap = Math.min(maxGap, 240);
        if (Duration.between(earliest, latest).toMinutes() > allowedGap) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "The buyer delivery ETA windows are too far apart to combine on one route");
        }
    }

    private void refreshActiveRoute(DeliveryAgentEntity agent) {
        List<OrderEntity> active = orderRepository.findByDeliveryAgent_AgentId(agent.getAgentId()).stream()
                .filter(this::isActiveDeliveryOrder)
                .filter(order -> !"STORE_PICKUP".equalsIgnoreCase(order.getFulfilmentMode()))
                .toList();
        List<Map<String, Object>> existing = jdbc.queryForList("""
                SELECT ROUTE_ID AS "routeId", STARTED_AT AS "startedAt" FROM DELIVERY_ROUTES
                 WHERE AGENT_ID=? AND STATUS IN ('OPEN','IN_PROGRESS') FOR UPDATE
                """, agent.getAgentId());
        if (active.isEmpty()) {
            if (!existing.isEmpty()) {
                jdbc.update("""
                        UPDATE DELIVERY_ROUTES SET STATUS='COMPLETED', COMPLETED_AT=CURRENT_TIMESTAMP,
                               UPDATED_AT=CURRENT_TIMESTAMP, ROUTE_REVISION=ROUTE_REVISION+1
                         WHERE ROUTE_ID=?
                        """, existing.get(0).get("routeId"));
            }
            return;
        }
        String routeId = existing.isEmpty() ? UUID.randomUUID().toString() : String.valueOf(existing.get(0).get("routeId"));
        boolean started = active.stream().anyMatch(order -> "PICKED_UP".equalsIgnoreCase(order.getStatus())
                || "OUT_FOR_DELIVERY".equalsIgnoreCase(order.getStatus()))
                || (!existing.isEmpty() && existing.get(0).get("startedAt") != null);
        BigDecimal distance = started
                ? googleRoutesService.calculateDeliveryRouteKm(active,
                        agent.getCurrentLatitude(), agent.getCurrentLongitude(), true)
                : googleRoutesService.calculateDeliveryRouteKm(active);
        if (distance == null && !existing.isEmpty()) {
            distance = jdbc.queryForObject(
                    "SELECT TOTAL_DISTANCE_KM FROM DELIVERY_ROUTES WHERE ROUTE_ID=?",
                    BigDecimal.class, routeId);
        }
        if (distance == null) {
            BigDecimal storedRouteDistance = active.stream().map(OrderEntity::getDistanceKm)
                    .filter(java.util.Objects::nonNull).filter(value -> value.signum() > 0)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (storedRouteDistance.signum() > 0) distance = storedRouteDistance;
        }
        if (distance == null && active.size() == 1) distance = active.get(0).getDistanceKm();
        if (existing.isEmpty()) {
            jdbc.update("""
                    INSERT INTO DELIVERY_ROUTES (ROUTE_ID, AGENT_ID, STATUS, TOTAL_DISTANCE_KM,
                        ROUTE_REVISION, CREATED_AT, STARTED_AT, UPDATED_AT)
                    VALUES (?, ?, ?, ?, 1, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP)
                    """, routeId, agent.getAgentId(), started ? "IN_PROGRESS" : "OPEN", distance,
                    started ? LocalDateTime.now() : null);
        } else {
            jdbc.update("""
                    UPDATE DELIVERY_ROUTES SET STATUS=?, TOTAL_DISTANCE_KM=?, ROUTE_REVISION=ROUTE_REVISION+1,
                           STARTED_AT=CASE WHEN ?=1 AND STARTED_AT IS NULL THEN CURRENT_TIMESTAMP ELSE STARTED_AT END,
                           UPDATED_AT=CURRENT_TIMESTAMP
                     WHERE ROUTE_ID=?
                    """, started ? "IN_PROGRESS" : "OPEN", distance, started ? 1 : 0, routeId);
        }
        for (OrderEntity order : active) {
            jdbc.update("""
                    MERGE INTO DELIVERY_ROUTE_ORDERS target
                    USING (SELECT ? ROUTE_ID, ? ORDER_ID, ? BUYER_ORDER_KEY FROM DUAL) source
                       ON (target.ROUTE_ID=source.ROUTE_ID AND target.ORDER_ID=source.ORDER_ID)
                     WHEN NOT MATCHED THEN INSERT (ROUTE_ID, ORDER_ID, BUYER_ORDER_KEY)
                          VALUES (source.ROUTE_ID, source.ORDER_ID, source.BUYER_ORDER_KEY)
                    """, routeId, order.getOrderId(), buyerOrderKey(order));
        }
        List<String> routeOrderIds = jdbc.queryForList(
                "SELECT ORDER_ID FROM DELIVERY_ROUTE_ORDERS WHERE ROUTE_ID=? ORDER BY ADDED_AT, ORDER_ID",
                String.class, routeId);
        List<OrderEntity> allRouteOrders = orderRepository.findAllById(routeOrderIds);
        Map<String, OrderEntity> byId = allRouteOrders.stream()
                .collect(java.util.stream.Collectors.toMap(OrderEntity::getOrderId, order -> order));
        allRouteOrders = routeOrderIds.stream().map(byId::get).filter(java.util.Objects::nonNull).toList();
        int sequence = 1;
        for (OrderEntity order : allRouteOrders) {
            boolean pickedUp = "PICKED_UP".equalsIgnoreCase(order.getStatus())
                    || "OUT_FOR_DELIVERY".equalsIgnoreCase(order.getStatus())
                    || "DELIVERED".equalsIgnoreCase(order.getStatus());
            String label = order.getSeller() == null ? "Seller pickup" : order.getSeller().getStoreName();
            String address = order.getSeller() == null ? null : order.getSeller().getAddress();
            String locality = order.getSeller() == null ? null : order.getSeller().getLocality();
            BigDecimal latitude = order.getSeller() == null ? null : order.getSeller().getLatitude();
            BigDecimal longitude = order.getSeller() == null ? null : order.getSeller().getLongitude();
            int changed = jdbc.update("""
                    UPDATE DELIVERY_ROUTE_STOPS
                       SET STOP_SEQUENCE=?, BUYER_ORDER_KEY=?, LABEL=?, ADDRESS=?, LOCALITY=?,
                           LATITUDE=?, LONGITUDE=?,
                           STATUS=CASE WHEN STATUS='COMPLETED' THEN STATUS ELSE ? END,
                           COMPLETED_AT=CASE WHEN STATUS='COMPLETED' THEN COMPLETED_AT
                                             WHEN ?='COMPLETED' THEN CURRENT_TIMESTAMP ELSE NULL END
                     WHERE ROUTE_ID=? AND STOP_TYPE='SELLER_PICKUP' AND ORDER_ID=?
                    """, sequence, buyerOrderKey(order), label, address, locality, latitude, longitude,
                    pickedUp ? "COMPLETED" : "PENDING", pickedUp ? "COMPLETED" : "PENDING", routeId, order.getOrderId());
            if (changed == 0) {
                jdbc.update("""
                        INSERT INTO DELIVERY_ROUTE_STOPS
                        (STOP_ID, ROUTE_ID, STOP_SEQUENCE, STOP_TYPE, ORDER_ID, BUYER_ORDER_KEY,
                         LABEL, ADDRESS, LOCALITY, LATITUDE, LONGITUDE, STATUS, COMPLETED_AT)
                        VALUES (?, ?, ?, 'SELLER_PICKUP', ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, UUID.randomUUID().toString(), routeId, sequence, order.getOrderId(),
                        buyerOrderKey(order), label, address, locality, latitude, longitude,
                        pickedUp ? "COMPLETED" : "PENDING", pickedUp ? LocalDateTime.now() : null);
            }
            sequence++;
        }
        Map<String, OrderEntity> buyerStops = new LinkedHashMap<>();
        allRouteOrders.forEach(order -> buyerStops.putIfAbsent(buyerOrderKey(order), order));
        for (Map.Entry<String, OrderEntity> entry : buyerStops.entrySet()) {
            OrderEntity order = entry.getValue();
            boolean delivered = allRouteOrders.stream().filter(item -> buyerOrderKey(item).equals(entry.getKey()))
                    .allMatch(item -> "DELIVERED".equalsIgnoreCase(item.getStatus()));
            String status = delivered ? "COMPLETED" : "PENDING";
            int changed = jdbc.update("""
                    UPDATE DELIVERY_ROUTE_STOPS
                       SET STOP_SEQUENCE=?, LABEL=?, ADDRESS=?, LOCALITY=?, LATITUDE=?, LONGITUDE=?,
                           STATUS=CASE WHEN STATUS='COMPLETED' THEN STATUS ELSE ? END,
                           COMPLETED_AT=CASE WHEN STATUS='COMPLETED' THEN COMPLETED_AT
                                             WHEN ?='COMPLETED' THEN CURRENT_TIMESTAMP ELSE NULL END
                     WHERE ROUTE_ID=? AND STOP_TYPE='BUYER_DROPOFF' AND ORDER_ID=?
                    """, sequence, order.getBuyerName(), order.getDeliveryAddress(), order.getDeliveryLocality(),
                    order.getDeliveryLatitude(), order.getDeliveryLongitude(), status, status, routeId, order.getOrderId());
            if (changed == 0) {
                jdbc.update("""
                        INSERT INTO DELIVERY_ROUTE_STOPS
                        (STOP_ID, ROUTE_ID, STOP_SEQUENCE, STOP_TYPE, ORDER_ID, BUYER_ORDER_KEY,
                         LABEL, ADDRESS, LOCALITY, LATITUDE, LONGITUDE, STATUS, COMPLETED_AT)
                        VALUES (?, ?, ?, 'BUYER_DROPOFF', ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, UUID.randomUUID().toString(), routeId, sequence, order.getOrderId(),
                        entry.getKey(), order.getBuyerName(), order.getDeliveryAddress(),
                        order.getDeliveryLocality(), order.getDeliveryLatitude(), order.getDeliveryLongitude(),
                        status, delivered ? LocalDateTime.now() : null);
            }
            sequence++;
        }
    }

    private void refreshRouteStopForPickup(OrderEntity order) {
        jdbc.update("""
                UPDATE DELIVERY_ROUTE_STOPS SET STATUS='COMPLETED', COMPLETED_AT=CURRENT_TIMESTAMP
                 WHERE ROUTE_ID IN (SELECT ROUTE_ID FROM DELIVERY_ROUTE_ORDERS WHERE ORDER_ID=?)
                   AND STOP_TYPE='SELLER_PICKUP' AND ORDER_ID=?
                """, order.getOrderId(), order.getOrderId());
    }

    private boolean isActiveDeliveryOrder(OrderEntity order) {
        return order != null && ("ASSIGNED_TO_DELIVERY".equalsIgnoreCase(order.getStatus())
                || "PICKED_UP".equalsIgnoreCase(order.getStatus())
                || "OUT_FOR_DELIVERY".equalsIgnoreCase(order.getStatus()));
    }

    private String buyerOrderKey(OrderEntity order) {
        return order.getCheckoutGroupId() == null || order.getCheckoutGroupId().isBlank()
                ? order.getOrderId() : order.getCheckoutGroupId();
    }

    private BigDecimal configuredPayout(String column, BigDecimal fallback) {
        BigDecimal value = jdbc.queryForObject("SELECT " + column + " FROM DELIVERY_CONFIGURATION WHERE CONFIG_ID=1", BigDecimal.class);
        return value == null ? fallback : value;
    }

    private DeliveryAgentEntity findAgentForUser(com.kuraliupdates.bazaar.entity.UserEntity user) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user is required");
        }
        String userId = user.getUserId();
        if (userId == null || userId.isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Delivery profile must be linked to a verified account before access is granted");
        }
        Optional<DeliveryAgentEntity> linked = agentRepository.findByUserId(userId);
        if (linked.isPresent()) return linked.get();

        // Backward compatibility is limited to legacy rows with no USER_ID and a
        // matching email verified by the authenticated OTP/Google account. A
        // populated link to another account is always authoritative.
        Optional<DeliveryAgentEntity> legacy = user.getEmail() == null
                ? Optional.empty()
                : agentRepository.findByEmailIgnoreCase(user.getEmail().trim())
                        .filter(profile -> profile.getUserId() == null || profile.getUserId().isBlank());
        return legacy.orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN,
                "No delivery profile is linked to this account"));
    }

    private void requireAvailable(DeliveryAgentEntity agent) {
        if (Boolean.FALSE.equals(agent.getAvailableForJobs())) {
            throw new ApiException(HttpStatus.CONFLICT, "You are offline. Switch to Online to accept new delivery jobs.");
        }
    }

    private void requireActive(DeliveryAgentEntity agent) {
        if (!"ACTIVE".equalsIgnoreCase(agent.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Delivery partner approval is required before accessing pickup jobs");
        }
    }
}
