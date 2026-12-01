package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Append-only commercial debit notes linked to an existing seller billing statement. */
@Service
@RequiredArgsConstructor
public class SellerBillingDebitNoteService {
    private final JdbcTemplate jdbc;

    @Transactional
    public Map<String,Object> issue(String invoiceId, BigDecimal amount, String reason,
                                    String idempotencyKey, String actor) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(new BigDecimal("1000000")) > 0
                || reason == null || reason.isBlank() || reason.trim().length() > 500
                || idempotencyKey == null || idempotencyKey.trim().length() < 16
                || idempotencyKey.trim().length() > 100) {
            throw bad("Positive amount, reason and a 16–100 character idempotency key are required");
        }
        BigDecimal value;
        try {
            value = amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw bad("Debit note amount must use INR precision of two decimal places");
        }
        Map<String,Object> owner;
        try {
            owner = jdbc.queryForMap("SELECT SELLER_ID FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=?", invoiceId);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Invoice not found");
        }
        String sellerId = String.valueOf(owner.get("SELLER_ID"));
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE", String.class, sellerId);
        Map<String,Object> invoice = jdbc.queryForMap("""
            SELECT SELLER_ID,TOTAL_AMOUNT,PAID_AMOUNT,STATUS
            FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? FOR UPDATE
            """, invoiceId, sellerId);
        if ("VOID".equals(String.valueOf(invoice.get("STATUS")))) {
            throw new ApiException(HttpStatus.CONFLICT, "A void invoice cannot receive a debit note");
        }
        List<Map<String,Object>> replay = jdbc.queryForList("""
            SELECT DEBIT_NOTE_ID,INVOICE_ID,SELLER_ID,AMOUNT,REASON,STATUS
            FROM SELLER_BILLING_DEBIT_NOTES WHERE INVOICE_ID=? AND IDEMPOTENCY_KEY=?
            """, invoiceId, idempotencyKey.trim());
        if (!replay.isEmpty()) {
            Map<String,Object> prior = replay.get(0);
            String priorId = String.valueOf(prior.get("DEBIT_NOTE_ID"));
            if (value.compareTo((BigDecimal) prior.get("AMOUNT")) != 0
                    || !reason.trim().equals(String.valueOf(prior.get("REASON")))) {
                throw new ApiException(HttpStatus.CONFLICT, "This idempotency key was already used with different debit note details");
            }
            return response(priorId, invoiceId, value, true);
        }
        String id = digest(invoiceId + "|" + idempotencyKey.trim());
        jdbc.update("""
            INSERT INTO SELLER_BILLING_DEBIT_NOTES
            (DEBIT_NOTE_ID,INVOICE_ID,SELLER_ID,AMOUNT,REASON,IDEMPOTENCY_KEY,ADMIN_ACTOR,
             DOCUMENT_TYPE,TAX_STATUS,STATUS,CREATED_AT)
            VALUES (?,?,?,?,?,?,?,'COMMERCIAL_ADJUSTMENT','NOT_ASSESSED','ISSUED',?)
            """, id, invoiceId, sellerId, value, reason.trim(), idempotencyKey.trim(), actor, LocalDateTime.now());
        Map<String,Object> totals = totals(invoiceId, invoice);
        BigDecimal outstanding = outstanding(totals);
        BigDecimal paid = (BigDecimal) invoice.get("PAID_AMOUNT");
        BigDecimal credited = (BigDecimal) totals.get("CREDIT_NOTE_AMOUNT");
        BigDecimal due = ((BigDecimal) invoice.get("TOTAL_AMOUNT"))
                .add((BigDecimal) totals.get("DEBIT_NOTE_AMOUNT"));
        String status = paid.add(credited).compareTo(due) >= 0 ? "PAID"
                : paid.signum() > 0 ? "PARTIALLY_PAID" : "ISSUED";
        jdbc.update("UPDATE SELLER_BILLING_INVOICES SET STATUS=? WHERE INVOICE_ID=?", status, invoiceId);
        return Map.of("debitNoteId", id, "invoiceId", invoiceId, "amount", value,
                "outstandingAmount", outstanding, "status", "ISSUED", "idempotentReplay", false,
                "documentType", "COMMERCIAL_ADJUSTMENT", "taxStatus", "NOT_ASSESSED",
                "message", "Debit note is linked to the original commercial statement; the issued statement amount was not rewritten.");
    }

    private Map<String,Object> response(String id, String invoiceId, BigDecimal value, boolean replay) {
        Map<String,Object> invoice = jdbc.queryForMap(
                "SELECT TOTAL_AMOUNT,PAID_AMOUNT FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=?", invoiceId);
        Map<String,Object> totals = totals(invoiceId, invoice);
        return Map.of("debitNoteId", id, "invoiceId", invoiceId, "amount", value,
                "outstandingAmount", outstanding(totals), "status", "ISSUED", "idempotentReplay", replay,
                "documentType", "COMMERCIAL_ADJUSTMENT", "taxStatus", "NOT_ASSESSED");
    }

    private Map<String,Object> totals(String invoiceId, Map<String,Object> invoice) {
        BigDecimal credits = sum("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_CREDIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'", invoiceId);
        BigDecimal debits = sum("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_DEBIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'", invoiceId);
        return Map.of("TOTAL_AMOUNT", invoice.get("TOTAL_AMOUNT"), "PAID_AMOUNT", invoice.get("PAID_AMOUNT"),
                "CREDIT_NOTE_AMOUNT", credits, "DEBIT_NOTE_AMOUNT", debits);
    }

    private BigDecimal outstanding(Map<String,Object> totals) {
        return ((BigDecimal) totals.get("TOTAL_AMOUNT"))
                .subtract((BigDecimal) totals.get("PAID_AMOUNT"))
                .subtract((BigDecimal) totals.get("CREDIT_NOTE_AMOUNT"))
                .add((BigDecimal) totals.get("DEBIT_NOTE_AMOUNT"))
                .max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal sum(String sql, String id) {
        BigDecimal value = jdbc.queryForObject(sql, BigDecimal.class, id);
        return value == null ? BigDecimal.ZERO : value;
    }

    private String digest(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return "dn-" + HexFormat.of().formatHex(hash).substring(0, 40);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to create debit note idempotency key", ex);
        }
    }

    private ApiException bad(String message) { return new ApiException(HttpStatus.BAD_REQUEST, message); }
}
