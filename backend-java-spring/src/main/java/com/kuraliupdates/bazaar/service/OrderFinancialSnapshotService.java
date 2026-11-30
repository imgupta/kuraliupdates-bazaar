package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Persists the immutable financial view of an order in the same transaction
 * as checkout. Tax-bearing values remain explicitly unconfigured until approved.
 */
@Service
@RequiredArgsConstructor
public class OrderFinancialSnapshotService {
    private final JdbcTemplate jdbc;

    @Transactional
    public void capture(OrderEntity order) {
        var snapshot = OrderFinancialSnapshotCalculator.calculate(order);
        String snapshotId = "OFS-" + UUID.randomUUID().toString().replace("-", "");
        String hash = hash(order, snapshot);

        jdbc.update("""
            INSERT INTO ORDER_FINANCIAL_SNAPSHOTS
              (SNAPSHOT_ID,ORDER_ID,SNAPSHOT_VERSION,CURRENCY_CODE,PRODUCT_SUBTOTAL,
               BILL_DISCOUNT_AMOUNT,COUPON_DISCOUNT_AMOUNT,BUYER_DELIVERY_FEE,
               BUYER_PLATFORM_FEE,PRODUCT_TAX_AMOUNT,BUYER_SERVICE_TAX_AMOUNT,
               ORDER_TOTAL,TAX_STATUS,RULE_SET_VERSION,SNAPSHOT_HASH,CREATED_BY,CREATED_AT)
            VALUES (?,?,1,'INR',?,?,?,?,?,?,?,?,?,'PR1',?,'SYSTEM',CURRENT_TIMESTAMP)
            """,
                snapshotId, order.getOrderId(), snapshot.productSubtotal(), snapshot.billDiscount(),
                snapshot.couponDiscount(), snapshot.buyerDeliveryFee(), snapshot.buyerPlatformFee(),
                snapshot.productTax(), snapshot.buyerServiceTax(), snapshot.orderTotal(),
                snapshot.taxStatus(), hash);

        for (var component : snapshot.components()) {
            jdbc.update("""
                INSERT INTO ORDER_FINANCIAL_COMPONENTS
                  (COMPONENT_ID,SNAPSHOT_ID,ORDER_ID,COMPONENT_KEY,COMPONENT_TYPE,SOURCE_TYPE,
                   SOURCE_ID,PRODUCT_ID,DESCRIPTION,QUANTITY,UNIT_AMOUNT,BASIS_AMOUNT,
                   TAX_AMOUNT,AMOUNT,TAX_STATUS,DISPLAY_ORDER,CREATED_AT)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,0,?,?,?,CURRENT_TIMESTAMP)
                """,
                    "OFC-" + UUID.randomUUID().toString().replace("-", ""),
                    snapshotId, order.getOrderId(), component.key(), component.type(),
                    component.sourceType(), component.sourceId(), component.productId(),
                    component.description(), component.quantity(), component.unitAmount(),
                    component.basisAmount(), component.amount(), component.taxStatus(),
                    component.displayOrder());
        }
    }

    private String hash(OrderEntity order, OrderFinancialSnapshotCalculator.Snapshot snapshot) {
        StringBuilder canonical = new StringBuilder()
                .append(order.getOrderId()).append('|')
                .append(snapshot.productSubtotal().toPlainString()).append('|')
                .append(snapshot.billDiscount().toPlainString()).append('|')
                .append(snapshot.couponDiscount().toPlainString()).append('|')
                .append(snapshot.buyerDeliveryFee().toPlainString()).append('|')
                .append(snapshot.orderTotal().toPlainString()).append('|')
                .append(snapshot.taxStatus());
        snapshot.components().forEach(component -> canonical.append('|')
                .append(component.key()).append(':').append(component.amount().toPlainString()));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
