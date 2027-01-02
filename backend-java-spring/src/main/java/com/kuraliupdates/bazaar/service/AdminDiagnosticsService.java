package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.UserEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminDiagnosticsService {
    private static final Map<String, String> TABLES = Map.ofEntries(
            Map.entry("users", "USERS"),
            Map.entry("savedAddresses", "USER_ADDRESSES"),
            Map.entry("sessions", "USER_SESSIONS"),
            Map.entry("authenticationOtps", "AUTH_OTPS"),
            Map.entry("sellers", "SELLERS"),
            Map.entry("deliveryAgents", "DELIVERY_AGENTS"),
            Map.entry("products", "PRODUCTS"),
            Map.entry("orders", "ORDERS"),
            Map.entry("orderItems", "ORDER_ITEMS"),
            Map.entry("billDiscounts", "BILL_DISCOUNTS"),
            Map.entry("coupons", "COUPONS"),
            Map.entry("dailyHelpProfessionals", "DAILY_HELP_PROFESSIONALS"),
            Map.entry("dailyHelpSlots", "DAILY_HELP_PROFESSIONAL_SLOTS"),
            Map.entry("dailyHelpBookings", "DAILY_HELP_BOOKINGS"),
            Map.entry("dailyHelpServices", "DAILY_HELP_SERVICES"),
            Map.entry("searchTrends", "SEARCH_TRENDS"),
            Map.entry("chatMessages", "CHAT_MESSAGES"),
            Map.entry("negotiationChats", "NEGOTIATION_CHATS")
    );

    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public Map<String, Object> getDiagnostics(String signedInEmail) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("checkedAt", Instant.now().toString());

        Map<String, Object> database = new LinkedHashMap<>();
        try {
            String schema = jdbcTemplate.queryForObject(
                    "SELECT SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA') FROM DUAL", String.class);
            database.put("status", "UP");
            database.put("schema", schema == null ? "UNKNOWN" : schema);
        } catch (Exception ignored) {
            database.put("status", "DEGRADED");
            database.put("schema", "UNKNOWN");
        }
        response.put("database", database);

        Map<String, Object> adminIdentity = new LinkedHashMap<>();
        if (signedInEmail != null && !signedInEmail.isBlank()) {
            try {
                Long matches = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM USERS WHERE LOWER(EMAIL) = LOWER(?)",
                        Long.class, signedInEmail);
                adminIdentity.put("currentAdminAccountPresent", matches != null && matches > 0);
            } catch (Exception ignored) {
                adminIdentity.put("currentAdminAccountPresent", "UNKNOWN");
            }
        } else {
            adminIdentity.put("currentAdminAccountPresent", "UNKNOWN");
        }
        response.put("identityCheck", adminIdentity);

        Map<String, Object> counts = new LinkedHashMap<>();
        List<String> failedCountQueries = new ArrayList<>();
        for (Map.Entry<String, String> table : TABLES.entrySet()) {
            try {
                Long count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM " + table.getValue(), Long.class);
                counts.put(table.getKey(), Map.of("status", "OK", "count", count == null ? 0L : count));
            } catch (Exception ignored) {
                Map<String, Object> unavailable = new LinkedHashMap<>();
                unavailable.put("status", "ERROR");
                unavailable.put("count", null);
                counts.put(table.getKey(), unavailable);
                failedCountQueries.add(table.getKey());
            }
        }
        response.put("tableCounts", counts);
        response.put("tableCountErrors", failedCountQueries);

        response.put("migrations", migrationHistory());
        response.put("readOnly", true);
        return response;
    }

    private Map<String, Object> migrationHistory() {
        try {
            // USER_TABLES is authoritative only for the session owner's schema.
            List<String> tables = jdbcTemplate.queryForList("""
                    SELECT T.TABLE_NAME FROM DUAL D LEFT JOIN USER_TABLES T
                      ON T.TABLE_NAME IN ('flyway_schema_history','FLYWAY_SCHEMA_HISTORY')
                    WHERE SYS_CONTEXT('USERENV','SESSION_USER') = SYS_CONTEXT('USERENV','CURRENT_SCHEMA')
                    """, String.class);
            if (tables.isEmpty()) return historyError("SCHEMA_MISMATCH");
            if (tables.size() != 1) return historyError("AMBIGUOUS");
            if (tables.getFirst() == null) return historyError("NOT_FOUND");

            // Only fixed projections enter SQL. Oracle Flyway quotes column names too.
            String source = switch (tables.getFirst()) {
                case "flyway_schema_history" -> """
                        SELECT "installed_rank" AS INSTALLED_RANK, "version" AS VERSION,
                               "description" AS DESCRIPTION, "success" AS SUCCESS, "installed_on" AS INSTALLED_ON
                        FROM "flyway_schema_history"
                        """;
                case "FLYWAY_SCHEMA_HISTORY" ->
                        "SELECT INSTALLED_RANK, VERSION, DESCRIPTION, SUCCESS, INSTALLED_ON FROM FLYWAY_SCHEMA_HISTORY";
                default -> throw new IllegalStateException("Unexpected history metadata");
            };
            var latest = jdbcTemplate.queryForList("SELECT * FROM (" + source
                    + " ORDER BY INSTALLED_RANK DESC) WHERE ROWNUM <= 10");
            var v13 = jdbcTemplate.queryForList("SELECT SUCCESS FROM (" + source
                    + ") WHERE VERSION = '13' ORDER BY INSTALLED_RANK DESC", Boolean.class);
            return Map.of("historyStatus", "OK", "latest", latest.stream().map(this::migrationRow).toList(),
                    "v13Status", v13.isEmpty() ? "NOT_FOUND" : Boolean.TRUE.equals(v13.getFirst()) ? "SUCCESS" : "FAILED");
        } catch (org.springframework.dao.DataAccessException ex) {
            return historyError("READ_FAILED");
        }
    }

    private Map<String, Object> historyError(String reason) {
        return Map.of("historyStatus", "ERROR", "historyReason", reason, "latest", List.of(), "v13Status", "UNKNOWN");
    }

    private Map<String, Object> migrationRow(Map<String, Object> source) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("version", source.get("VERSION"));
        row.put("description", source.get("DESCRIPTION"));
        Object success = source.get("SUCCESS");
        row.put("success", success instanceof Number flag ? flag.intValue() == 1 : success);
        Object installedOn = source.get("INSTALLED_ON");
        if (installedOn instanceof Timestamp timestamp) {
            row.put("installedOn", timestamp.toInstant().toString());
        } else if (installedOn instanceof java.util.Date date) {
            row.put("installedOn", date.toInstant().toString());
        } else {
            row.put("installedOn", installedOn == null ? null : installedOn.toString());
        }
        return row;
    }
}
