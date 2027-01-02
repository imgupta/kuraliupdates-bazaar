package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerCreditPolicyService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private final JdbcTemplate jdbc;

    /**
     * Called only for the PLACED -> ACCEPTED_BY_SELLER transition. Locking the seller
     * row serializes concurrent acceptances with verified top-ups and invoice allocation.
     */
    @Transactional(noRollbackFor = SellerCreditEnforcementException.class)
    public void checkOrderAcceptance(String sellerId, String orderId) {
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE",
                String.class, sellerId);
        Map<String,Object> policy = policy(sellerId);
        Map<String,Object> assessment = assess(sellerId, policy);
        String gate = enforcementMode();
        boolean paused = integer(policy.get("ADMIN_PAUSED")) == 1;
        boolean breached = Boolean.TRUE.equals(assessment.get("breached"));

        if (paused) {
            notice(sellerId, "ADMIN_PAUSE", "ORDER_ACCEPTANCE:" + orderId,
                    "New order acceptance is paused by an administrator.", policy, gate, assessment);
            throw new SellerCreditEnforcementException("New order acceptance is paused by an administrator. Contact KuraliUpdates support.");
        }
        if ("OFF".equals(gate) || !breached) return;

        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) assessment.get("breachReasons");
        for (String reason : reasons) {
            String type = reason.startsWith("PREPAID_MINIMUM") ? "LOW_PREPAID_BALANCE"
                    : reason.startsWith("PREPAID_EXPOSURE") ? "PREPAID_EXPOSURE"
                    : reason.startsWith("CREDIT_LIMIT") ? "CREDIT_LIMIT_WARNING" : "OVERDUE_INVOICE";
            notice(sellerId, type, "ORDER_ACCEPTANCE:" + orderId, reason, policy, gate, assessment);
        }
        if ("ENFORCE".equals(gate)) {
            throw new SellerCreditEnforcementException("Seller billing policy limit reached. Add verified prepaid credit or contact an administrator before accepting new orders.");
        }
    }

    @Transactional(readOnly = true)
    public Map<String,Object> sellerAssessment(String sellerId) {
        Map<String,Object> p = policy(sellerId);
        Map<String,Object> a = assess(sellerId, p);
        Map<String,Object> result = new LinkedHashMap<>(p);
        result.putAll(a);
        result.put("enforcementMode", enforcementMode());
        return result;
    }

    @Transactional(readOnly = true)
    public int dueDaysForSeller(String sellerId) {
        return integer(policy(sellerId).get("DUE_DAYS"));
    }

    @Transactional
    public Map<String,Object> updatePolicy(String sellerId, PolicyChange change, String actor) {
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE", String.class, sellerId);
        if (change == null || blank(change.changeReason()) || blank(change.evidenceReference()))
            throw new IllegalArgumentException("A change reason and evidence reference are required");
        String mode = normalized(change.billingMode());
        if (!"PREPAID".equals(mode) && !"POSTPAID".equals(mode))
            throw new IllegalArgumentException("Billing mode must be PREPAID or POSTPAID");
        if ("POSTPAID".equals(mode) && !Boolean.TRUE.equals(change.approvePostpaid()))
            throw new IllegalArgumentException("POSTPAID requires explicit administrator approval");
        BigDecimal minimum = money(change.minimumPrepaidBalance(), "Minimum prepaid balance");
        BigDecimal limit = money(change.creditLimit(), "Credit limit");
        int dueDays = bounded(change.dueDays(), 1, 90, "Due days");
        int graceDays = bounded(change.graceDays(), 0, 90, "Grace days");
        boolean pause = Boolean.TRUE.equals(change.adminPaused());
        if (pause && blank(change.pauseReason()))
            throw new IllegalArgumentException("A reason is required when manually pausing seller acceptance");

        Map<String,Object> old = policy(sellerId);
        int approved = "POSTPAID".equals(mode) ? 1 : 0;
        jdbc.update("""
            MERGE INTO SELLER_CREDIT_POLICIES P
            USING (SELECT ? SELLER_ID FROM DUAL) S
               ON (P.SELLER_ID=S.SELLER_ID)
            WHEN MATCHED THEN UPDATE SET
                BILLING_MODE=?,MIN_PREPAID_BALANCE=?,CREDIT_LIMIT=?,DUE_DAYS=?,GRACE_DAYS=?,
                POSTPAID_APPROVED=?,POSTPAID_APPROVED_BY=?,POSTPAID_APPROVED_AT=?,
                ADMIN_PAUSED=?,PAUSE_REASON=?,PAUSED_BY=?,PAUSED_AT=?,
                UPDATED_BY=?,UPDATED_AT=?
            WHEN NOT MATCHED THEN INSERT
                (SELLER_ID,BILLING_MODE,MIN_PREPAID_BALANCE,CREDIT_LIMIT,DUE_DAYS,GRACE_DAYS,
                 POSTPAID_APPROVED,POSTPAID_APPROVED_BY,POSTPAID_APPROVED_AT,ADMIN_PAUSED,
                 PAUSE_REASON,PAUSED_BY,PAUSED_AT,UPDATED_BY,UPDATED_AT)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """,
            sellerId, mode, minimum, limit, dueDays, graceDays, approved,
            approved == 1 ? actor : null, approved == 1 ? LocalDateTime.now() : null,
            pause ? 1 : 0, pause ? change.pauseReason().trim() : null,
            pause ? actor : null, pause ? LocalDateTime.now() : null, actor, LocalDateTime.now(),
            sellerId, mode, minimum, limit, dueDays, graceDays, approved,
            approved == 1 ? actor : null, approved == 1 ? LocalDateTime.now() : null,
            pause ? 1 : 0, pause ? change.pauseReason().trim() : null,
            pause ? actor : null, pause ? LocalDateTime.now() : null, actor, LocalDateTime.now());

        audit(sellerId, "SELLER_POLICY_CHANGED", old, mode, minimum, limit, dueDays, graceDays,
                pause ? 1 : 0, null, null, change.changeReason(), change.evidenceReference(), actor);
        return sellerAssessment(sellerId);
    }

    @Transactional
    public Map<String,Object> updateEnforcementMode(String modeValue, String reason, String evidence, String actor) {
        String mode = normalized(modeValue);
        if (!List.of("OFF", "WARN_ONLY", "ENFORCE").contains(mode))
            throw new IllegalArgumentException("Enforcement mode must be OFF, WARN_ONLY or ENFORCE");
        if (blank(reason) || blank(evidence))
            throw new IllegalArgumentException("A change reason and evidence reference are required");
        String old = enforcementMode();
        jdbc.update("""
            UPDATE SELLER_CREDIT_ENFORCEMENT_CONFIG
               SET ENFORCEMENT_MODE=?,UPDATED_BY=?,CHANGE_REASON=?,EVIDENCE_REFERENCE=?,UPDATED_AT=?
             WHERE CONFIG_ID=1
            """, mode, actor, reason.trim(), evidence.trim(), LocalDateTime.now());
        Map<String,Object> empty = Map.of();
        audit(null, "GLOBAL_GATE_CHANGED", empty, null, null, null, null, null,
                null, old, mode, reason, evidence, actor);
        return Map.of("enforcementMode", mode, "previousMode", old, "automaticSellerPause", false);
    }

    @Transactional
    public void recordTopupVerified(String sellerId, String topupId) {
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE", String.class, sellerId);
        Map<String,Object> p = policy(sellerId);
        Map<String,Object> a = assess(sellerId, p);
        notice(sellerId, "TOPUP_VERIFIED", "TOPUP:" + topupId,
                "Your prepaid top-up was verified and the available balance has been recalculated.",
                p, enforcementMode(), a);
    }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> sellerNotices(String sellerId) {
        return jdbc.queryForList("""
            SELECT NOTICE_ID,NOTICE_TYPE,REFERENCE_KEY,MESSAGE,BILLING_MODE,ENFORCEMENT_MODE,
                   PREPAID_BALANCE,UNBILLED_CHARGES,UNPAID_INVOICES,EXPOSURE_AMOUNT,CREATED_AT,READ_AT
              FROM SELLER_CREDIT_NOTICES
             WHERE SELLER_ID=?
             ORDER BY CREATED_AT DESC,NOTICE_ID DESC
             FETCH FIRST 100 ROWS ONLY
            """, sellerId);
    }

    @Transactional
    public void markNoticeRead(String sellerId, String noticeId) {
        int changed = jdbc.update("""
            UPDATE SELLER_CREDIT_NOTICES SET READ_AT=COALESCE(READ_AT,CURRENT_TIMESTAMP)
             WHERE NOTICE_ID=? AND SELLER_ID=?
            """, noticeId, sellerId);
        if (changed == 0) throw new IllegalArgumentException("Credit notice not found");
    }

    private Map<String,Object> policy(String sellerId) {
        return jdbc.queryForMap("""
            SELECT S.SELLER_ID,NVL(P.BILLING_MODE,'PREPAID') BILLING_MODE,
                   NVL(P.MIN_PREPAID_BALANCE,0) MIN_PREPAID_BALANCE,
                   NVL(P.CREDIT_LIMIT,0) CREDIT_LIMIT,NVL(P.DUE_DAYS,7) DUE_DAYS,
                   NVL(P.GRACE_DAYS,3) GRACE_DAYS,NVL(P.POSTPAID_APPROVED,0) POSTPAID_APPROVED,
                   NVL(P.ADMIN_PAUSED,0) ADMIN_PAUSED,P.PAUSE_REASON
              FROM SELLERS S LEFT JOIN SELLER_CREDIT_POLICIES P ON P.SELLER_ID=S.SELLER_ID
             WHERE S.SELLER_ID=?
            """, sellerId);
    }

    private Map<String,Object> assess(String sellerId, Map<String,Object> p) {
        BigDecimal prepaid = sum("""
            SELECT NVL(SUM(CASE WHEN ENTRY_TYPE='CREDIT' THEN AMOUNT ELSE -AMOUNT END),0)
              FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=?
            """, sellerId).max(ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal commission = sum("""
            SELECT NVL(SUM(L.AMOUNT),0) FROM SELLER_COMMISSION_LEDGER L
             WHERE L.SELLER_ID=? AND L.ORDER_ID IS NOT NULL
               AND L.ENTRY_TYPE IN ('COMMISSION','REVERSAL')
               AND NOT EXISTS (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X
                 WHERE X.SOURCE_ID=L.LEDGER_ID
                   AND X.SOURCE_TYPE=CASE L.ENTRY_TYPE WHEN 'REVERSAL' THEN 'COMMISSION_REVERSAL' ELSE 'COMMISSION' END)
            """, sellerId);
        BigDecimal platform = sum("""
            SELECT NVL(SUM(C.AMOUNT),0) FROM SELLER_ORDER_CHARGES C
             WHERE C.SELLER_ID=? AND NOT EXISTS (SELECT 1 FROM BUYER_FEE_REFUNDS R WHERE R.SNAPSHOT_ID=C.CHARGE_ID)
              AND NOT EXISTS
               (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X
                 WHERE X.SOURCE_TYPE='PLATFORM_FEE' AND X.SOURCE_ID=C.CHARGE_ID)
            """, sellerId);
        BigDecimal delivery = sum("""
            SELECT NVL(SUM(D.AMOUNT),0) FROM SELLER_DELIVERY_CHARGE_LEDGER D
             WHERE D.SELLER_ID=? AND NOT EXISTS
               (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X
                 WHERE X.SOURCE_ID=D.LEDGER_ID
                   AND X.SOURCE_TYPE=CASE D.ENTRY_TYPE WHEN 'REVERSAL' THEN 'DELIVERY_REVERSAL' ELSE D.ENTRY_TYPE END)
            """, sellerId);
        BigDecimal unbilled = commission.add(platform).add(delivery).max(ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal invoiceDue = sum("""
            SELECT NVL(SUM(GREATEST(0,I.TOTAL_AMOUNT-I.PAID_AMOUNT
                    -NVL(CN.CREDIT_AMOUNT,0)+NVL(DN.DEBIT_AMOUNT,0))),0)
              FROM SELLER_BILLING_INVOICES I
              LEFT JOIN (SELECT INVOICE_ID,SUM(AMOUNT) CREDIT_AMOUNT FROM SELLER_BILLING_CREDIT_NOTES
                         WHERE STATUS='ISSUED' GROUP BY INVOICE_ID) CN ON CN.INVOICE_ID=I.INVOICE_ID
              LEFT JOIN (SELECT INVOICE_ID,SUM(AMOUNT) DEBIT_AMOUNT FROM SELLER_BILLING_DEBIT_NOTES
                         WHERE STATUS='ISSUED' GROUP BY INVOICE_ID) DN ON DN.INVOICE_ID=I.INVOICE_ID
             WHERE I.SELLER_ID=? AND I.STATUS IN ('ISSUED','PARTIALLY_PAID')
            """, sellerId);
        BigDecimal subscriptionDue = sum("""
            SELECT NVL(SUM(AMOUNT),0) FROM SELLER_SUBSCRIPTION_INVOICES
             WHERE SELLER_ID=? AND STATUS='ISSUED'
            """, sellerId);
        BigDecimal unpaid = invoiceDue.add(subscriptionDue).max(ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal exposure = unbilled.add("POSTPAID".equals(String.valueOf(p.get("BILLING_MODE"))) ? unpaid : ZERO)
                .subtract(prepaid).max(ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal minimum = decimal(p.get("MIN_PREPAID_BALANCE"));
        BigDecimal limit = decimal(p.get("CREDIT_LIMIT"));
        String mode = String.valueOf(p.get("BILLING_MODE"));
        int grace = integer(p.get("GRACE_DAYS"));
        Integer overdue = jdbc.queryForObject("""
            SELECT COUNT(*) FROM SELLER_BILLING_INVOICES I
             WHERE I.SELLER_ID=? AND I.STATUS IN ('ISSUED','PARTIALLY_PAID')
               AND I.DUE_DATE < TRUNC(SYSDATE)-?
               AND (I.TOTAL_AMOUNT-I.PAID_AMOUNT
                    -NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                          WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0)
                    +NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                          WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0)) > 0
            """, Integer.class, sellerId, grace);
        boolean hasOverdue = overdue != null && overdue > 0;
        java.util.ArrayList<String> reasons = new java.util.ArrayList<>();
        if ("PREPAID".equals(mode)) {
            if (prepaid.compareTo(minimum) < 0) reasons.add("PREPAID_MINIMUM: available prepaid balance is below the configured minimum");
            if (exposure.signum() > 0) reasons.add("PREPAID_EXPOSURE: unbilled charges exceed available prepaid credit");
        } else {
            if (exposure.compareTo(limit) > 0) reasons.add("CREDIT_LIMIT: postpaid exposure exceeds the approved credit limit");
            if (hasOverdue) reasons.add("OVERDUE_INVOICE: an invoice remains unpaid beyond its configured grace period");
        }
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("prepaidBalance", prepaid);
        result.put("unbilledCharges", unbilled);
        result.put("unpaidInvoices", unpaid);
        result.put("exposureAmount", exposure);
        result.put("overdueInvoiceCount", overdue == null ? 0 : overdue);
        result.put("breachReasons", reasons);
        result.put("breached", !reasons.isEmpty());
        result.put("minimumPrepaidBalance", minimum);
        result.put("creditLimit", limit);
        return result;
    }

    private String enforcementMode() {
        return jdbc.queryForObject("SELECT ENFORCEMENT_MODE FROM SELLER_CREDIT_ENFORCEMENT_CONFIG WHERE CONFIG_ID=1", String.class);
    }

    private void notice(String sellerId, String type, String reference, String message,
            Map<String,Object> policy, String gate, Map<String,Object> a) {
        jdbc.update("""
            INSERT INTO SELLER_CREDIT_NOTICES
              (NOTICE_ID,SELLER_ID,NOTICE_TYPE,REFERENCE_KEY,MESSAGE,BILLING_MODE,ENFORCEMENT_MODE,
               PREPAID_BALANCE,UNBILLED_CHARGES,UNPAID_INVOICES,EXPOSURE_AMOUNT,CREATED_AT)
            SELECT ?,?,?,?,?,?,?,?,?,?,?,?
              FROM DUAL
             WHERE NOT EXISTS (SELECT 1 FROM SELLER_CREDIT_NOTICES
                                WHERE SELLER_ID=? AND NOTICE_TYPE=? AND REFERENCE_KEY=?)
            """, "scn-" + UUID.randomUUID(), sellerId, type, reference, message,
                policy.get("BILLING_MODE"), gate, a.get("prepaidBalance"), a.get("unbilledCharges"),
                a.get("unpaidInvoices"), a.get("exposureAmount"), LocalDateTime.now(),
                sellerId, type, reference);
    }

    private void audit(String sellerId, String event, Map<String,Object> old, String newMode,
            BigDecimal newMinimum, BigDecimal newLimit, Integer newDue, Integer newGrace,
            Integer newPaused, String oldGate, String newGate, String reason, String evidence, String actor) {
        jdbc.update("""
            INSERT INTO SELLER_CREDIT_AUDIT
              (AUDIT_ID,SELLER_ID,EVENT_TYPE,OLD_BILLING_MODE,NEW_BILLING_MODE,
               OLD_MIN_PREPAID_BALANCE,NEW_MIN_PREPAID_BALANCE,OLD_CREDIT_LIMIT,NEW_CREDIT_LIMIT,
               OLD_DUE_DAYS,NEW_DUE_DAYS,OLD_GRACE_DAYS,NEW_GRACE_DAYS,OLD_ADMIN_PAUSED,NEW_ADMIN_PAUSED,
               OLD_ENFORCEMENT_MODE,NEW_ENFORCEMENT_MODE,CHANGE_REASON,EVIDENCE_REFERENCE,ACTOR,CREATED_AT)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """, "sca-" + UUID.randomUUID(), sellerId, event, old.get("BILLING_MODE"), newMode,
                old.get("MIN_PREPAID_BALANCE"), newMinimum, old.get("CREDIT_LIMIT"), newLimit,
                old.get("DUE_DAYS"), newDue, old.get("GRACE_DAYS"), newGrace, old.get("ADMIN_PAUSED"), newPaused,
                oldGate, newGate, reason.trim(), evidence.trim(), actor, LocalDateTime.now());
    }

    private BigDecimal sum(String sql, String sellerId) {
        BigDecimal value = jdbc.queryForObject(sql, BigDecimal.class, sellerId);
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }
    private BigDecimal money(BigDecimal value, String label) {
        if (value == null || value.signum() < 0 || value.scale() > 2)
            throw new IllegalArgumentException(label + " must be a non-negative INR amount with at most two decimals");
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }
    private int bounded(Integer value, int min, int max, String label) {
        if (value == null || value < min || value > max) throw new IllegalArgumentException(label + " must be between " + min + " and " + max);
        return value;
    }
    private int integer(Object value) { return value == null ? 0 : ((Number)value).intValue(); }
    private BigDecimal decimal(Object value) { return value instanceof BigDecimal b ? b : value == null ? ZERO : new BigDecimal(String.valueOf(value)); }
    private String normalized(String value) { return value == null ? "" : value.trim().toUpperCase(Locale.ROOT); }
    private boolean blank(String value) { return value == null || value.isBlank(); }

    public record PolicyChange(String billingMode, BigDecimal minimumPrepaidBalance, BigDecimal creditLimit,
            Integer dueDays, Integer graceDays, Boolean approvePostpaid, Boolean adminPaused,
            String pauseReason, String changeReason, String evidenceReference) {}
}
