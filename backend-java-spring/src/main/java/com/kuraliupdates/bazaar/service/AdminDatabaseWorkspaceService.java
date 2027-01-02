package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Staging-only database diagnostics. The client selects a fixed preset; it
 * never supplies SQL, identifiers interpolated into SQL, or a row projection.
 */
@Service
public class AdminDatabaseWorkspaceService {
    private static final int LIMIT = 100;
    private static final int TIMEOUT_SECONDS = 8;
    private static final String FIXTURE_PROFILES = """
            WITH TARGET_USER AS (SELECT USER_ID FROM USERS WHERE LOWER(EMAIL) = LOWER(?))
            SELECT 'BUYER' PROFILE, COUNT(*) TOTAL FROM TARGET_USER
            UNION ALL SELECT 'SELLER', COUNT(*) FROM SELLERS S JOIN TARGET_USER U ON U.USER_ID = S.USER_ID
            UNION ALL SELECT 'RIDER', COUNT(*) FROM DELIVERY_AGENTS D JOIN TARGET_USER U ON U.USER_ID = D.USER_ID
            UNION ALL SELECT 'DAILY_HELP', COUNT(*) FROM DAILY_HELP_PROFESSIONALS P JOIN TARGET_USER U ON U.USER_ID = P.USER_ID
            """;
    private static final String SCHEMA_SUMMARY = """
            SELECT 'Tables' OBJECT_TYPE, COUNT(*) TOTAL FROM USER_TABLES WHERE TABLE_NAME NOT LIKE 'BIN$%'
            UNION ALL SELECT 'Columns', COUNT(*) FROM USER_TAB_COLUMNS C JOIN USER_TABLES T
                 ON T.TABLE_NAME = C.TABLE_NAME WHERE T.TABLE_NAME NOT LIKE 'BIN$%'
            UNION ALL SELECT 'Indexes', COUNT(*) FROM USER_INDEXES WHERE TABLE_NAME NOT LIKE 'BIN$%'
            UNION ALL SELECT 'Foreign keys', COUNT(*) FROM USER_CONSTRAINTS
                 WHERE CONSTRAINT_TYPE = 'R' AND TABLE_NAME NOT LIKE 'BIN$%'
            UNION ALL SELECT 'Sequences', COUNT(*) FROM USER_SEQUENCES
            UNION ALL SELECT 'Triggers', COUNT(*) FROM USER_TRIGGERS
            """;
    private static final String TABLES = """
            SELECT TABLE_NAME FROM (
              SELECT TABLE_NAME FROM USER_TABLES WHERE TABLE_NAME NOT LIKE 'BIN$%' ORDER BY TABLE_NAME
            ) WHERE ROWNUM <= 101
            """;
    private static final String COLUMNS = """
            SELECT COLUMN_NAME, DATA_TYPE, DATA_LENGTH, NULLABLE FROM (
              SELECT C.COLUMN_NAME, C.DATA_TYPE, C.DATA_LENGTH, C.NULLABLE
              FROM USER_TAB_COLUMNS C JOIN USER_TABLES T ON T.TABLE_NAME = C.TABLE_NAME
              WHERE C.TABLE_NAME = ? AND C.TABLE_NAME NOT LIKE 'BIN$%' ORDER BY C.COLUMN_ID
            ) WHERE ROWNUM <= 101
            """;

    private final JdbcTemplate jdbc;
    private final AdminSecurityAuditService audit;
    private final boolean enabled;
    private final String fixtureIdentity;

