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
     * Returns null when the route uses legacy/unconfigured economics, zero while any
     * route order remains undelivered, or the single route payout once every order
     * on the persisted route is delivered. The route unique key protects retries.
     */
    @Transactional
    public BigDecimal accrueRoutePayoutAtCompletion(List<OrderEntity> routeOrders, String agentId,
            String routeId, LocalDateTime occurredAt) {
        if (routeOrders == null || routeOrders.isEmpty() || routeId == null || routeId.isBlank()) return null;
        boolean allDelivered = routeOrders.stream().allMatch(order ->
                "DELIVERED".equalsIgnoreCase(order.getStatus()));
        if (!allDelivered) return BigDecimal.ZERO.setScale(2);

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
        if (payout.signum() <= 0) {
            throw new IllegalStateException("A configured completed delivery route must have a positive rider payout");
        }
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
