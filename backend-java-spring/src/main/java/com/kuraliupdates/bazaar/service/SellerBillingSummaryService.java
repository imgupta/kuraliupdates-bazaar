package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SellerBillingSummaryService {
    private final JdbcTemplate jdbc;
    private final SellerBillingInvoiceService invoiceService;

    @Transactional(readOnly = true)
    public Map<String, Object> sellerBilling(String sellerId) {
        BigDecimal prepaidCreditTotal = amount("SELECT NVL(SUM(CASE WHEN ENTRY_TYPE='CREDIT' THEN AMOUNT ELSE 0 END),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=?", sellerId);
        BigDecimal prepaidReceived = amount("""
            SELECT NVL(SUM(L.AMOUNT),0) FROM SELLER_PREPAID_LEDGER L
            JOIN SELLER_PREPAID_TOPUPS T ON T.TOPUP_ID=L.TOPUP_ID
            WHERE L.SELLER_ID=? AND L.ENTRY_TYPE='CREDIT' AND T.STATUS='VERIFIED'
            """, sellerId);
        BigDecimal prepaidRestored = amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=? AND ENTRY_TYPE='CREDIT' AND REFERENCE_ID LIKE 'CREDIT_NOTE:%'", sellerId);
        BigDecimal prepaidConsumed = amount("SELECT NVL(SUM(CASE WHEN ENTRY_TYPE='DEBIT' THEN AMOUNT ELSE 0 END),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=?", sellerId);
        BigDecimal prepaid = prepaidCreditTotal.subtract(prepaidConsumed).max(BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_UP);
        BigDecimal commission = amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_COMMISSION_LEDGER WHERE SELLER_ID=? AND ENTRY_TYPE IN ('COMMISSION','REVERSAL')", sellerId);
        BigDecimal subscription = amount("SELECT NVL(SUM(CASE WHEN STATUS='ISSUED' THEN AMOUNT ELSE 0 END),0) FROM SELLER_SUBSCRIPTION_INVOICES WHERE SELLER_ID=?", sellerId);
        BigDecimal platformLedger = amount("""
            SELECT NVL(SUM(L.AMOUNT),0) FROM SELLER_COMMISSION_LEDGER L
            WHERE L.SELLER_ID=? AND NOT EXISTS (
              SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X
              WHERE X.SOURCE_ID=L.LEDGER_ID AND X.SOURCE_TYPE=CASE L.ENTRY_TYPE WHEN 'REVERSAL' THEN 'COMMISSION_REVERSAL' ELSE 'COMMISSION' END)
            """, sellerId);
        BigDecimal platformFees = amount("""
            SELECT NVL(SUM(C.AMOUNT),0) FROM SELLER_ORDER_CHARGES C
            WHERE C.SELLER_ID=? AND NOT EXISTS (SELECT 1 FROM BUYER_FEE_REFUNDS R WHERE R.SNAPSHOT_ID=C.CHARGE_ID)
              AND NOT EXISTS (
              SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X WHERE X.SOURCE_TYPE='PLATFORM_FEE' AND X.SOURCE_ID=C.CHARGE_ID)
            """, sellerId);
        BigDecimal invoiceDue = amount("""
            SELECT NVL(SUM(I.TOTAL_AMOUNT-I.PAID_AMOUNT-NVL(CN.CREDIT_AMOUNT,0)
                           +NVL(DN.DEBIT_AMOUNT,0)),0)
            FROM SELLER_BILLING_INVOICES I
            LEFT JOIN (SELECT INVOICE_ID,SUM(AMOUNT) CREDIT_AMOUNT FROM SELLER_BILLING_CREDIT_NOTES
                       WHERE STATUS='ISSUED' GROUP BY INVOICE_ID) CN ON CN.INVOICE_ID=I.INVOICE_ID
            LEFT JOIN (SELECT INVOICE_ID,SUM(AMOUNT) DEBIT_AMOUNT FROM SELLER_BILLING_DEBIT_NOTES
                       WHERE STATUS='ISSUED' GROUP BY INVOICE_ID) DN ON DN.INVOICE_ID=I.INVOICE_ID
            WHERE I.SELLER_ID=? AND I.STATUS IN ('ISSUED','PARTIALLY_PAID')
            """, sellerId);
        BigDecimal grossDue = platformLedger.add(platformFees).add(subscription).add(invoiceDue)
                .max(BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_UP);
        // Keep all monetary projections at currency scale, including zero balances.
        BigDecimal outstanding = grossDue.subtract(prepaid).max(BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_UP);
        BigDecimal available = prepaid.subtract(platformLedger.add(platformFees))
                .max(BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_UP);
        List<Map<String, Object>> charges = new java.util.ArrayList<>(jdbc.queryForList("""
            SELECT L.LEDGER_ID,L.ORDER_ID,L.ENTRY_TYPE,L.BASIS_AMOUNT,L.RATE,L.AMOUNT,L.DESCRIPTION,L.CREATED_AT,
                   O.SUBTOTAL,O.DELIVERY_FEE,O.TOTAL_AMOUNT,O.PAYMENT_STATUS
            FROM SELLER_COMMISSION_LEDGER L LEFT JOIN ORDERS O ON O.ORDER_ID=L.ORDER_ID
            WHERE L.SELLER_ID=? AND L.ORDER_ID IS NOT NULL AND L.ENTRY_TYPE IN ('COMMISSION','REVERSAL') ORDER BY L.CREATED_AT DESC FETCH FIRST 100 ROWS ONLY
            """, sellerId));
        charges.addAll(jdbc.queryForList("""
            SELECT CHARGE_ID AS LEDGER_ID,ORDER_ID,CASE WHEN R.SNAPSHOT_ID IS NULL THEN CHARGE_TYPE ELSE 'REFUNDED_BUYER_FEE' END AS ENTRY_TYPE,BASIS_AMOUNT,
                   CASE WHEN FEE_MODEL='PERCENTAGE' THEN RATE ELSE NULL END AS RATE,
                   CASE WHEN R.SNAPSHOT_ID IS NULL THEN AMOUNT ELSE 0 END AS AMOUNT,DESCRIPTION,CREATED_AT
            FROM SELLER_ORDER_CHARGES C LEFT JOIN BUYER_FEE_REFUNDS R ON R.SNAPSHOT_ID=C.CHARGE_ID
            WHERE SELLER_ID=? ORDER BY CREATED_AT DESC FETCH FIRST 100 ROWS ONLY
            """, sellerId));
        List<Map<String, Object>> topups = jdbc.queryForList("""
            SELECT TOPUP_ID,AMOUNT,PAYMENT_METHOD,PAYMENT_REFERENCE,STATUS,SELLER_NOTE,REVIEW_NOTE,SUBMITTED_AT,REVIEWED_AT
            FROM SELLER_PREPAID_TOPUPS WHERE SELLER_ID=? ORDER BY SUBMITTED_AT DESC FETCH FIRST 30 ROWS ONLY
            """, sellerId);
        List<Map<String, Object>> credits = jdbc.queryForList("""
            SELECT ENTRY_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT
            FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=? ORDER BY CREATED_AT DESC FETCH FIRST 50 ROWS ONLY
            """, sellerId);
        var today = java.sql.Date.valueOf(LocalDate.now(ZoneId.of("Asia/Kolkata")));
        return Map.ofEntries(
                Map.entry("sellerId", sellerId), Map.entry("currency", "INR"), Map.entry("prepaidBalance", prepaid),
                Map.entry("prepaidReceived", prepaidReceived), Map.entry("prepaidCreditTotal", prepaidCreditTotal),
                Map.entry("prepaidRestored", prepaidRestored), Map.entry("prepaidConsumed", prepaidConsumed),
                Map.entry("availableCredit", available), Map.entry("outstandingAmount", outstanding),
                Map.entry("commissionNet", commission), Map.entry("subscriptionOutstanding", subscription),
                Map.entry("grossDue", grossDue), Map.entry("orderCharges", charges), Map.entry("topups", topups),
                Map.entry("prepaidLedger", credits), Map.entry("invoices", invoiceService.sellerInvoices(sellerId)),
                Map.entry("platformFeeStatus", jdbc.queryForObject(
                        """
                        SELECT COUNT(*) FROM BUYER_PLATFORM_FEE_RULES
                         WHERE ACTIVE=1 AND APPROVED=1 AND SCOPE='PLATFORM' AND EFFECTIVE_FROM<=?
                           AND (EFFECTIVE_TO IS NULL OR EFFECTIVE_TO>=?)
                        """, Integer.class, today, today) > 0
                        ? "CONFIGURED" : "NOT_CONFIGURED"),
                Map.entry("notice", "Delivery fees shown on customer orders are not seller charges. Only verified seller commercial ledger entries are included."));
    }

    private BigDecimal amount(String sql, String sellerId) {
        BigDecimal value = jdbc.queryForObject(sql, BigDecimal.class, sellerId);
        return value == null ? BigDecimal.ZERO : value;
    }
}
