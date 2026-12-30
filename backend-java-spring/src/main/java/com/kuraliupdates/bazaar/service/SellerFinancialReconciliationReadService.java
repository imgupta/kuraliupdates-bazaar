package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;

/** Read-only seller/order detail queries used by the admin financial reconciliation screens. */
@Service
@RequiredArgsConstructor
public class SellerFinancialReconciliationReadService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Map<String,Object>> sellers(String normalizedSearch) {
        if (normalizedSearch == null || normalizedSearch.isEmpty()) {
            return jdbc.queryForList("""
                SELECT SELLER_ID,STORE_NAME,OWNER_NAME,EMAIL,GST_NUMBER,STATUS
                FROM SELLERS ORDER BY STORE_NAME,SELLER_ID FETCH FIRST 50 ROWS ONLY
                """);
        }
        String pattern = "%" + normalizedSearch + "%";
        return jdbc.queryForList("""
            SELECT SELLER_ID,STORE_NAME,OWNER_NAME,EMAIL,GST_NUMBER,STATUS
            FROM SELLERS
            WHERE UPPER(SELLER_ID) LIKE ? OR UPPER(STORE_NAME) LIKE ?
               OR UPPER(OWNER_NAME) LIKE ? OR UPPER(EMAIL) LIKE ?
            ORDER BY STORE_NAME,SELLER_ID
            FETCH FIRST 50 ROWS ONLY
            """, pattern, pattern, pattern, pattern);
    }


    /**
     * Returns a seller-scoped, bounded page of reconciliation orders. Query construction,
     * parameter binding and invoice-status filtering stay together in the read service.
     */
    @Transactional(readOnly = true)
    public Map<String,Object> orders(String sellerId, LocalDate from, LocalDate to,
            String orderStatus, String paymentStatus, String invoiceStatus, int page, int size) {
        StringBuilder where = new StringBuilder(
            " WHERE O.SELLER_ID=? AND O.PLACED_AT>=? AND O.PLACED_AT<?");
        List<Object> args = new ArrayList<>(List.of(sellerId, java.sql.Date.valueOf(from),
            java.sql.Date.valueOf(to.plusDays(1))));
        appendFilters(where, args, orderStatus, paymentStatus, invoiceStatus);
        Integer total = jdbc.queryForObject(
            "SELECT COUNT(*) FROM ORDERS O" + where, Integer.class, args.toArray());
        StringBuilder sql = new StringBuilder("""
            SELECT O.ORDER_ID,O.PLACED_AT,O.STATUS ORDER_STATUS,O.PAYMENT_STATUS,
                   O.SUBTOTAL LEGACY_SUBTOTAL,O.TOTAL_AMOUNT LEGACY_TOTAL,
                   F.SNAPSHOT_ID,F.SNAPSHOT_VERSION,F.CURRENCY_CODE,F.PRODUCT_SUBTOTAL,
                   F.BILL_DISCOUNT_AMOUNT,F.COUPON_DISCOUNT_AMOUNT,F.BUYER_DELIVERY_FEE,
                   F.BUYER_PLATFORM_FEE,F.PRODUCT_TAX_AMOUNT,F.BUYER_SERVICE_TAX_AMOUNT,
                   F.ORDER_TOTAL,F.TAX_STATUS,F.SNAPSHOT_HASH,F.COMMISSION_BASIS_AMOUNT,
                   F.COMMISSION_BASIS_STATUS,
                   NVL((SELECT SUM(L.AMOUNT) FROM SELLER_COMMISSION_LEDGER L
                        WHERE L.ORDER_ID=O.ORDER_ID AND L.SELLER_ID=O.SELLER_ID
                          AND L.ENTRY_TYPE IN ('COMMISSION','REVERSAL')),0) COMMISSION_NET,
                   NVL((SELECT SUM(C.AMOUNT) FROM SELLER_ORDER_CHARGES C
                        WHERE C.ORDER_ID=O.ORDER_ID AND C.SELLER_ID=O.SELLER_ID
                          AND NOT EXISTS (SELECT 1 FROM BUYER_FEE_REFUNDS R WHERE R.SNAPSHOT_ID=C.CHARGE_ID)),0) SELLER_PLATFORM_CHARGES,
                   (SELECT MAX(I.INVOICE_ID) FROM SELLER_BILLING_INVOICE_LINES IL
                    JOIN SELLER_BILLING_INVOICES I ON I.INVOICE_ID=IL.INVOICE_ID
                    WHERE IL.ORDER_ID=O.ORDER_ID AND I.SELLER_ID=O.SELLER_ID) INVOICE_ID,
                   (SELECT MAX(I.STATUS) FROM SELLER_BILLING_INVOICE_LINES IL
                    JOIN SELLER_BILLING_INVOICES I ON I.INVOICE_ID=IL.INVOICE_ID
                    WHERE IL.ORDER_ID=O.ORDER_ID AND I.SELLER_ID=O.SELLER_ID) INVOICE_STATUS
            FROM ORDERS O
            LEFT JOIN ORDER_FINANCIAL_SNAPSHOTS F ON F.ORDER_ID=O.ORDER_ID
            """);
        sql.append(where).append(" ORDER BY O.PLACED_AT DESC,O.ORDER_ID OFFSET ? ROWS FETCH NEXT ? ROWS ONLY");
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(page * size);
        pageArgs.add(size);
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("items", jdbc.queryForList(sql.toString(), pageArgs.toArray()));
        result.put("total", total == null ? 0 : total);
        result.put("page", page);
        result.put("size", size);
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String,Object> summary(String sellerId, LocalDate from, LocalDate to,
            String orderStatus, String paymentStatus, String invoiceStatus) {
        StringBuilder where = new StringBuilder(" WHERE O.SELLER_ID=? AND O.PLACED_AT>=? AND O.PLACED_AT<?");
        List<Object> args = new ArrayList<>(List.of(sellerId, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to.plusDays(1))));
        appendFilters(where, args, orderStatus, paymentStatus, invoiceStatus);
        String sql = """
            WITH COMMISSION_TOTALS AS (
              SELECT SELLER_ID,ORDER_ID,SUM(AMOUNT) COMMISSION_NET
              FROM SELLER_COMMISSION_LEDGER WHERE ENTRY_TYPE IN ('COMMISSION','REVERSAL')
              GROUP BY SELLER_ID,ORDER_ID
            ), SELLER_CHARGE_TOTALS AS (
              SELECT SELLER_ID,ORDER_ID,SUM(AMOUNT) SELLER_PLATFORM_CHARGES
              FROM SELLER_ORDER_CHARGES C
              WHERE NOT EXISTS (SELECT 1 FROM BUYER_FEE_REFUNDS R WHERE R.SNAPSHOT_ID=C.CHARGE_ID)
              GROUP BY SELLER_ID,ORDER_ID
            )
            SELECT COUNT(*) ORDER_COUNT,
                   NVL(SUM(F.PRODUCT_SUBTOTAL),0) PRODUCT_SUBTOTAL,
                   NVL(SUM(F.PRODUCT_TAX_AMOUNT),0) PRODUCT_TAX_AMOUNT,
                   NVL(SUM(F.BUYER_DELIVERY_FEE),0) BUYER_DELIVERY_FEE,
                   NVL(SUM(F.BUYER_PLATFORM_FEE),0) BUYER_PLATFORM_FEE,
                   NVL(SUM(F.BUYER_SERVICE_TAX_AMOUNT),0) BUYER_SERVICE_TAX_AMOUNT,
                   NVL(SUM(C.COMMISSION_NET),0) COMMISSION_NET,
                   NVL(SUM(SC.SELLER_PLATFORM_CHARGES),0) SELLER_PLATFORM_CHARGES,
                   NVL(SUM(CASE WHEN F.SNAPSHOT_ID IS NULL THEN 1 ELSE 0 END),0) MISSING_SNAPSHOT_COUNT,
                   NVL(SUM(CASE WHEN F.SNAPSHOT_ID IS NOT NULL AND F.TAX_STATUS<>'CONFIGURED' THEN 1 ELSE 0 END),0) TAX_REVIEW_COUNT,
                   NVL(SUM(CASE WHEN F.SNAPSHOT_ID IS NOT NULL AND F.COMMISSION_BASIS_STATUS='UNCONFIGURED' THEN 1 ELSE 0 END),0) COMMISSION_BASIS_ISSUE_COUNT,
                   NVL(SUM(CASE WHEN F.SNAPSHOT_ID IS NOT NULL AND ABS(F.ORDER_TOTAL-O.TOTAL_AMOUNT)>0.01 THEN 1 ELSE 0 END),0) ORDER_TOTAL_MISMATCH_COUNT
            FROM ORDERS O
            LEFT JOIN ORDER_FINANCIAL_SNAPSHOTS F ON F.ORDER_ID=O.ORDER_ID
            LEFT JOIN COMMISSION_TOTALS C ON C.ORDER_ID=O.ORDER_ID AND C.SELLER_ID=O.SELLER_ID
            LEFT JOIN SELLER_CHARGE_TOTALS SC ON SC.ORDER_ID=O.ORDER_ID AND SC.SELLER_ID=O.SELLER_ID
            """ + where;
        return jdbc.queryForMap(sql, args.toArray());
    }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> issues(String sellerId, LocalDate from, LocalDate to,
            String orderStatus, String paymentStatus, String invoiceStatus) {
        StringBuilder where = new StringBuilder(" WHERE O.SELLER_ID=? AND O.PLACED_AT>=? AND O.PLACED_AT<?");
        List<Object> args = new ArrayList<>(List.of(sellerId, java.sql.Date.valueOf(from), java.sql.Date.valueOf(to.plusDays(1))));
        appendFilters(where, args, orderStatus, paymentStatus, invoiceStatus);
        where.append(" AND (F.SNAPSHOT_ID IS NULL OR F.TAX_STATUS<>'CONFIGURED' OR F.COMMISSION_BASIS_STATUS='UNCONFIGURED' OR ABS(F.ORDER_TOTAL-O.TOTAL_AMOUNT)>0.01)");
        String sql = """
            SELECT O.ORDER_ID,O.PLACED_AT,O.STATUS ORDER_STATUS,F.SNAPSHOT_ID,
                   F.TAX_STATUS,F.COMMISSION_BASIS_STATUS,
                   CASE
                     WHEN F.SNAPSHOT_ID IS NULL THEN 'MISSING_FINANCIAL_SNAPSHOT'
                     WHEN F.TAX_STATUS<>'CONFIGURED' THEN 'TAX_REVIEW_REQUIRED'
                     WHEN F.COMMISSION_BASIS_STATUS='UNCONFIGURED' THEN 'COMMISSION_BASIS_UNCONFIGURED'
                     WHEN ABS(F.ORDER_TOTAL-O.TOTAL_AMOUNT)>0.01 THEN 'ORDER_TOTAL_MISMATCH'
                   END ISSUE_CODE,
                   CASE
                     WHEN F.SNAPSHOT_ID IS NULL THEN 'No immutable financial snapshot exists for this order'
                     WHEN F.TAX_STATUS<>'CONFIGURED' THEN 'Tax treatment remains unconfigured or requires review'
                     WHEN F.COMMISSION_BASIS_STATUS='UNCONFIGURED' THEN 'Commission basis is not configured for this historical order'
                     WHEN ABS(F.ORDER_TOTAL-O.TOTAL_AMOUNT)>0.01 THEN 'Snapshot order total differs from the order total'
                   END ISSUE_DESCRIPTION
            FROM ORDERS O LEFT JOIN ORDER_FINANCIAL_SNAPSHOTS F ON F.ORDER_ID=O.ORDER_ID
            """ + where + " ORDER BY O.PLACED_AT DESC,O.ORDER_ID FETCH FIRST 500 ROWS ONLY";
        return jdbc.queryForList(sql, args.toArray());
    }

    private void appendFilters(StringBuilder where, List<Object> args,
            String orderStatus, String paymentStatus, String invoiceStatus) {
        if (orderStatus != null && !orderStatus.isBlank()) {
            where.append(" AND UPPER(O.STATUS)=?");
            args.add(orderStatus.trim().toUpperCase(Locale.ROOT));
        }
        if (paymentStatus != null && !paymentStatus.isBlank()) {
            where.append(" AND UPPER(O.PAYMENT_STATUS)=?");
            args.add(paymentStatus.trim().toUpperCase(Locale.ROOT));
        }
        if (invoiceStatus != null && !invoiceStatus.isBlank()) {
            String filter = invoiceStatus.trim().toUpperCase(Locale.ROOT);
            if ("NOT_INVOICED".equals(filter)) {
                where.append(" AND NOT EXISTS (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES IL JOIN SELLER_BILLING_INVOICES I ON I.INVOICE_ID=IL.INVOICE_ID WHERE IL.ORDER_ID=O.ORDER_ID AND I.SELLER_ID=O.SELLER_ID)");
            } else if (Set.of("ISSUED","PARTIALLY_PAID","PAID","VOID").contains(filter)) {
                where.append(" AND EXISTS (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES IL JOIN SELLER_BILLING_INVOICES I ON I.INVOICE_ID=IL.INVOICE_ID WHERE IL.ORDER_ID=O.ORDER_ID AND I.SELLER_ID=O.SELLER_ID AND I.STATUS=?)");
                args.add(filter);
            } else {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported invoice status filter");
            }
        }
    }
    @Transactional(readOnly = true)
    public Map<String,Object> orderDetail(String sellerId, String orderId) {
        List<Map<String,Object>> snapshots = jdbc.queryForList("""
            SELECT F.*,O.STATUS ORDER_STATUS,O.PAYMENT_STATUS,O.PLACED_AT
            FROM ORDER_FINANCIAL_SNAPSHOTS F JOIN ORDERS O ON O.ORDER_ID=F.ORDER_ID
            WHERE O.SELLER_ID=? AND O.ORDER_ID=?
            """, sellerId, orderId);
        if (snapshots.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Order financial snapshot not found");
        }
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("snapshot", snapshots.get(0));
        result.put("components", jdbc.queryForList("""
            SELECT COMPONENT_KEY,COMPONENT_TYPE,SOURCE_TYPE,SOURCE_ID,PRODUCT_ID,DESCRIPTION,
                   BASIS_AMOUNT,RATE,TAX_AMOUNT,AMOUNT,TAX_STATUS,TAX_RULE_ID,DISPLAY_ORDER
            FROM ORDER_FINANCIAL_COMPONENTS WHERE ORDER_ID=? ORDER BY DISPLAY_ORDER,COMPONENT_KEY
            """, orderId));
        result.put("commissionLedger", jdbc.queryForList("""
            SELECT LEDGER_ID,ENTRY_TYPE,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,CREATED_AT
            FROM SELLER_COMMISSION_LEDGER WHERE SELLER_ID=? AND ORDER_ID=? ORDER BY CREATED_AT,LEDGER_ID
            """, sellerId, orderId));
        result.put("sellerCharges", jdbc.queryForList("""
            SELECT CHARGE_ID,CHARGE_TYPE,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,CREATED_AT
            FROM SELLER_ORDER_CHARGES C WHERE SELLER_ID=? AND ORDER_ID=?
              AND NOT EXISTS (SELECT 1 FROM BUYER_FEE_REFUNDS R WHERE R.SNAPSHOT_ID=C.CHARGE_ID)
            ORDER BY CREATED_AT,CHARGE_ID
            """, sellerId, orderId));
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String,Object> emailStatus(String invoiceId) {
        List<Map<String,Object>> rows = jdbc.queryForList("""
            SELECT NOTICE_ID,STATUS,ATTEMPTS,NEXT_ATTEMPT_AT,SENT_AT,LAST_ERROR,CREATED_AT
            FROM SELLER_BILLING_NOTICE_OUTBOX
            WHERE EVENT_TYPE='SELLER_INVOICE_ISSUED' AND EVENT_REFERENCE=?
            """, invoiceId);
        if (rows.isEmpty()) {
            return Map.of("invoiceId", invoiceId, "status", "NOT_QUEUED",
                "deliveryEnabled", false, "sent", false);
        }
        Map<String,Object> result = new LinkedHashMap<>(rows.get(0));
        result.put("invoiceId", invoiceId);
        result.put("deliveryEnabled", false);
        result.put("sent", "SENT".equals(String.valueOf(result.get("STATUS"))));
        result.put("notice", "No configured provider worker is present; PENDING means queued, not delivered.");
        return result;
    }
    /** Resolve the owning seller before delegating PDF rendering; missing invoices remain 404. */
    @Transactional(readOnly = true)
    public String invoiceSellerId(String invoiceId) {
        List<Map<String,Object>> rows = jdbc.queryForList(
            "SELECT SELLER_ID FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=?", invoiceId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Invoice not found");
        }
        return String.valueOf(rows.get(0).get("SELLER_ID"));
    }
}
