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
 * Persists immutable checkout values, product tax metadata and effective commercial
 * terms in the same transaction as checkout. Tax-bearing values remain unconfigured.
 */
@Service
@RequiredArgsConstructor
public class OrderFinancialSnapshotService {
    private final JdbcTemplate jdbc;

    public BigDecimal buyerPlatformFee(OrderEntity order) {
        Date date = Date.valueOf(order.getPlacedAt() == null ? LocalDate.now(ZoneId.of("Asia/Kolkata")) : order.getPlacedAt().toLocalDate());
        var rules = jdbc.queryForList("SELECT FEE_MODEL,FEE_VALUE,FEE_BASIS FROM BUYER_PLATFORM_FEE_RULES WHERE ACTIVE=1 AND APPROVED=1 AND SCOPE='PLATFORM' AND EFFECTIVE_FROM<=? AND (EFFECTIVE_TO IS NULL OR EFFECTIVE_TO>=?) ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY",date,date);
        if (rules.isEmpty()) return BigDecimal.ZERO;
        var rule = rules.get(0);
        BigDecimal value = new BigDecimal(rule.get("FEE_VALUE").toString());
        if ("FIXED".equals(rule.get("FEE_MODEL"))) return value.setScale(2, java.math.RoundingMode.HALF_UP);
        BigDecimal basis = switch (String.valueOf(rule.get("FEE_BASIS"))) {
            case "PRODUCT_GROSS_VALUE" -> order.getSubtotal();
            case "PRODUCT_TAXABLE_VALUE", "CONTRACT_DEFINED" -> order.getSubtotal().subtract(order.getBillDiscountAmount() == null ? BigDecimal.ZERO : order.getBillDiscountAmount()).subtract(order.getCouponDiscountAmount() == null ? BigDecimal.ZERO : order.getCouponDiscountAmount());
            case "ORDER_PAYABLE" -> order.getTotalAmount();
            default -> throw new IllegalStateException("Unsupported percentage platform fee basis");
        };
        return basis.multiply(value).divide(BigDecimal.valueOf(100),2,java.math.RoundingMode.HALF_UP);
    }

    @Transactional
    public void capture(OrderEntity order) { capture(order, BigDecimal.ZERO); }

