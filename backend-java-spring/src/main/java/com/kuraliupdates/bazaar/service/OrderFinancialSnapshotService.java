package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persists the immutable financial view and effective commercial terms of an order
 * in the same transaction as checkout. Tax-bearing values remain unconfigured.
 */
@Service
@RequiredArgsConstructor
public class OrderFinancialSnapshotService {
    private final JdbcTemplate jdbc;

    @Transactional
    public void capture(OrderEntity order) {
        if (order.getSeller() == null || order.getSeller().getSellerId() == null) {
            throw new IllegalArgumentException("Seller identity is required for an order financial snapshot");
        }
        var snapshot = OrderFinancialSnapshotCalculator.calculate(order);
        String snapshotId = "OFS-" + UUID.randomUUID().toString().replace("-", "");
        LocalDate placedDate = order.getPlacedAt() == null
                ? LocalDate.now(ZoneId.of("Asia/Kolkata")) : order.getPlacedAt().toLocalDate();
        Date effectiveDate = Date.valueOf(placedDate);

        List<Map<String, Object>> commissionRows = jdbc.queryForList("""
            SELECT TERM_ID, PRICING_MODEL, COMMISSION_RATE
            FROM SELLER_COMMERCIAL_TERMS
            WHERE SELLER_ID=? AND EFFECTIVE_FROM<=?
            ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY
            """, order.getSeller().getSellerId(), effectiveDate);
        Map<String, Object> commission = commissionRows.isEmpty() ? Map.of() : commissionRows.get(0);

        List<Map<String, Object>> platformFeeRows = jdbc.queryForList("""
            SELECT RULE_ID, FEE_MODEL, FEE_VALUE, ACTIVE
            FROM SELLER_PLATFORM_FEE_RULES
            WHERE SELLER_ID=? AND EFFECTIVE_FROM<=?
            ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY
            """, order.getSeller().getSellerId(), effectiveDate);
        Map<String, Object> platformFee = platformFeeRows.isEmpty() ? Map.of() : platformFeeRows.get(0);

        BigDecimal commissionBasis = snapshot.productSubtotal()
                .subtract(snapshot.billDiscount()).subtract(snapshot.couponDiscount()).max(BigDecimal.ZERO);
        String hash = hash(order, snapshot, commission, platformFee, commissionBasis);
        BigDecimal commissionRate = (BigDecimal) commission.get("COMMISSION_RATE");
        BigDecimal platformFeeValue = (BigDecimal) platformFee.get("FEE_VALUE");
        int platformFeeActive = platformFee.get("ACTIVE") instanceof Number active && active.intValue() == 1 ? 1 : 0;

        jdbc.update("""
            INSERT INTO ORDER_FINANCIAL_SNAPSHOTS
              (SNAPSHOT_ID,ORDER_ID,SNAPSHOT_VERSION,CURRENCY_CODE,PRODUCT_SUBTOTAL,
               BILL_DISCOUNT_AMOUNT,COUPON_DISCOUNT_AMOUNT,BUYER_DELIVERY_FEE,
               BUYER_PLATFORM_FEE,PRODUCT_TAX_AMOUNT,BUYER_SERVICE_TAX_AMOUNT,
               COMMISSION_BASIS_AMOUNT,COMMISSION_BASIS_STATUS,COMMISSION_PRICING_MODEL,
               COMMISSION_RATE,COMMISSION_TERM_ID,SELLER_PLATFORM_FEE_MODEL,
               SELLER_PLATFORM_FEE_VALUE,SELLER_PLATFORM_FEE_ACTIVE,SELLER_PLATFORM_FEE_RULE_ID,
               SELLER_PLATFORM_FEE_BASIS_AMOUNT,ORDER_TOTAL,TAX_STATUS,RULE_SET_VERSION,
               SNAPSHOT_HASH,CREATED_BY,CREATED_AT)
            VALUES (?,?,1,'INR',?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'PR1',?,'SYSTEM',CURRENT_TIMESTAMP)
            """,
                snapshotId, order.getOrderId(), snapshot.productSubtotal(), snapshot.billDiscount(),
                snapshot.couponDiscount(), snapshot.buyerDeliveryFee(), snapshot.buyerPlatformFee(),
                snapshot.productTax(), snapshot.buyerServiceTax(), commissionBasis, "UNCONFIGURED",
                commission.get("PRICING_MODEL"), commissionRate, commission.get("TERM_ID"),
                platformFee.get("FEE_MODEL"), platformFeeValue, platformFeeActive,
                platformFee.get("RULE_ID"), platformFeeActive == 1 ? commissionBasis : null,
                snapshot.orderTotal(), snapshot.taxStatus(), hash);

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

    private String hash(OrderEntity order, OrderFinancialSnapshotCalculator.Snapshot snapshot,
                        Map<String, Object> commission, Map<String, Object> platformFee,
                        BigDecimal commissionBasis) {
        StringBuilder canonical = new StringBuilder()
                .append(order.getOrderId()).append('|')
                .append(snapshot.productSubtotal().toPlainString()).append('|')
                .append(snapshot.billDiscount().toPlainString()).append('|')
                .append(snapshot.couponDiscount().toPlainString()).append('|')
                .append(snapshot.buyerDeliveryFee().toPlainString()).append('|')
                .append(snapshot.orderTotal().toPlainString()).append('|')
                .append(commissionBasis.toPlainString()).append('|')
                .append(commission.get("TERM_ID")).append('|')
                .append(commission.get("PRICING_MODEL")).append('|')
                .append(commission.get("COMMISSION_RATE")).append('|')
                .append(platformFee.get("RULE_ID")).append('|')
                .append(platformFee.get("FEE_MODEL")).append('|')
                .append(platformFee.get("FEE_VALUE")).append('|')
                .append(platformFee.get("ACTIVE")).append('|')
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
