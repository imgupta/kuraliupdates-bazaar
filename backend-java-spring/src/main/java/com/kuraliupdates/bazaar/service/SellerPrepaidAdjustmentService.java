package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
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
public class SellerPrepaidAdjustmentService {
    private final JdbcTemplate jdbc;

    @Transactional
    public Map<String, Object> create(String sellerId, String directionValue, BigDecimal amountValue,
                                     String reasonValue, String actor) {
        if (amountValue == null || amountValue.signum() <= 0 || amountValue.compareTo(new BigDecimal("1000000")) > 0
                || directionValue == null || directionValue.isBlank()
                || !Set.of("CREDIT", "DEBIT").contains(directionValue.toUpperCase(Locale.ROOT))
                || reasonValue == null || reasonValue.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Direction, positive amount and reason are required");
        }
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE", String.class, sellerId);
        BigDecimal credits = amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=? AND ENTRY_TYPE='CREDIT'", sellerId);
        BigDecimal debits = amount("SELECT NVL(SUM(AMOUNT),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=? AND ENTRY_TYPE='DEBIT'", sellerId);
        String direction = directionValue.toUpperCase(Locale.ROOT);
        BigDecimal value = amountValue.setScale(2, RoundingMode.HALF_UP);
        String reason = reasonValue.trim();
        if ("DEBIT".equals(direction) && debits.add(value).compareTo(credits) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Adjustment would make prepaid balance negative");
        }
        String entry = "pre-" + UUID.randomUUID();
        String id = "adj-" + UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("INSERT INTO SELLER_PREPAID_LEDGER (ENTRY_ID,SELLER_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT,CREATED_BY) VALUES (?,?,?,?,?,?,?,?)",
                entry, sellerId, direction, value, "ADJUSTMENT:" + id, "Admin adjustment: " + reason, now, actor);
        jdbc.update("INSERT INTO SELLER_BILLING_ADJUSTMENTS (ADJUSTMENT_ID,SELLER_ID,ENTRY_ID,DIRECTION,AMOUNT,REASON,ADMIN_ACTOR,CREATED_AT) VALUES (?,?,?,?,?,?,?,?)",
                id, sellerId, entry, direction, value, reason, actor, now);
        return Map.of("adjustmentId", id, "entryId", entry, "direction", direction, "amount", value);
    }

    private BigDecimal amount(String sql, String sellerId) {
        BigDecimal result = jdbc.queryForObject(sql, BigDecimal.class, sellerId);
        return result == null ? BigDecimal.ZERO : result;
    }
}