    @Transactional
    public void capture(OrderEntity order, BigDecimal platformFee) {
        if (order.getSeller() == null || order.getSeller().getSellerId() == null) {
            throw new IllegalArgumentException("Seller identity is required for an order financial snapshot");
        }
        var snapshot = OrderFinancialSnapshotCalculator.calculate(order, platformFee);
        String snapshotId = "OFS-" + UUID.randomUUID().toString().replace("-", "");
        Date effectiveDate = Date.valueOf(order.getPlacedAt() == null
                ? LocalDate.now(ZoneId.of("Asia/Kolkata")) : order.getPlacedAt().toLocalDate());
        String sellerId = order.getSeller().getSellerId();

        List<Map<String, Object>> commissionRows = jdbc.queryForList("""
            SELECT TERM_ID, PRICING_MODEL, COMMISSION_RATE
            FROM SELLER_COMMERCIAL_TERMS
            WHERE SELLER_ID=? AND EFFECTIVE_FROM<=?
            ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY
            """, sellerId, effectiveDate);
        Map<String, Object> commission = commissionRows.isEmpty() ? Map.of() : commissionRows.get(0);

        List<Map<String, Object>> platformFeeRows = jdbc.queryForList("""
            SELECT RULE_ID, FEE_MODEL, FEE_VALUE, ACTIVE
            FROM SELLER_PLATFORM_FEE_RULES
            WHERE SELLER_ID=? AND EFFECTIVE_FROM<=?
            ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY
            """, sellerId, effectiveDate);
        Map<String, Object> platformFee = platformFeeRows.isEmpty() ? Map.of() : platformFeeRows.get(0);

        List<Map<String, Object>> sellerTaxRows = jdbc.queryForList("""
            SELECT TAX_REGIME, GSTIN, PLACE_OF_SUPPLY, APPROVED
            FROM SELLER_BILLING_TAX_PROFILES WHERE SELLER_ID=?
            """, sellerId);
        Map<String, Object> sellerTax = sellerTaxRows.isEmpty() ? Map.of() : sellerTaxRows.get(0);

        List<Map<String, Object>> kuTaxRows = jdbc.queryForList("""
            SELECT PROFILE_ID, REGISTRATION_STATUS, GSTIN, LEGAL_ENTITY_NAME, PLACE_OF_SUPPLY, APPROVED
            FROM KU_FINANCIAL_TAX_PROFILE
            WHERE PROFILE_KEY='KU' AND EFFECTIVE_FROM<=?
              AND (EFFECTIVE_TO IS NULL OR EFFECTIVE_TO>=?)
            ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY
            """, effectiveDate, effectiveDate);
        Map<String, Object> kuTax = kuTaxRows.isEmpty() ? Map.of() : kuTaxRows.get(0);

        List<Map<String, Object>> deliveryRows = jdbc.queryForList("""
            SELECT CLASSIFICATION_ID, SUPPLIER_MODEL, APPROVED
            FROM DELIVERY_FINANCIAL_CLASSIFICATION
            WHERE CLASSIFICATION_KEY='KU_DELIVERY' AND EFFECTIVE_FROM<=?
              AND (EFFECTIVE_TO IS NULL OR EFFECTIVE_TO>=?)
            ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY
            """, effectiveDate, effectiveDate);
        Map<String, Object> delivery = deliveryRows.isEmpty() ? Map.of() : deliveryRows.get(0);

        BigDecimal commissionBasis = snapshot.productSubtotal()
                .subtract(snapshot.billDiscount()).subtract(snapshot.couponDiscount()).max(BigDecimal.ZERO);
        String deliverySupplierModel = approved(delivery.get("APPROVED"))
                ? String.valueOf(delivery.get("SUPPLIER_MODEL")) : "UNRESOLVED";
        int sellerTaxApproved = approved(sellerTax.get("APPROVED")) ? 1 : 0;
        int deliveryApproved = approved(delivery.get("APPROVED")) ? 1 : 0;
        int platformFeeActive = approved(platformFee.get("ACTIVE")) ? 1 : 0;
        BigDecimal commissionRate = (BigDecimal) commission.get("COMMISSION_RATE");
        BigDecimal platformFeeValue = (BigDecimal) platformFee.get("FEE_VALUE");
        String hash = hash(order, snapshot, commission, platformFee, commissionBasis,
                sellerTax, kuTax, delivery, deliverySupplierModel);

        jdbc.update("""
            INSERT INTO ORDER_FINANCIAL_SNAPSHOTS
              (SNAPSHOT_ID,ORDER_ID,SNAPSHOT_VERSION,CURRENCY_CODE,PRODUCT_SUBTOTAL,
               BILL_DISCOUNT_AMOUNT,COUPON_DISCOUNT_AMOUNT,BUYER_DELIVERY_FEE,
               BUYER_PLATFORM_FEE,PRODUCT_TAX_AMOUNT,BUYER_SERVICE_TAX_AMOUNT,
               KU_TAX_PROFILE_ID,KU_REGISTRATION_STATUS,KU_GSTIN,KU_LEGAL_ENTITY_NAME,
               KU_PLACE_OF_SUPPLY,KU_TAX_PROFILE_APPROVED,SELLER_TAX_REGIME,
               SELLER_GSTIN,SELLER_PLACE_OF_SUPPLY,SELLER_TAX_PROFILE_APPROVED,
               DELIVERY_SUPPLIER_MODEL,DELIVERY_CLASSIFICATION_ID,DELIVERY_CLASSIFICATION_APPROVED,
               COMMISSION_BASIS_AMOUNT,COMMISSION_BASIS_STATUS,COMMISSION_PRICING_MODEL,
               COMMISSION_RATE,COMMISSION_TERM_ID,SELLER_PLATFORM_FEE_MODEL,
               SELLER_PLATFORM_FEE_VALUE,SELLER_PLATFORM_FEE_ACTIVE,SELLER_PLATFORM_FEE_RULE_ID,
               SELLER_PLATFORM_FEE_BASIS_AMOUNT,ORDER_TOTAL,TAX_STATUS,RULE_SET_VERSION,
               SNAPSHOT_HASH,CREATED_BY,CREATED_AT)
            VALUES (?,?,1,'INR',?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'PR1',?,'SYSTEM',CURRENT_TIMESTAMP)
            """,
                snapshotId, order.getOrderId(), snapshot.productSubtotal(), snapshot.billDiscount(),
                snapshot.couponDiscount(), snapshot.buyerDeliveryFee(), snapshot.buyerPlatformFee(),
                snapshot.productTax(), snapshot.buyerServiceTax(),
                kuTax.get("PROFILE_ID"), kuTax.getOrDefault("REGISTRATION_STATUS", "UNCONFIGURED"),
                kuTax.get("GSTIN"), kuTax.get("LEGAL_ENTITY_NAME"), kuTax.get("PLACE_OF_SUPPLY"),
                kuTax.get("APPROVED"), sellerTax.get("TAX_REGIME"), sellerTax.get("GSTIN"),
                sellerTax.get("PLACE_OF_SUPPLY"), sellerTax.get("APPROVED"),
                deliverySupplierModel, delivery.get("CLASSIFICATION_ID"), deliveryApproved,
                commissionBasis, "UNCONFIGURED", commission.get("PRICING_MODEL"),
                commissionRate, commission.get("TERM_ID"), platformFee.get("FEE_MODEL"),
                platformFeeValue, platformFeeActive, platformFee.get("RULE_ID"),
                platformFeeActive == 1 ? commissionBasis : null,
                snapshot.orderTotal(), snapshot.taxStatus(), hash);

        for (var component : snapshot.components()) {
            jdbc.update("""
                INSERT INTO ORDER_FINANCIAL_COMPONENTS
                  (COMPONENT_ID,SNAPSHOT_ID,ORDER_ID,COMPONENT_KEY,COMPONENT_TYPE,SOURCE_TYPE,
                   SOURCE_ID,PRODUCT_ID,HSN_CODE,TAX_CATEGORY_CODE,TAX_PRICE_MODE,DESCRIPTION,
                   QUANTITY,UNIT_AMOUNT,BASIS_AMOUNT,TAX_AMOUNT,AMOUNT,TAX_STATUS,DISPLAY_ORDER,CREATED_AT)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,0,?,?,?,CURRENT_TIMESTAMP)
                """,
                    "OFC-" + UUID.randomUUID().toString().replace("-", ""),
                    snapshotId, order.getOrderId(), component.key(), component.type(),
                    component.sourceType(), component.sourceId(), component.productId(),
                    component.hsnCode(), component.taxCategoryCode(), component.taxPriceMode(),
                    component.description(), component.quantity(), component.unitAmount(),
                    component.basisAmount(), component.amount(), component.taxStatus(),
                    component.displayOrder());
        }
    }

