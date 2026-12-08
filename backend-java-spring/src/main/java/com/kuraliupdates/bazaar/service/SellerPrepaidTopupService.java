package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerPrepaidTopupService {
    private final JdbcTemplate jdbc;
    private final SellerBillingInvoiceService invoiceService;
    private final SellerCreditPolicyService sellerCreditPolicyService;

    @Transactional
    public Map<String, Object> submit(String sellerId, BigDecimal amount, String methodValue,
                                      String referenceValue, String noteValue) {
        if (amount == null || amount.compareTo(BigDecimal.ONE) < 0
                || amount.compareTo(new BigDecimal("1000000")) > 0
                || methodValue == null || !Set.of("UPI", "BANK_TRANSFER").contains(methodValue.toUpperCase(Locale.ROOT))
                || referenceValue == null || !referenceValue.trim().matches("[A-Za-z0-9._/-]{6,100}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Enter an amount (₹1–₹10,00,000), payment method and valid UTR/transaction reference");
        }
        String id = "topup-" + UUID.randomUUID();
        try {
            jdbc.update("""
                INSERT INTO SELLER_PREPAID_TOPUPS
                (TOPUP_ID,SELLER_ID,AMOUNT,PAYMENT_METHOD,PAYMENT_REFERENCE,STATUS,SELLER_NOTE,SUBMITTED_AT)
                VALUES (?,?,?,?,?,'PENDING',?,?)
                """, id, sellerId, amount.setScale(2, RoundingMode.HALF_UP),
                    methodValue.toUpperCase(Locale.ROOT), referenceValue.trim(),
                    noteValue == null ? null : noteValue.trim(), LocalDateTime.now());
        } catch (DuplicateKeyException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "This transaction reference has already been submitted");
        }
        return Map.of("topupId", id, "status", "PENDING",
                "message", "Top-up submitted for admin verification. It is not added to your prepaid balance until verified.");
    }

    @Transactional
    public Map<String, Object> decide(String topupId, String decisionValue, String noteValue, String actor) {
        if (decisionValue == null || !Set.of("VERIFY", "REJECT").contains(decisionValue.toUpperCase(Locale.ROOT))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose VERIFY or REJECT");
        }
        Map<String, Object> row;
        try {
            row = jdbc.queryForMap(
                    "SELECT TOPUP_ID,SELLER_ID,AMOUNT,STATUS FROM SELLER_PREPAID_TOPUPS WHERE TOPUP_ID=? FOR UPDATE",
                    topupId);
        } catch (EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Top-up not found");
        }
        if (!"PENDING".equals(String.valueOf(row.get("STATUS")))) {
            throw new ApiException(HttpStatus.CONFLICT, "Only pending top-ups can be reviewed");
        }
        String decision = decisionValue.toUpperCase(Locale.ROOT);
        String note = noteValue == null ? null : noteValue.trim();
        if ("REJECT".equals(decision) && (note == null || note.isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A rejection reason is required");
        }
        int changed = jdbc.update("""
            UPDATE SELLER_PREPAID_TOPUPS SET STATUS=?,REVIEW_NOTE=?,REVIEWED_BY=?,REVIEWED_AT=?
            WHERE TOPUP_ID=? AND STATUS='PENDING'
            """, "VERIFY".equals(decision) ? "VERIFIED" : "REJECTED", note, actor, LocalDateTime.now(), topupId);
        if (changed != 1) throw new ApiException(HttpStatus.CONFLICT, "Top-up was already reviewed");
        String sellerId = String.valueOf(row.get("SELLER_ID"));
        if ("VERIFY".equals(decision)) {
            String reference = "TOPUP:" + topupId;
            jdbc.update("""
                INSERT INTO SELLER_PREPAID_LEDGER
                (ENTRY_ID,SELLER_ID,TOPUP_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT,CREATED_BY)
                VALUES (?,?,?,'CREDIT',?,?,?,?,?)
                """, "pre-" + UUID.randomUUID(), sellerId, topupId, row.get("AMOUNT"), reference,
                    "Admin-verified seller prepaid top-up " + topupId, LocalDateTime.now(), actor);
            invoiceService.allocateSellerPrepaid(sellerId);
            sellerCreditPolicyService.recordTopupVerified(sellerId, topupId);
        }
        return Map.of("topupId", topupId, "status", "VERIFY".equals(decision) ? "VERIFIED" : "REJECTED",
                "prepaidCredited", "VERIFY".equals(decision), "reviewNote", note == null ? "" : note);
    }
}
