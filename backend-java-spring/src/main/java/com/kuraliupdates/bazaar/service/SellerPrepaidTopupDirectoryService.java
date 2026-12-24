package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SellerPrepaidTopupDirectoryService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(String status) {
        if (status == null || status.isBlank()) {
            return jdbc.queryForList("""
                SELECT T.TOPUP_ID,T.SELLER_ID,S.STORE_NAME,T.AMOUNT,T.PAYMENT_METHOD,T.PAYMENT_REFERENCE,
                       T.STATUS,T.SELLER_NOTE,T.REVIEW_NOTE,T.REVIEW_STATE,T.INFO_REQUEST_NOTE,T.SUBMITTED_AT
                FROM SELLER_PREPAID_TOPUPS T JOIN SELLERS S ON S.SELLER_ID=T.SELLER_ID
                ORDER BY CASE T.STATUS WHEN 'PENDING' THEN 0 ELSE 1 END,T.SUBMITTED_AT
                """);
        }
        String normalized = status.toUpperCase(Locale.ROOT);
        if (!Set.of("PENDING", "VERIFIED", "REJECTED").contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid top-up status");
        }
        return jdbc.queryForList("""
            SELECT T.TOPUP_ID,T.SELLER_ID,S.STORE_NAME,T.AMOUNT,T.PAYMENT_METHOD,T.PAYMENT_REFERENCE,
                   T.STATUS,T.SELLER_NOTE,T.REVIEW_NOTE,T.REVIEW_STATE,T.INFO_REQUEST_NOTE,T.SUBMITTED_AT
            FROM SELLER_PREPAID_TOPUPS T JOIN SELLERS S ON S.SELLER_ID=T.SELLER_ID
            WHERE T.STATUS=? ORDER BY T.SUBMITTED_AT
            """, normalized);
    }
}
