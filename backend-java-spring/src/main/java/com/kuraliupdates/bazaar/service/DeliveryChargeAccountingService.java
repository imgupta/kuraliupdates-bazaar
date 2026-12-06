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

/** Appends seller delivery liabilities and configured rider payouts at OTP-verified delivery. */
@Service
@RequiredArgsConstructor
public class DeliveryChargeAccountingService {
    private final JdbcTemplate jdbc;

    @Transactional
    public BigDecimal accrueAtDelivery(List<OrderEntity> orders, String agentId, LocalDateTime occurredAt) {
        if (orders == null || orders.isEmpty()) return null;
        boolean allConfigured = orders.stream().allMatch(order ->
                ("CONFIGURED".equals(order.getDeliveryEconomicsStatus())
                    || ("NOT_APPLICABLE".equals(order.getDeliveryEconomicsStatus())
                        && order.getSellerDeliveryChargeSnapshot() != null
                        && order.getSellerDeliveryChargeSnapshot().signum() == 0))
                && order.getSellerDeliveryChargeSnapshot() != null
                && order.getKuDeliveryCommissionSnapshot() != null
                && order.getRiderPayoutAmountSnapshot() != null);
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
        if (!allConfigured) return null;
        for (OrderEntity order : orders) {
            BigDecimal payout = order.getRiderPayoutAmountSnapshot();
            if (payout == null || payout.signum() <= 0) continue;
            jdbc.update("""
                INSERT INTO DELIVERY_PAYOUT_LEDGER
                    (LEDGER_ID,AGENT_ID,ORDER_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT)
                SELECT ?,?,?, 'PAYOUT',?,?,?,?
                FROM DUAL
                WHERE NOT EXISTS (SELECT 1 FROM DELIVERY_PAYOUT_LEDGER
                                  WHERE ORDER_ID=? AND ENTRY_TYPE='PAYOUT')
                """, "dpl-" + UUID.randomUUID(), agentId, order.getOrderId(), payout,
                    order.getCheckoutGroupId() == null ? order.getOrderId() : order.getCheckoutGroupId(),
                    "Rider payout for OTP-verified delivery " + order.getOrderId(),
                    occurredAt, order.getOrderId());
        }
        String[] orderIds = orders.stream().map(OrderEntity::getOrderId).toArray(String[]::new);
        String placeholders = String.join(",", java.util.Collections.nCopies(orderIds.length, "?"));
        return jdbc.queryForObject("SELECT NVL(SUM(AMOUNT),0) FROM DELIVERY_PAYOUT_LEDGER "
                + "WHERE ENTRY_TYPE='PAYOUT' AND ORDER_ID IN (" + placeholders + ")",
                BigDecimal.class, (Object[]) orderIds);
    }
}