    public AdminDatabaseWorkspaceService(JdbcTemplate jdbc, AdminSecurityAuditService audit,
            @Value("${KU_ADMIN_DATABASE_WORKSPACE_ENABLED:false}") boolean enabled,
            @Value("${E2E_FLOW_AUTH_ENV:}") String environment,
            @Value("${E2E_FLOW_AUTH_IDENTITIES:}") String fixtureIdentity) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.enabled = enabled && "staging".equalsIgnoreCase(environment == null ? "" : environment.trim());
        this.fixtureIdentity = fixtureIdentity == null ? "" : fixtureIdentity.trim().toLowerCase(Locale.ROOT);
    }

    public boolean enabled() {
        return enabled;
    }

    // Do not hold a read transaction across the mandatory REQUIRES_NEW audit.
    // Each fixed SELECT is a complete statement; JdbcTemplate releases its
    // connection before the audit obtains one, avoiding pool starvation.
    public QueryResult run(String actorUserId, String preset, String table) {
        if (!enabled) throw new ApiException(HttpStatus.NOT_FOUND, "Database workspace is unavailable");
        if (actorUserId == null || actorUserId.isBlank())
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator identity required");

        if (preset == null || !List.of("FIXTURE_PROFILES", "SCHEMA_SUMMARY", "TABLE_INVENTORY", "TABLE_COLUMNS").contains(preset)) {
            record(actorUserId, "INVALID_PRESET", "FAILURE", 400, 0, false);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Select a supported database query");
        }

        String sql;
        List<String> columns;
        String parameter = null;
        switch (preset) {
            case "FIXTURE_PROFILES" -> {
                if (!fixtureIdentity.matches("^[^\\s@,]+@[^\\s@,]+\\.[^\\s@,]+$")
                        || fixtureIdentity.length() > 254 || table != null && !table.isBlank()) {
                    record(actorUserId, preset, "FAILURE", 400, 0, false);
                    throw new ApiException(HttpStatus.BAD_REQUEST, "One configured staging fixture identity is required");
                }
                sql = FIXTURE_PROFILES;
                columns = List.of("Profile", "Total");
                parameter = fixtureIdentity;
            }
            case "SCHEMA_SUMMARY" -> {
                if (table != null && !table.isBlank()) {
                    record(actorUserId, preset, "FAILURE", 400, 0, false);
                    throw new ApiException(HttpStatus.BAD_REQUEST, "This preset does not accept a table parameter");
                }
                sql = SCHEMA_SUMMARY;
                columns = List.of("Object", "Total");
            }
            case "TABLE_INVENTORY" -> {
                if (table != null && !table.isBlank()) {
                    record(actorUserId, preset, "FAILURE", 400, 0, false);
                    throw new ApiException(HttpStatus.BAD_REQUEST, "This preset does not accept a table parameter");
                }
                sql = TABLES;
                columns = List.of("Table");
            }
            case "TABLE_COLUMNS" -> {
                String normalized = table == null ? "" : table.trim();
                if (!normalized.matches("[A-Za-z][A-Za-z0-9_$#]{0,127}") || normalized.toUpperCase(Locale.ROOT).startsWith("BIN$")) {
                    record(actorUserId, preset, "FAILURE", 400, 0, false);
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Select a valid schema table");
                }
                sql = COLUMNS;
                columns = List.of("Column", "Data type", "Length (bytes)", "Nullable");
                parameter = normalized;
            }
            default -> throw new IllegalStateException("Unsupported query preset");
        }

        final String bound = parameter;
        final List<String> projection = columns;
        List<List<Object>> rows;
        try {
            rows = jdbc.query(sql, ps -> {
                ps.setQueryTimeout(TIMEOUT_SECONDS);
                ps.setMaxRows(LIMIT + 1);
                if (bound != null) ps.setString(1, bound);
            }, rs -> {
                List<List<Object>> result = new ArrayList<>();
                while (rs.next() && result.size() <= LIMIT) {
                    List<Object> row = new ArrayList<>();
                    for (int i = 1; i <= projection.size(); i++) row.add(rs.getObject(i));
                    result.add(Collections.unmodifiableList(row));
                }
                return result;
            });
        } catch (DataAccessException failure) {
            record(actorUserId, preset, "FAILURE", 503, 0, false);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Database diagnostic query did not complete");
        }
        if (rows == null) {
            record(actorUserId, preset, "FAILURE", 503, 0, false);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Database diagnostic query did not complete");
        }
        boolean truncated = rows.size() > LIMIT;
        List<List<Object>> bounded = List.copyOf(rows.subList(0, Math.min(LIMIT, rows.size())));
        // Fail closed if the independent audit insert cannot be recorded:
        // do not return diagnostic data without its audit event.
        record(actorUserId, preset, "SUCCESS", 200, bounded.size(), truncated);
        return new QueryResult(preset, columns, bounded, truncated, LIMIT, true, Instant.now().toString());
    }

    private void record(String actor, String preset, String result, int status, int count, boolean truncated) {
        try {
            audit.recordDatabaseQuery(actor, preset, result, status, count, truncated);
        } catch (RuntimeException error) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Database diagnostic audit is unavailable");
        }
    }

    public record QueryResult(String preset, List<String> columns, List<List<Object>> rows,
                              boolean truncated, int limit, boolean readOnly, String checkedAt) {}
}
