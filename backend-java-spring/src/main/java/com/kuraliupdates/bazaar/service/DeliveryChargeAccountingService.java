package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Appends seller delivery liabilities at delivery and one rider payout at persisted-route completion. */
@Service
@RequiredArgsConstructor
public class DeliveryChargeAccountingService {
    private final JdbcTemplate jdbc;

    @Transactional
    public void accrueSellerLiabilitiesAtDelivery(List<OrderEntity> orders, LocalDateTime occurredAt) {
        if (orders == null || orders.isEmpty()) return;
        for (OrderEntity order : orders) {
            BigDecimal charge = order.getSellerDeliveryChargeSnapshot();
            if (charge == null || charge.signum() <= 0 || order.getSeller() == null) continue;
            jdbc.update("""
                INSERT INTO SELLER_DELIVERY_CHARGE_LEDGER
                    (LEDGER_ID,SELLER_ID,ORDER_ID,ENTRY_TYPE,AMOUNT,DESCRIPTION,REFERENCE_ID,CREATED_AT)
                SELECT ?,?,?, 'DELIVERY_CHARGE',?,?,?,?
                FROM DUAL
                WHERE NOT EXISTS (SELECT 1 FROM SELLER_DELIVERY_CHARGE_LEDGER
                                  WHERE ORDER_ID=? AND ENTRY_TYPE='DELIVERY_CHARGE')
                """, "sdl-" + UUID.randomUUID(), order.getSeller().getSellerId(), order.getOrderId(),
                    charge, "Seller delivery-charge liability for delivered order " + order.getOrderId(),
                    order.getCheckoutGroupId() == null ? order.getOrderId() : order.getCheckoutGroupId(),
                    occurredAt, order.getOrderId());
        }
    }

    /**
     * Seller-caused cancellation after confirmed rider pickup is a payout-eligible
     * terminal state. The rider retains the earned payout; the seller's delivery
     * charge and KU commission are not accrued for that cancelled order.
     */
    @Transactional
    public void accrueSellerRiderPayoutLiabilityAfterSellerFault(OrderEntity order,
            List<OrderEntity> checkoutOrders, LocalDateTime occurredAt) {
        if (order == null || order.getSeller() == null) return;
        BigDecimal payout = order.getRiderPayoutAmountSnapshot();
        if (payout == null || payout.signum() <= 0) {
            // Legacy combined-checkout snapshots store the single group payout on
            // the first child. Allocate that payout against the immutable per-seller
            // delivery-charge snapshots so the seller at fault bears only its share.
            List<OrderEntity> siblings = checkoutOrders == null || checkoutOrders.isEmpty()
                    ? List.of(order) : checkoutOrders.stream()
                        .sorted(java.util.Comparator.comparing(OrderEntity::getOrderId))
                        .toList();
            BigDecimal groupPayout = siblings.stream().map(OrderEntity::getRiderPayoutSnapshot)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalSellerCharge = siblings.stream().map(OrderEntity::getSellerDeliveryChargeSnapshot)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (groupPayout.signum() > 0 && totalSellerCharge.signum() > 0) {
                BigDecimal allocated = BigDecimal.ZERO;
                for (int i = 0; i < siblings.size(); i++) {
                    OrderEntity sibling = siblings.get(i);
                    BigDecimal charge = sibling.getSellerDeliveryChargeSnapshot() == null
                            ? BigDecimal.ZERO : sibling.getSellerDeliveryChargeSnapshot();
                    BigDecimal share = i == siblings.size() - 1
                            ? groupPayout.subtract(allocated)
                            : groupPayout.multiply(charge).divide(totalSellerCharge, 2,
                                    java.math.RoundingMode.HALF_UP);
                    allocated = allocated.add(share);
                    if (order.getOrderId().equals(sibling.getOrderId())) {
                        payout = share;
                        break;
                    }
                }
            }
        }
        if (payout == null) payout = order.getRiderPayoutSnapshot();
        if (payout == null || payout.signum() <= 0) return;
        jdbc.update("""
            INSERT INTO SELLER_DELIVERY_CHARGE_LEDGER
                (LEDGER_ID,SELLER_ID,ORDER_ID,ENTRY_TYPE,AMOUNT,DESCRIPTION,REFERENCE_ID,CREATED_AT)
            SELECT ?,?,?, 'RIDER_PAYOUT_ONLY',?,?,?,?
            FROM DUAL
            WHERE NOT EXISTS (SELECT 1 FROM SELLER_DELIVERY_CHARGE_LEDGER
                              WHERE ORDER_ID=? AND ENTRY_TYPE='RIDER_PAYOUT_ONLY')
            """, "sdl-" + UUID.randomUUID(), order.getSeller().getSellerId(), order.getOrderId(),
                payout, "Seller liability for rider payout after seller-caused cancellation " + order.getOrderId(),
                order.getOrderId(), occurredAt, order.getOrderId());
    }

