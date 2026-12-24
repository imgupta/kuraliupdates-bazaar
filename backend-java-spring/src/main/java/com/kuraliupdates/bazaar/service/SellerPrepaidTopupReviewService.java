package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SellerPrepaidTopupReviewService {
    private final JdbcTemplate jdbc;

    @Transactional
    public Map<String, Object> requestInfo(String topupId, String note, String actor) {
        if (note == null || note.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Information request note is required");
        }
        int changed = jdbc.update("""
            UPDATE SELLER_PREPAID_TOPUPS SET REVIEW_STATE='INFO_REQUESTED',INFO_REQUEST_NOTE=?,INFO_REQUESTED_BY=?,INFO_REQUESTED_AT=?
            WHERE TOPUP_ID=? AND STATUS='PENDING' AND REVIEW_STATE IN ('PENDING','RESUBMITTED')
            """, note.trim(), actor, LocalDateTime.now(), topupId);
        if (changed != 1) throw new ApiException(HttpStatus.CONFLICT, "Top-up is not awaiting review");
        return Map.of("topupId", topupId, "reviewState", "INFO_REQUESTED");
    }

    @Transactional
    public Map<String, Object> resubmit(String topupId, String sellerId, String note) {
        if (note == null || note.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Provide the requested information");
        }
        int changed = jdbc.update("""
            UPDATE SELLER_PREPAID_TOPUPS SET REVIEW_STATE='RESUBMITTED',SELLER_NOTE=?,RESUBMITTED_AT=?,INFO_REQUEST_NOTE=NULL
            WHERE TOPUP_ID=? AND SELLER_ID=? AND STATUS='PENDING' AND REVIEW_STATE='INFO_REQUESTED'
            """, note.trim(), LocalDateTime.now(), topupId, sellerId);
        if (changed != 1) throw new ApiException(HttpStatus.CONFLICT, "Top-up is not waiting for seller information");
        return Map.of("topupId", topupId, "reviewState", "RESUBMITTED");
    }
}