    private boolean approved(Object value) {
        return value instanceof Number number && number.intValue() == 1;
    }

    private String hash(OrderEntity order, OrderFinancialSnapshotCalculator.Snapshot snapshot,
                        Map<String, Object> commission, Map<String, Object> platformFee,
                        BigDecimal commissionBasis, Map<String, Object> sellerTax,
                        Map<String, Object> kuTax, Map<String, Object> delivery, String deliverySupplierModel) {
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
                .append(sellerTax.get("TAX_REGIME")).append('|')
                .append(sellerTax.get("GSTIN")).append('|')
                .append(sellerTax.get("PLACE_OF_SUPPLY")).append('|')
                .append(sellerTax.get("APPROVED")).append('|')
                .append(kuTax.get("PROFILE_ID")).append('|')
                .append(kuTax.get("REGISTRATION_STATUS")).append('|')
                .append(kuTax.get("GSTIN")).append('|')
                .append(kuTax.get("LEGAL_ENTITY_NAME")).append('|')
                .append(kuTax.get("PLACE_OF_SUPPLY")).append('|')
                .append(kuTax.get("APPROVED")).append('|')
                .append(delivery.get("CLASSIFICATION_ID")).append('|')
                .append(delivery.get("APPROVED")).append('|')
                .append(deliverySupplierModel).append('|')
                .append(snapshot.taxStatus());
        snapshot.components().forEach(component -> canonical.append('|')
                .append(component.key()).append(':').append(component.amount().toPlainString())
                .append(':').append(component.hsnCode()).append(':').append(component.taxCategoryCode())
                .append(':').append(component.taxPriceMode()));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
