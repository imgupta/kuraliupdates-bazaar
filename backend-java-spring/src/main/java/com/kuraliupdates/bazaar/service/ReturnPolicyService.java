package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Owns return-policy validation, persistence and append-only policy event auditing. */
@Service
@RequiredArgsConstructor
public class ReturnPolicyService {
    private static final String SELECT_POLICY = "SELECT CATEGORY AS \"category\",IS_RETURNABLE AS \"returnable\",RETURN_WINDOW_DAYS AS \"returnWindowDays\",UPDATED_AT AS \"updatedAt\" FROM KU_RETURN_POLICIES";

    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        return jdbc.queryForList(SELECT_POLICY + " ORDER BY CATEGORY");
    }

    @Transactional
    public Map<String, Object> update(Map<String, Object> payload, String actorId) {
        String category = String.valueOf(payload.getOrDefault("category", "")).trim().toUpperCase(Locale.ROOT);
        if (category.isBlank() || category.length() > 100
                || !(category.equals("*") || category.matches("[A-Z0-9 _&/-]+")
                || category.matches("PRODUCT:[A-Z0-9_-]+"))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A valid product category or * default is required");
        }

        Object returnableValue = payload.get("returnable");
        if (!(returnableValue instanceof Boolean returnable)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "returnable must be true or false");
        }

        int days;
        try {
            days = new BigDecimal(String.valueOf(payload.get("returnWindowDays"))).intValueExact();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Return window must be a whole number of days");
        }
        if (days < 0 || days > 90 || (returnable && days == 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Return window must be 1-90 days for returnable categories, or 0-90 when disabled");
        }

        List<Map<String, Object>> beforeRows = jdbc.queryForList(
                "SELECT IS_RETURNABLE,RETURN_WINDOW_DAYS FROM KU_RETURN_POLICIES WHERE CATEGORY=?", category);
        Integer oldFlag = beforeRows.isEmpty() ? null : ((Number) beforeRows.get(0).get("IS_RETURNABLE")).intValue();
        Integer oldDays = beforeRows.isEmpty() ? null : ((Number) beforeRows.get(0).get("RETURN_WINDOW_DAYS")).intValue();

        if (beforeRows.isEmpty()) {
            jdbc.update("INSERT INTO KU_RETURN_POLICIES (CATEGORY,IS_RETURNABLE,RETURN_WINDOW_DAYS,UPDATED_BY,UPDATED_AT) VALUES (?,?,?,?,CURRENT_TIMESTAMP)",
                    category, returnable ? 1 : 0, days, actorId);
        } else {
            jdbc.update("UPDATE KU_RETURN_POLICIES SET IS_RETURNABLE=?,RETURN_WINDOW_DAYS=?,UPDATED_BY=?,UPDATED_AT=CURRENT_TIMESTAMP WHERE CATEGORY=?",
                    returnable ? 1 : 0, days, actorId, category);
        }

        jdbc.update("INSERT INTO KU_RETURN_POLICY_EVENTS (EVENT_ID,CATEGORY,PREVIOUS_RETURNABLE,NEW_RETURNABLE,PREVIOUS_WINDOW_DAYS,NEW_WINDOW_DAYS,ACTOR_USER_ID,CREATED_AT) VALUES (?,?,?,?,?,?,?,CURRENT_TIMESTAMP)",
                UUID.randomUUID().toString(), category, oldFlag, returnable ? 1 : 0, oldDays, days, actorId);

        return jdbc.queryForMap(SELECT_POLICY + " WHERE CATEGORY=?", category);
    }
}
