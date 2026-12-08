package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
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

@Service
@RequiredArgsConstructor
public class SellerBillingCreditNoteService {
    private final JdbcTemplate jdbc;

    @Transactional
    public Map<String, Object> issue(String invoiceId, BigDecimal amount, String reasonValue,
                                     String idempotencyKeyValue, String actor) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(new BigDecimal("1000000")) > 0
                || reasonValue == null || reasonValue.isBlank() || reasonValue.trim().length() > 500
                || idempotencyKeyValue == null || idempotencyKeyValue.isBlank()
                || idempotencyKeyValue.trim().length() < 16 || idempotencyKeyValue.trim().length() > 100) {
            throw bad("Positive amount, reason and a 16–100 character idempotency key are required");
        }
        Map<String, Object> owner;
        try {
            owner = jdbc.queryForMap("SELECT SELLER_ID FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=?", invoiceId);
        } catch (EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Invoice not found");
        }
        String sellerId = String.valueOf(owner.get("SELLER_ID"));
        // Keep lock order consistent with invoice generation/prepaid allocation: seller, then invoice.
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE", String.class, sellerId);
        Map<String, Object> invoice = jdbc.queryForMap(
                "SELECT SELLER_ID,TOTAL_AMOUNT,PAID_AMOUNT FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? FOR UPDATE",
                invoiceId, sellerId);
        BigDecimal value = amount.setScale(2, RoundingMode.HALF_UP);
        if (value.signum() <= 0) throw bad("Credit note amount must be at least ₹0.01");
        String canonical = invoiceId + "|" + actor + "|" + idempotencyKeyValue.trim();
        String id;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            id = "cn-" + HexFormat.of().formatHex(digest).substring(0, 40);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to create credit note idempotency key", ex);
        }
        List<Map<String, Object>> replay = jdbc.queryForList(
                "SELECT CREDIT_NOTE_ID,INVOICE_ID,AMOUNT,REASON,STATUS FROM SELLER_BILLING_CREDIT_NOTES WHERE CREDIT_NOTE_ID=?", id);
        if (!replay.isEmpty()) {
            Map<String, Object> prior = replay.get(0);
            if (!invoiceId.equals(String.valueOf(prior.get("INVOICE_ID")))
                    || value.compareTo((BigDecimal) prior.get("AMOUNT")) != 0
                    || !reasonValue.trim().equals(String.valueOf(prior.get("REASON")))) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "This idempotency key was already used with different credit note details");
            }
            BigDecimal restored = amount(
                    "SELECT NVL(SUM(AMOUNT),0) FROM SELLER_PREPAID_LEDGER WHERE ENTRY_TYPE='CREDIT' AND SELLER_ID=? AND REFERENCE_ID LIKE 'CREDIT_NOTE:" + id + ":%'", sellerId);
            BigDecimal creditTotal = amount(
                    "SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_CREDIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'", invoiceId);
            BigDecimal debitTotal = amount(
                    "SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_DEBIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'", invoiceId);
            BigDecimal outstanding = ((BigDecimal) invoice.get("TOTAL_AMOUNT"))
                    .subtract((BigDecimal) invoice.get("PAID_AMOUNT")).subtract(creditTotal).add(debitTotal).max(BigDecimal.ZERO);
            return Map.of("creditNoteId", id, "invoiceId", invoiceId, "amount", value, "prepaidRestored", restored,
                    "outstandingAmount", outstanding, "status", "ISSUED", "idempotentReplay", true,
                    "message", "Credit note already recorded; no second prepaid restoration was created.");
        }
        BigDecimal issuedBefore = amount(
                "SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_CREDIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'", invoiceId);
        BigDecimal total = (BigDecimal) invoice.get("TOTAL_AMOUNT");
        BigDecimal debitTotal = amount(
                "SELECT NVL(SUM(AMOUNT),0) FROM SELLER_BILLING_DEBIT_NOTES WHERE INVOICE_ID=? AND STATUS='ISSUED'", invoiceId);
        BigDecimal remaining = total.add(debitTotal).subtract(issuedBefore).max(BigDecimal.ZERO);
        if (value.compareTo(remaining) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Credit note exceeds remaining invoice value");
        }
        jdbc.update("INSERT INTO SELLER_BILLING_CREDIT_NOTES (CREDIT_NOTE_ID,INVOICE_ID,SELLER_ID,AMOUNT,REASON,ADMIN_ACTOR,CREATED_AT,STATUS) VALUES (?,?,?,?,?,?,?,'ISSUED')",
                id, invoiceId, sellerId, value, reasonValue.trim(), actor, LocalDateTime.now());

        BigDecimal restoreRemaining = value;
        BigDecimal restoredTotal = BigDecimal.ZERO;
        List<Map<String, Object>> allocations = jdbc.queryForList("""
            SELECT A.ALLOCATION_ID,A.AMOUNT,
                   NVL((SELECT SUM(L.AMOUNT) FROM SELLER_PREPAID_LEDGER L
                        WHERE L.ENTRY_TYPE='CREDIT' AND L.REFERENCE_ID LIKE 'CREDIT_NOTE:%:'||A.ALLOCATION_ID),0) RESTORED_AMOUNT
            FROM SELLER_BILLING_ALLOCATIONS A
            WHERE A.INVOICE_ID=? AND A.SELLER_ID=?
            ORDER BY A.CREATED_AT DESC,A.ALLOCATION_ID DESC
            """, invoiceId, sellerId);
        for (Map<String, Object> allocation : allocations) {
            if (restoreRemaining.signum() <= 0) break;
            BigDecimal allocated = (BigDecimal) allocation.get("AMOUNT");
            BigDecimal alreadyRestored = (BigDecimal) allocation.get("RESTORED_AMOUNT");
            BigDecimal restorable = allocated.subtract(alreadyRestored).max(BigDecimal.ZERO);
            BigDecimal restore = restoreRemaining.min(restorable).setScale(2, RoundingMode.HALF_UP);
            if (restore.signum() <= 0) continue;
            String allocationId = String.valueOf(allocation.get("ALLOCATION_ID"));
            String entryId = "pre-" + UUID.randomUUID();
            jdbc.update("""
                INSERT INTO SELLER_PREPAID_LEDGER
                (ENTRY_ID,SELLER_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT,CREATED_BY)
                VALUES (?,?,'CREDIT',?,?,?,?,'SYSTEM')
                """, entryId, sellerId, restore, "CREDIT_NOTE:" + id + ":" + allocationId,
                    "Prepaid restored against credit note " + id, LocalDateTime.now());
            restoredTotal = restoredTotal.add(restore);
            restoreRemaining = restoreRemaining.subtract(restore);
        }

        BigDecimal paidBefore = (BigDecimal) invoice.get("PAID_AMOUNT");
        BigDecimal paidAfter = paidBefore.subtract(restoredTotal).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal creditsAfter = issuedBefore.add(value);
        String status = paidAfter.add(creditsAfter).compareTo(total.add(debitTotal)) >= 0 ? "PAID"
                : paidAfter.signum() > 0 ? "PARTIALLY_PAID" : "ISSUED";
        jdbc.update("UPDATE SELLER_BILLING_INVOICES SET PAID_AMOUNT=?,STATUS=? WHERE INVOICE_ID=?",
                paidAfter, status, invoiceId);
        BigDecimal outstanding = total.subtract(paidAfter).subtract(creditsAfter).add(debitTotal).max(BigDecimal.ZERO);
        return Map.of("creditNoteId", id, "invoiceId", invoiceId, "amount", value, "prepaidRestored", restoredTotal,
                "outstandingAmount", outstanding, "status", "ISSUED", "idempotentReplay", false,
                "message", "Credit note recorded separately; original invoice remains immutable. Allocated prepaid was restored through linked credit ledger entries.");
    }

    private BigDecimal amount(String sql, String id) {
        BigDecimal result = jdbc.queryForObject(sql, BigDecimal.class, id);
        return result == null ? BigDecimal.ZERO : result;
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }
}
