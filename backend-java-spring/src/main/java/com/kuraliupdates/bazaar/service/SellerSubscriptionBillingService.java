package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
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
public class SellerSubscriptionBillingService {
    private final JdbcTemplate jdbc;

    /** Runs on the first day of each month; sellers pay the platform separately. */
    @Scheduled(cron = "0 15 0 1 * *", zone = "Asia/Kolkata")
    @Transactional
    public void generateCurrentMonthInvoices() {
        generateInvoices(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).withDayOfMonth(1));
    }

    @Transactional
    public int generateInvoices(LocalDate requestedPeriod) {
        LocalDate start = requestedPeriod.withDayOfMonth(1);
        LocalDate end = start.plusMonths(1).minusDays(1);
        List<Map<String,Object>> eligible = jdbc.queryForList("""
            SELECT SELLER_ID,PRICING_MODEL,MONTHLY_FEE
            FROM (
              SELECT t.SELLER_ID,t.PRICING_MODEL,t.MONTHLY_FEE,
                     ROW_NUMBER() OVER (PARTITION BY t.SELLER_ID ORDER BY t.EFFECTIVE_FROM DESC,t.UPDATED_AT DESC) AS RN
              FROM SELLER_COMMERCIAL_TERMS t
              JOIN SELLERS s ON s.SELLER_ID=t.SELLER_ID
              WHERE UPPER(s.STATUS)='APPROVED' AND t.EFFECTIVE_FROM<=?
            )
            WHERE RN=1 AND PRICING_MODEL IN ('SUBSCRIPTION','HYBRID') AND MONTHLY_FEE>0
            """, java.sql.Date.valueOf(start));
        int created=0;
        for (Map<String,Object> row : eligible) {
            String sellerId=String.valueOf(row.get("SELLER_ID"));
            BigDecimal fee=(BigDecimal)row.get("MONTHLY_FEE");
            String invoiceId="sub-"+UUID.randomUUID();
            try {
                jdbc.update("""
                    INSERT INTO SELLER_SUBSCRIPTION_INVOICES
                      (INVOICE_ID,SELLER_ID,PERIOD_START,PERIOD_END,AMOUNT,STATUS,DUE_DATE,CREATED_AT,UPDATED_AT)
                    VALUES (?,?,?,?,?,'ISSUED',?,?,?)
                    """, invoiceId,sellerId,java.sql.Date.valueOf(start),java.sql.Date.valueOf(end),
                    fee,java.sql.Date.valueOf(start.plusDays(7)),LocalDateTime.now(),LocalDateTime.now());
            } catch (DuplicateKeyException alreadyIssued) {
                // A retry or overlapping scheduler must not issue a second invoice.
                continue;
            }
            // Keep the ledger write outside the duplicate-invoice catch. Any ledger
            // failure must abort the transaction rather than leave an unbalanced invoice.
            jdbc.update("""
                INSERT INTO SELLER_COMMISSION_LEDGER
                  (LEDGER_ID,SELLER_ID,ENTRY_TYPE,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,
                   PERIOD_START,PERIOD_END,REFERENCE_ID,CREATED_AT)
                VALUES (?,?, 'SUBSCRIPTION',0,0,?,?,?,?,?,?)
                """, "led-"+UUID.randomUUID(),sellerId,fee,
                "Monthly seller subscription for "+start,java.sql.Date.valueOf(start),
                java.sql.Date.valueOf(end),"INV:"+invoiceId,LocalDateTime.now());
            created++;
        }
        return created;
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> invoices(String sellerId) {
        if (sellerId==null) return jdbc.queryForList("""
            SELECT INVOICE_ID,SELLER_ID,PERIOD_START,PERIOD_END,AMOUNT,STATUS,DUE_DATE,
                   PAYMENT_METHOD,PAYMENT_REFERENCE,PAID_AT,CREATED_AT
            FROM SELLER_SUBSCRIPTION_INVOICES ORDER BY PERIOD_START DESC,SELLER_ID
            """);
        return jdbc.queryForList("""
            SELECT INVOICE_ID,SELLER_ID,PERIOD_START,PERIOD_END,AMOUNT,STATUS,DUE_DATE,
                   PAYMENT_METHOD,PAYMENT_REFERENCE,PAID_AT,CREATED_AT
            FROM SELLER_SUBSCRIPTION_INVOICES WHERE SELLER_ID=? ORDER BY PERIOD_START DESC
            """,sellerId);
    }

    @Transactional
    public Map<String,Object> recordExternalPayment(String sellerId,String invoiceId,
            String method,String reference,String actor) {
        if(method==null || !List.of("UPI","BANK_TRANSFER","CASH","OTHER").contains(method.trim().toUpperCase()))
            throw new IllegalArgumentException("Payment method must be UPI, BANK_TRANSFER, CASH or OTHER");
        if(reference==null || !reference.trim().matches("[A-Za-z0-9._:/-]{4,100}"))
            throw new IllegalArgumentException("A valid external payment reference is required");
        Map<String,Object> invoice=jdbc.queryForMap("""
            SELECT INVOICE_ID,AMOUNT,STATUS FROM SELLER_SUBSCRIPTION_INVOICES
            WHERE INVOICE_ID=? AND SELLER_ID=? FOR UPDATE
            """,invoiceId,sellerId);
        if(!"ISSUED".equalsIgnoreCase(String.valueOf(invoice.get("STATUS"))))
            throw new IllegalStateException("Only an issued subscription invoice can be marked paid");
        BigDecimal amount=(BigDecimal)invoice.get("AMOUNT");
        LocalDateTime now=LocalDateTime.now();
        jdbc.update("""
            INSERT INTO SELLER_COMMISSION_LEDGER
              (LEDGER_ID,SELLER_ID,ENTRY_TYPE,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,
               REFERENCE_ID,CREATED_AT)
            VALUES (?,?, 'PAYMENT',0,0,?,?,?,?)
            ""","led-"+UUID.randomUUID(),sellerId,amount.negate(),
            "Seller recorded external subscription payment; recorded by "+actor,
            "PAY:"+reference.trim(),now);
        jdbc.update("""
            UPDATE SELLER_SUBSCRIPTION_INVOICES
            SET STATUS='PAID',PAYMENT_METHOD=?,PAYMENT_REFERENCE=?,PAID_AT=?,UPDATED_AT=?
            WHERE INVOICE_ID=? AND SELLER_ID=? AND STATUS='ISSUED'
            """,method.trim().toUpperCase(),reference.trim(),now,now,invoiceId,sellerId);
        return jdbc.queryForMap("""
            SELECT INVOICE_ID,SELLER_ID,PERIOD_START,PERIOD_END,AMOUNT,STATUS,DUE_DATE,
                   PAYMENT_METHOD,PAYMENT_REFERENCE,PAID_AT
            FROM SELLER_SUBSCRIPTION_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=?
            """,invoiceId,sellerId);
    }
}
