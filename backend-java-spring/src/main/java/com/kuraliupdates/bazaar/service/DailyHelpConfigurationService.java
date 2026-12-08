package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Map;

/** Owns the admin-managed Daily Help turnaround configuration read and update. */
@Service
@RequiredArgsConstructor
public class DailyHelpConfigurationService {
    private static final String CONFIG_KEY = "DAILY_HELP_TURNAROUND_MINUTES";
    private static final String SELECT_CONFIGURATION =
            "SELECT TO_NUMBER(CONFIG_VALUE) FROM KU_COMPLIANCE_CONFIG WHERE CONFIG_KEY = ?";

    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public Map<String, Object> getConfiguration() {
        Integer minutes = jdbcTemplate.queryForObject(SELECT_CONFIGURATION, Integer.class, CONFIG_KEY);
        return Map.of("turnaroundBufferMinutes", minutes == null ? 15 : minutes);
    }

    @Transactional
    public Map<String, Object> updateConfiguration(Map<String, Object> payload) {
        BigDecimal value = configDecimal(payload, "turnaroundBufferMinutes",
                BigDecimal.ZERO, new BigDecimal("120"));
        int minutes = value.intValueExact();
        jdbcTemplate.update("""
                UPDATE KU_COMPLIANCE_CONFIG
                   SET CONFIG_VALUE = ?, UPDATED_AT = CURRENT_TIMESTAMP
                 WHERE CONFIG_KEY = 'DAILY_HELP_TURNAROUND_MINUTES'
                """, String.valueOf(minutes));
        return getConfiguration();
    }

    private BigDecimal configDecimal(Map<String, Object> payload, String key, BigDecimal min, BigDecimal max) {
        Object value = payload.get(key);
        if (!(value instanceof Number number)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " must be numeric");
        }
        BigDecimal parsed = new BigDecimal(number.toString());
        if (parsed.compareTo(min) < 0 || parsed.compareTo(max) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    key + " must be between " + min + " and " + max);
        }
        return parsed;
    }
}
