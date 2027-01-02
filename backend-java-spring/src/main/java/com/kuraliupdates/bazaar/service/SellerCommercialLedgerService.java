package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerCommercialLedgerService {
    private final JdbcTemplate jdbc;
    private final SellerBillingCreditNoteService creditNotes;

    /** Accrue commission exactly once for any completed, paid seller order. */
    @Transactional
    public void accrueCommission(OrderEntity order, LocalDateTime occurredAt) {
        if (order==null || order.getSeller()==null || !"PAID".equalsIgnoreCase(order.getPaymentStatus())
                || !("DELIVERED".equalsIgnoreCase(order.getStatus()) || "COMPLETED".equalsIgnoreCase(order.getStatus()))) return;
        String sellerId=order.getSeller().getSellerId();
        accruePlatformFee(order,sellerId,occurredAt);
        List<Map<String,Object>> snapshotTerms=jdbc.queryForList("""
            SELECT COMMISSION_PRICING_MODEL,COMMISSION_RATE,COMMISSION_BASIS_AMOUNT
            FROM ORDER_FINANCIAL_SNAPSHOTS WHERE ORDER_ID=?
            """,order.getOrderId());
        boolean hasFinancialSnapshot=!snapshotTerms.isEmpty();
        List<Map<String,Object>> terms;
        if(hasFinancialSnapshot) {
            Map<String,Object> snapshot=snapshotTerms.get(0);
            if(snapshot.get("COMMISSION_PRICING_MODEL")==null || snapshot.get("COMMISSION_RATE")==null) return;
            terms=List.of(Map.of("model",snapshot.get("COMMISSION_PRICING_MODEL"),
                    "rate",snapshot.get("COMMISSION_RATE")));
        } else {
            // Without a financial snapshot, resolve commission terms effective on the order date.
            terms=jdbc.query("""
                SELECT PRICING_MODEL,COMMISSION_RATE FROM SELLER_COMMERCIAL_TERMS
                WHERE SELLER_ID=? AND EFFECTIVE_FROM<=? ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY
                """,(rs,row)->Map.of("model",rs.getString("PRICING_MODEL"),
                        "rate",rs.getBigDecimal("COMMISSION_RATE")),
                    sellerId,java.sql.Date.valueOf((occurredAt==null?java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")):occurredAt.toLocalDate())));
        }
        if(terms.isEmpty()) return;
        String model=String.valueOf(terms.get(0).get("model"));
        if(!"COMMISSION".equals(model) && !"HYBRID".equals(model)) return;
        BigDecimal rate=(BigDecimal)terms.get(0).get("rate");
        BigDecimal basis;
        if(hasFinancialSnapshot) {
            basis=(BigDecimal)snapshotTerms.get(0).get("COMMISSION_BASIS_AMOUNT");
            if(basis==null) return;
        } else {
            basis=order.getSubtotal()==null?BigDecimal.ZERO:order.getSubtotal();
            if(order.getBillDiscountAmount()!=null) basis=basis.subtract(order.getBillDiscountAmount());
            if(order.getCouponDiscountAmount()!=null) basis=basis.subtract(order.getCouponDiscountAmount());
            basis=basis.max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        }
        // A seller may report an unavailable-item refund before the remaining
        // order is delivered and commission is accrued. In that case there is no
        // original commission row to reverse yet, so reduce the first accrual by
        // the already-refunded product value. If commission already exists, the
        // refund completion path appends a proportional reversal instead.
        BigDecimal unavailableItemRefunds=jdbc.queryForObject("""
            SELECT NVL((SELECT SUM(ITEM_VALUE_REMOVED) FROM SELLER_ORDER_ADJUSTMENT_BATCHES
                            WHERE ORDER_ID=? AND SELLER_ID=? AND STATUS='REFUND_REPORTED'),0)
                 + NVL((SELECT SUM(COMMISSION_REFUND_BASIS) FROM ADMIN_ORDER_REFUNDS
                        WHERE ORDER_ID=? AND STATUS='PROCESSED'),0)
            FROM DUAL
            """,BigDecimal.class,order.getOrderId(),sellerId,order.getOrderId());
        if(unavailableItemRefunds!=null && unavailableItemRefunds.signum()>0)
            basis=basis.subtract(unavailableItemRefunds).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal amount=basis.multiply(rate).divide(BigDecimal.valueOf(100),2,java.math.RoundingMode.HALF_UP);
        if(amount.signum()<=0) return;
        jdbc.update("""
            INSERT INTO SELLER_COMMISSION_LEDGER
              (LEDGER_ID,SELLER_ID,ORDER_ID,ENTRY_TYPE,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,CREATED_AT)
            SELECT ?,?,?, 'COMMISSION',?,?,?,?,?
            FROM DUAL
            WHERE NOT EXISTS (
              SELECT 1 FROM SELLER_COMMISSION_LEDGER WHERE ORDER_ID=? AND ENTRY_TYPE='COMMISSION'
            )
            ""","led-"+UUID.randomUUID(),sellerId,order.getOrderId(),basis,rate,amount,
                "Commission accrued on delivered and paid order "+order.getOrderId(),occurredAt,order.getOrderId());
    }


    /** Use the paid buyer fee for new snapshots. Existing seller charges retain their historical basis. */
    private void accruePlatformFee(OrderEntity order,String sellerId,LocalDateTime occurredAt) {
        LocalDate effectiveDate=(occurredAt==null?java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")):occurredAt.toLocalDate());
        List<Map<String,Object>> snapshotFees=jdbc.queryForList("""
            SELECT SNAPSHOT_ID,RULE_SET_VERSION,BUYER_PLATFORM_FEE,SELLER_PLATFORM_FEE_MODEL,SELLER_PLATFORM_FEE_VALUE,
                   SELLER_PLATFORM_FEE_ACTIVE,SELLER_PLATFORM_FEE_BASIS_AMOUNT
            FROM ORDER_FINANCIAL_SNAPSHOTS WHERE ORDER_ID=?
            """,order.getOrderId());
        boolean hasFinancialSnapshot=!snapshotFees.isEmpty();
        List<Map<String,Object>> rules;
        if(hasFinancialSnapshot) {
            Map<String,Object> snapshot=snapshotFees.get(0);
            if ("BUYER_FEE_V1".equals(snapshot.get("RULE_SET_VERSION"))) {
                BigDecimal fee = (BigDecimal) snapshot.get("BUYER_PLATFORM_FEE");
                if (fee == null || fee.signum() < 0) throw new IllegalStateException("Invalid buyer fee snapshot");
                if (fee.signum() > 0) accrueBuyerFee(order.getOrderId(), sellerId, occurredAt);
                return;
            }
            if(!(snapshot.get("SELLER_PLATFORM_FEE_ACTIVE") instanceof Number active) || active.intValue()!=1
                    || snapshot.get("SELLER_PLATFORM_FEE_MODEL")==null
                    || snapshot.get("SELLER_PLATFORM_FEE_VALUE")==null) return;
            rules=List.of(Map.of("model",snapshot.get("SELLER_PLATFORM_FEE_MODEL"),
                    "value",snapshot.get("SELLER_PLATFORM_FEE_VALUE"),"active",true,
                    "basis",snapshot.get("SELLER_PLATFORM_FEE_BASIS_AMOUNT")==null
                            ? BigDecimal.ZERO : snapshot.get("SELLER_PLATFORM_FEE_BASIS_AMOUNT")));
        } else {
            // Without a financial snapshot, resolve the fee rule effective on the order date.
            rules=jdbc.query("""
                SELECT FEE_MODEL,FEE_VALUE,ACTIVE FROM SELLER_PLATFORM_FEE_RULES
                WHERE SELLER_ID=? AND EFFECTIVE_FROM<=?
                ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY
                """,(rs,row)->Map.of("model",rs.getString("FEE_MODEL"),"value",rs.getBigDecimal("FEE_VALUE"),"active",rs.getInt("ACTIVE")==1),
                    sellerId,java.sql.Date.valueOf(effectiveDate));
        }
        if(rules.isEmpty() || !Boolean.TRUE.equals(rules.get(0).get("active"))) return;
        BigDecimal basis;
        if(hasFinancialSnapshot) {
            basis=(BigDecimal)rules.get(0).get("basis");
        } else {
            basis=order.getSubtotal()==null?BigDecimal.ZERO:order.getSubtotal();
            if(order.getBillDiscountAmount()!=null) basis=basis.subtract(order.getBillDiscountAmount());
            if(order.getCouponDiscountAmount()!=null) basis=basis.subtract(order.getCouponDiscountAmount());
            basis=basis.max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        }
        String model=String.valueOf(rules.get(0).get("model"));
        BigDecimal value=(BigDecimal)rules.get(0).get("value");
        if("PERCENTAGE".equals(model)) {
            BigDecimal unavailableItemRefunds=jdbc.queryForObject("""
                SELECT NVL(SUM(ITEM_VALUE_REMOVED),0)
                FROM SELLER_ORDER_ADJUSTMENT_BATCHES
                WHERE ORDER_ID=? AND SELLER_ID=? AND STATUS='REFUND_REPORTED'
                """,BigDecimal.class,order.getOrderId(),sellerId);
            if(unavailableItemRefunds!=null && unavailableItemRefunds.signum()>0)
                basis=basis.subtract(unavailableItemRefunds).max(BigDecimal.ZERO).setScale(2,java.math.RoundingMode.HALF_UP);
        }
        BigDecimal amount="FIXED".equals(model)?value.setScale(2,java.math.RoundingMode.HALF_UP)
            :basis.multiply(value).divide(BigDecimal.valueOf(100),2,java.math.RoundingMode.HALF_UP);
        if(amount.signum()<=0) return;
        jdbc.update("""
            INSERT INTO SELLER_ORDER_CHARGES
              (CHARGE_ID,SELLER_ID,ORDER_ID,CHARGE_TYPE,FEE_MODEL,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,CREATED_AT)
            SELECT ?,?,?, 'PLATFORM_FEE',?,?,?,?,?,?
            FROM DUAL
            WHERE NOT EXISTS (SELECT 1 FROM SELLER_ORDER_CHARGES WHERE ORDER_ID=? AND CHARGE_TYPE='PLATFORM_FEE')
            ""","chg-"+UUID.randomUUID(),sellerId,order.getOrderId(),model,basis,value,amount,
                "Seller platform fee ("+model+") for order "+order.getOrderId(),occurredAt,order.getOrderId());
    }

    // The seller lock serializes invoice issuance, recognition and refund decisions.
    private void lockSeller(String sellerId) {
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE", String.class, sellerId);
    }

    private void accrueBuyerFee(String orderId, String sellerId, LocalDateTime occurredAt) {
        lockSeller(sellerId);
        jdbc.update("""
            INSERT INTO SELLER_ORDER_CHARGES
              (CHARGE_ID,SELLER_ID,ORDER_ID,CHARGE_TYPE,FEE_MODEL,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,CREATED_AT)
            SELECT F.SNAPSHOT_ID,O.SELLER_ID,F.ORDER_ID,'PLATFORM_FEE','FIXED',
                   F.BUYER_PLATFORM_FEE,F.BUYER_PLATFORM_FEE,F.BUYER_PLATFORM_FEE,
                   'Buyer platform fee collected for KuraliUpdates on order ' || F.ORDER_ID,?
              FROM ORDER_FINANCIAL_SNAPSHOTS F JOIN ORDERS O ON O.ORDER_ID=F.ORDER_ID
             WHERE F.ORDER_ID=? AND O.SELLER_ID=? AND F.RULE_SET_VERSION='BUYER_FEE_V1'
               AND F.BUYER_PLATFORM_FEE>0
               AND NOT EXISTS (SELECT 1 FROM BUYER_FEE_REFUNDS R WHERE R.SNAPSHOT_ID=F.SNAPSHOT_ID)
               AND NOT EXISTS (SELECT 1 FROM SELLER_ORDER_CHARGES C WHERE C.CHARGE_ID=F.SNAPSHOT_ID)
            """, occurredAt, orderId, sellerId);
    }

    /** Only call after confirmation of a refund covering the entire payment. */
    @Transactional
    public void reverseFullBuyerFee(String orderId, String sellerId) {
        recordBuyerFeeRefund(orderId, sellerId, null);
    }

    /** Item adjustments must explicitly identify the entire fixed fee as refunded. */
    @Transactional
    public void reverseBuyerFee(String orderId, String sellerId, BigDecimal refundedFee) {
        if (refundedFee == null || refundedFee.signum() <= 0)
            throw new IllegalArgumentException("Expected a positive buyer fee refund");
        recordBuyerFeeRefund(orderId, sellerId, refundedFee);
    }

    private void recordBuyerFeeRefund(String orderId, String sellerId, BigDecimal expected) {
        lockSeller(sellerId);
        var rows = jdbc.queryForList("""
            SELECT F.SNAPSHOT_ID,F.BUYER_PLATFORM_FEE,R.SNAPSHOT_ID AS REFUNDED_ID,L.INVOICE_ID
              FROM ORDER_FINANCIAL_SNAPSHOTS F JOIN ORDERS O ON O.ORDER_ID=F.ORDER_ID
              LEFT JOIN BUYER_FEE_REFUNDS R ON R.SNAPSHOT_ID=F.SNAPSHOT_ID
              LEFT JOIN SELLER_BILLING_INVOICE_LINES L ON L.SOURCE_ID=F.SNAPSHOT_ID AND L.SOURCE_TYPE='PLATFORM_FEE'
             WHERE F.ORDER_ID=? AND O.SELLER_ID=? AND F.RULE_SET_VERSION='BUYER_FEE_V1'
               AND F.BUYER_PLATFORM_FEE>0
            """, orderId, sellerId);
        if (rows.isEmpty() && expected == null) return;
        if (rows.size() != 1) throw new IllegalStateException("Missing buyer fee snapshot for adjustment");
        var row = rows.getFirst();
        BigDecimal fee = ((BigDecimal) row.get("BUYER_PLATFORM_FEE")).setScale(2, java.math.RoundingMode.UNNECESSARY);
        if (expected != null && expected.compareTo(fee) != 0)
            throw new IllegalStateException("Refunded fee differs from order snapshot");
        if (row.get("REFUNDED_ID") != null) return;
        String snapshotId = (String) row.get("SNAPSHOT_ID");
        String creditId = null;
        if (row.get("INVOICE_ID") instanceof String invoiceId) {
            var credit = creditNotes.issue(invoiceId, fee, "Buyer fee refunded for order " + orderId,
                    "BUYER_FEE_REFUND:" + snapshotId, "SYSTEM");
            creditId = java.util.Objects.requireNonNull((String) credit.get("creditNoteId"));
        }
        jdbc.update("INSERT INTO BUYER_FEE_REFUNDS (SNAPSHOT_ID,CREDIT_NOTE_ID) VALUES (?,?)", snapshotId, creditId);
    }

    /** Negative ledger amount offsets commission only after an external refund is confirmed. */
    @Transactional
    public void reverseCommission(Map<String,Object> returnCase,String returnId) {
        String orderId=String.valueOf(returnCase.get("ORDER_ID"));
        BigDecimal refundAmount=(BigDecimal)returnCase.get("RETURN_AMOUNT");
        if(refundAmount==null || refundAmount.signum()<=0) return;
        List<Map<String,Object>> rows=jdbc.queryForList("""
            SELECT L.BASIS_AMOUNT,L.AMOUNT,L.RATE
            FROM SELLER_COMMISSION_LEDGER L
            WHERE L.ORDER_ID=? AND L.SELLER_ID=? AND L.ENTRY_TYPE='COMMISSION'
            FOR UPDATE OF L.AMOUNT
            """,orderId,String.valueOf(returnCase.get("SELLER_ID")));
        if(rows.isEmpty()) return;
        Map<String,Object> original=rows.get(0);
        BigDecimal basis=(BigDecimal)original.get("BASIS_AMOUNT");
        BigDecimal commission=(BigDecimal)original.get("AMOUNT");
        BigDecimal rate=(BigDecimal)original.get("RATE");
        if(basis==null || basis.signum()<=0 || commission==null || commission.signum()<=0) return;
        // BASIS_AMOUNT on the original commission row is the exact net basis
        // actually used at accrual time, including any unavailable-item refunds
        // completed before delivery. Use it rather than the order snapshot's
        // pre-adjustment basis so later refunds reverse the correct proportion.
        // The row lock serializes multiple return cases for this order.
        BigDecimal ratio=refundAmount.divide(basis,8,java.math.RoundingMode.HALF_UP).min(BigDecimal.ONE);
        BigDecimal requestedReversal=commission.multiply(ratio).setScale(2,java.math.RoundingMode.HALF_UP);
        BigDecimal alreadyReversed=jdbc.queryForObject("""
            SELECT NVL(SUM(-AMOUNT),0) FROM SELLER_COMMISSION_LEDGER
            WHERE ORDER_ID=? AND SELLER_ID=? AND ENTRY_TYPE='REVERSAL'
            """,BigDecimal.class,orderId,String.valueOf(returnCase.get("SELLER_ID")));
        if(alreadyReversed==null) alreadyReversed=BigDecimal.ZERO;
        BigDecimal remaining=commission.subtract(alreadyReversed).max(BigDecimal.ZERO);
        BigDecimal reversal=requestedReversal.min(remaining).setScale(2,java.math.RoundingMode.HALF_UP);
        if(reversal.signum()<=0) return;
        jdbc.update("""
            INSERT INTO SELLER_COMMISSION_LEDGER
              (LEDGER_ID,SELLER_ID,ORDER_ID,ENTRY_TYPE,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,REFERENCE_ID,CREATED_AT)
            SELECT ?,?,?, 'REVERSAL',?,?,?,?,?,?
            FROM DUAL
            WHERE NOT EXISTS (
              SELECT 1 FROM SELLER_COMMISSION_LEDGER WHERE REFERENCE_ID=? AND ENTRY_TYPE='REVERSAL'
            )
            ""","led-"+UUID.randomUUID(),String.valueOf(returnCase.get("SELLER_ID")),orderId,
                refundAmount,rate,reversal.negate(),
                "Commission reversal for seller-confirmed refund "+returnId,returnId,LocalDateTime.now(),returnId);
    }
}