    /**
     * Completes a route whose final terminal event is a seller-caused cancellation.
     * Rider earnings are credited only when this call creates the unique route payout.
     * Legacy snapshots are used only when the configured economics path is unavailable.
     */
    @Transactional
    public BigDecimal accrueRoutePayoutAndCreditAgent(List<OrderEntity> routeOrders, String agentId,
            String routeId, LocalDateTime occurredAt) {
        if (routeId == null || routeId.isBlank()) return null;
        Integer existing = jdbc.queryForObject(
                "SELECT COUNT(*) FROM DELIVERY_PAYOUT_LEDGER WHERE ROUTE_ID=? AND ENTRY_TYPE='PAYOUT'",
                Integer.class, routeId);
        BigDecimal payout = accrueRoutePayoutAtCompletion(routeOrders, agentId, routeId, occurredAt);
        if (payout == null) {
            // Preserve the established legacy rider payout snapshots for routes
            // placed before delivery commission configuration was introduced.
            boolean allPayoutEligible = routeOrders != null && !routeOrders.isEmpty()
                    && routeOrders.stream().allMatch(order ->
                        "DELIVERED".equalsIgnoreCase(order.getStatus())
                        || ("CANCELLED".equalsIgnoreCase(order.getStatus())
                            && "SELLER_FAULT_CANCELLED_AFTER_PICKUP".equalsIgnoreCase(order.getFulfilmentStatus())));
            if (!allPayoutEligible) return null;
            payout = routeOrders.stream().map(OrderEntity::getRiderPayoutSnapshot)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, java.math.RoundingMode.HALF_UP);
            if (payout.signum() > 0) {
                String anchorOrderId = routeOrders.stream().map(OrderEntity::getOrderId)
                        .filter(java.util.Objects::nonNull).sorted().findFirst().orElseThrow();
                jdbc.update("""
                    INSERT INTO DELIVERY_PAYOUT_LEDGER
                        (LEDGER_ID,AGENT_ID,ORDER_ID,ROUTE_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT)
                    SELECT ?,?,?,?, 'PAYOUT',?,?,?,?
                    FROM DUAL
                    WHERE NOT EXISTS (SELECT 1 FROM DELIVERY_PAYOUT_LEDGER
                                      WHERE ROUTE_ID=? AND ENTRY_TYPE='PAYOUT')
                    """, "dpl-" + UUID.randomUUID(), agentId, anchorOrderId, routeId, payout,
                        routeId, "Legacy rider payout for seller-fault completed route " + routeId,
                        occurredAt, routeId);
            }
            payout = jdbc.queryForObject("""
                SELECT NVL(SUM(AMOUNT),0) FROM DELIVERY_PAYOUT_LEDGER
                 WHERE ROUTE_ID=? AND ENTRY_TYPE='PAYOUT'
                """, BigDecimal.class, routeId);
        }
        if (payout != null && payout.signum() > 0 && (existing == null || existing == 0)) {
            jdbc.update("""
                UPDATE DELIVERY_AGENTS
                   SET TOTAL_TRIPS=NVL(TOTAL_TRIPS,0)+1,
                       TODAY_EARNINGS=NVL(TODAY_EARNINGS,0)+?,
                       TOTAL_EARNINGS=NVL(TOTAL_EARNINGS,0)+?
                 WHERE AGENT_ID=?
                """, payout, payout, agentId);
        }
        return payout;
    }

    @Transactional
    public BigDecimal accrueRoutePayoutAtCompletion(List<OrderEntity> routeOrders, String agentId,
            String routeId, LocalDateTime occurredAt) {
        if (routeOrders == null || routeOrders.isEmpty() || routeId == null || routeId.isBlank()) return null;
        boolean allPayoutEligible = routeOrders.stream().allMatch(order ->
                "DELIVERED".equalsIgnoreCase(order.getStatus())
                || ("CANCELLED".equalsIgnoreCase(order.getStatus())
                    && "SELLER_FAULT_CANCELLED_AFTER_PICKUP".equalsIgnoreCase(order.getFulfilmentStatus())));
        if (!allPayoutEligible) return BigDecimal.ZERO.setScale(2);

        boolean allConfigured = routeOrders.stream().allMatch(order ->
                ("CONFIGURED".equals(order.getDeliveryEconomicsStatus())
                    || ("NOT_APPLICABLE".equals(order.getDeliveryEconomicsStatus())
                        && order.getSellerDeliveryChargeSnapshot() != null
                        && order.getSellerDeliveryChargeSnapshot().signum() == 0))
                && order.getSellerDeliveryChargeSnapshot() != null
                && order.getKuDeliveryCommissionSnapshot() != null
                && order.getRiderPayoutAmountSnapshot() != null);
        if (!allConfigured) return null;

        BigDecimal payout = routeOrders.stream()
                .map(OrderEntity::getRiderPayoutAmountSnapshot)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, java.math.RoundingMode.HALF_UP);
        if (payout.signum() <= 0) return BigDecimal.ZERO.setScale(2);
        String anchorOrderId = routeOrders.stream().map(OrderEntity::getOrderId)
                .filter(java.util.Objects::nonNull).sorted().findFirst()
                .orElseThrow(() -> new IllegalStateException("Persisted route has no order to anchor its payout"));
        jdbc.update("""
            INSERT INTO DELIVERY_PAYOUT_LEDGER
                (LEDGER_ID,AGENT_ID,ORDER_ID,ROUTE_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT)
            SELECT ?,?,?,?, 'PAYOUT',?,?,?,?
            FROM DUAL
            WHERE NOT EXISTS (SELECT 1 FROM DELIVERY_PAYOUT_LEDGER
                              WHERE ROUTE_ID=? AND ENTRY_TYPE='PAYOUT')
            """, "dpl-" + UUID.randomUUID(), agentId, anchorOrderId, routeId, payout,
                routeId, "Rider payout for completed persisted route " + routeId,
                occurredAt, routeId);
        return jdbc.queryForObject("""
            SELECT NVL(SUM(AMOUNT),0) FROM DELIVERY_PAYOUT_LEDGER
             WHERE ROUTE_ID=? AND ENTRY_TYPE='PAYOUT'
            """, BigDecimal.class, routeId);
    }
}
