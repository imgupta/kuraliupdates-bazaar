package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only projection of the immutable order financial snapshot.
 * This service never recalculates historical prices or taxes from current rules.
 */
@Service
@RequiredArgsConstructor
public class OrderFinancialReadService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Map<String, Object> buyerSummary(String orderId, String buyerUserId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT S.SNAPSHOT_ID,S.ORDER_ID,S.SNAPSHOT_VERSION,S.CURRENCY_CODE,
                   S.PRODUCT_SUBTOTAL,S.BILL_DISCOUNT_AMOUNT,S.COUPON_DISCOUNT_AMOUNT,
                   S.BUYER_DELIVERY_FEE,S.BUYER_PLATFORM_FEE,S.PRODUCT_TAX_AMOUNT,
                   S.BUYER_SERVICE_TAX_AMOUNT,S.ORDER_TOTAL,S.TAX_STATUS,S.SNAPSHOT_HASH,
                   S.CREATED_AT,O.SELLER_ID
            FROM ORDER_FINANCIAL_SNAPSHOTS S
            JOIN ORDERS O ON O.ORDER_ID=S.ORDER_ID
            WHERE S.ORDER_ID=? AND O.BUYER_USER_ID=?
            """, orderId, buyerUserId);
        if (rows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Order financial summary not found");
        return build(rows.get(0), false, null);
    }

    @Transactional(readOnly = true)
    // Seller scope is derived by the controller from the active session and repeated in every snapshot/ledger query.
    public Map<String, Object> sellerSummary(String orderId, String sellerId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT S.SNAPSHOT_ID,S.ORDER_ID,S.SNAPSHOT_VERSION,S.CURRENCY_CODE,
                   S.PRODUCT_SUBTOTAL,S.BILL_DISCOUNT_AMOUNT,S.COUPON_DISCOUNT_AMOUNT,
                   S.BUYER_DELIVERY_FEE,S.BUYER_PLATFORM_FEE,S.PRODUCT_TAX_AMOUNT,
                   S.BUYER_SERVICE_TAX_AMOUNT,S.ORDER_TOTAL,S.TAX_STATUS,S.SNAPSHOT_HASH,
                   S.CREATED_AT,S.COMMISSION_BASIS_AMOUNT,S.COMMISSION_BASIS_STATUS,
                   S.COMMISSION_PRICING_MODEL,S.COMMISSION_RATE,S.SELLER_PLATFORM_FEE_MODEL,
                   S.SELLER_PLATFORM_FEE_VALUE,S.SELLER_PLATFORM_FEE_ACTIVE
            FROM ORDER_FINANCIAL_SNAPSHOTS S
            JOIN ORDERS O ON O.ORDER_ID=S.ORDER_ID
            WHERE S.ORDER_ID=? AND O.SELLER_ID=?
            """, orderId, sellerId);
        if (rows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Order financial summary not found");
        return build(rows.get(0), true, sellerId);
    }

    private BigDecimal decimal(Object value) {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal amount) return amount;
        return new BigDecimal(value.toString());
    }

    private List<Map<String, Object>> normalizeRows(List<Map<String, Object>> rows) {
        List<Map<String, Object>> normalized = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> values = new LinkedHashMap<>();
            row.forEach((key, value) -> values.put(camelCase(key), value));
            normalized.add(values);
        }
        return normalized;
    }

    private String camelCase(String value) {
        StringBuilder result = new StringBuilder();
        boolean upperNext = false;
        for (char character : value.toLowerCase(java.util.Locale.ROOT).toCharArray()) {
            if (character == '_') {
                upperNext = true;
            } else {
                result.append(upperNext ? Character.toUpperCase(character) : character);
                upperNext = false;
            }
        }
        return result.toString();
    }

    private Map<String, Object> build(Map<String, Object> snapshot, boolean sellerView, String sellerId) {
        String orderId = String.valueOf(snapshot.get("ORDER_ID"));
        List<Map<String, Object>> components = normalizeRows(jdbc.queryForList("""
            SELECT COMPONENT_KEY,COMPONENT_TYPE,SOURCE_TYPE,SOURCE_ID,PRODUCT_ID,HSN_CODE,
                   TAX_CATEGORY_CODE,TAX_PRICE_MODE,DESCRIPTION,QUANTITY,UNIT_AMOUNT,
                   BASIS_AMOUNT,RATE,TAX_AMOUNT,AMOUNT,TAX_STATUS,TAX_RULE_ID,DISPLAY_ORDER
            FROM ORDER_FINANCIAL_COMPONENTS
            WHERE ORDER_ID=? ORDER BY DISPLAY_ORDER,COMPONENT_KEY
            """, orderId));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderId", orderId);
        result.put("snapshotId", snapshot.get("SNAPSHOT_ID"));
        result.put("snapshotVersion", snapshot.get("SNAPSHOT_VERSION"));
        result.put("currency", snapshot.get("CURRENCY_CODE"));
        result.put("productSubtotal", snapshot.get("PRODUCT_SUBTOTAL"));
        result.put("billDiscount", snapshot.get("BILL_DISCOUNT_AMOUNT"));
        result.put("couponDiscount", snapshot.get("COUPON_DISCOUNT_AMOUNT"));
        result.put("deliveryFee", snapshot.get("BUYER_DELIVERY_FEE"));
        result.put("buyerPlatformFee", snapshot.get("BUYER_PLATFORM_FEE"));
        result.put("productGst", snapshot.get("PRODUCT_TAX_AMOUNT"));
        result.put("buyerServiceGst", snapshot.get("BUYER_SERVICE_TAX_AMOUNT"));
        result.put("buyerPayable", snapshot.get("ORDER_TOTAL"));
        result.put("taxStatus", snapshot.get("TAX_STATUS"));
        result.put("snapshotHash", snapshot.get("SNAPSHOT_HASH"));
        result.put("createdAt", snapshot.get("CREATED_AT"));
        result.put("components", components);

        if (sellerView) {
            result.put("commissionBasisAmount", snapshot.get("COMMISSION_BASIS_AMOUNT"));
            result.put("commissionBasisStatus", snapshot.get("COMMISSION_BASIS_STATUS"));
            result.put("commissionPricingModel", snapshot.get("COMMISSION_PRICING_MODEL"));
            result.put("commissionRate", snapshot.get("COMMISSION_RATE"));
            result.put("sellerPlatformFeeModel", snapshot.get("SELLER_PLATFORM_FEE_MODEL"));
            result.put("sellerPlatformFeeValue", snapshot.get("SELLER_PLATFORM_FEE_VALUE"));
            result.put("sellerPlatformFeeActive", snapshot.get("SELLER_PLATFORM_FEE_ACTIVE"));
            BigDecimal sellerProductSaleValue = decimal(snapshot.get("PRODUCT_SUBTOTAL"))
                    .subtract(decimal(snapshot.get("BILL_DISCOUNT_AMOUNT")))
                    .subtract(decimal(snapshot.get("COUPON_DISCOUNT_AMOUNT"))).max(BigDecimal.ZERO);
            result.put("sellerProductSaleValue", sellerProductSaleValue);
            List<Map<String, Object>> charges = new ArrayList<>();
            charges.addAll(normalizeRows(jdbc.queryForList("""
                SELECT LEDGER_ID AS CHARGE_ID,ENTRY_TYPE AS CHARGE_TYPE,BASIS_AMOUNT,RATE,
                       AMOUNT,DESCRIPTION,CREATED_AT
                FROM SELLER_COMMISSION_LEDGER
                WHERE ORDER_ID=? AND SELLER_ID=? AND ENTRY_TYPE IN ('COMMISSION','REVERSAL')
                ORDER BY CREATED_AT,LEDGER_ID
                """, orderId, sellerId)));
            charges.addAll(normalizeRows(jdbc.queryForList("""
                SELECT CHARGE_ID,CHARGE_TYPE,BASIS_AMOUNT,
                       CASE WHEN FEE_MODEL='PERCENTAGE' THEN RATE ELSE NULL END AS RATE,
                       AMOUNT,DESCRIPTION,CREATED_AT
                FROM SELLER_ORDER_CHARGES C
                WHERE ORDER_ID=? AND SELLER_ID=?
                  AND NOT EXISTS (SELECT 1 FROM BUYER_FEE_REFUNDS R WHERE R.SNAPSHOT_ID=C.CHARGE_ID)
                ORDER BY CREATED_AT,CHARGE_ID
                """, orderId, sellerId)));
            BigDecimal sellerChargesTotal = charges.stream()
                    .map(charge -> decimal(charge.get("amount")))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            result.put("sellerCharges", charges);
            result.put("sellerChargesTotal", sellerChargesTotal.setScale(2, java.math.RoundingMode.HALF_UP));
        }
        return result;
    }
}
