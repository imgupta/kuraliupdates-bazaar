package com.kuraliupdates.bazaar.config;

import java.sql.SQLException;
import java.sql.Connection;
import java.sql.Statement;
import java.sql.ResultSet;
import db.migration.V77__Require_immutable_role_profile_ownership;
import java.sql.SQLRecoverableException;
import java.sql.SQLTransientConnectionException;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;

/**
 * Runs Flyway synchronously as part of Spring Boot startup.
 *
 * Oracle connectivity and schema migrations must complete before the web
 * application is considered started. Transient connection failures receive
 * bounded retries; migration errors fail startup. The narrowly-scoped V30
 * recovery remains unchanged and is never broadened automatically.
 */
@Configuration
public class FlywayRecoveryConfiguration {
    private static final Logger log = LoggerFactory.getLogger(FlywayRecoveryConfiguration.class);
    private static final String RECOVERABLE_VERSION = "30";
    private static final String RECOVERABLE_V77 = "77";
    private static final int MAX_MIGRATION_ATTEMPTS = 4;
    private static final long[] RETRY_BACKOFF_MILLIS = {3_000L, 8_000L, 15_000L};

    @Bean
    FlywayMigrationStrategy flywayMigrationStrategy(
            @Value("${ku.flyway.fresh-tools-baseline-enabled:false}") boolean enabled) {
        return flyway -> migrateWithTransientRetry(flyway, enabled);
    }

    static void migrateSynchronously(Flyway flyway) {
        migrateWithTransientRetry(flyway);
        log.info("Flyway startup migration completed; database initialization succeeded.");
    }

    /**
     * Summarize exception types and JDBC diagnostic codes without logging
     * exception messages, which may contain connection details or secrets.
     */
    static String safeFailureSummary(Throwable failure) {
        List<String> causes = new ArrayList<>();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Throwable> pending = new ArrayDeque<>();
        if (failure != null) {
            pending.addLast(failure);
        }
        while (!pending.isEmpty() && causes.size() < 12) {
            Throwable current = pending.removeFirst();
            if (!seen.add(current)) {
                continue;
            }

            String description = current.getClass().getSimpleName();
            if (current instanceof SQLException sqlException) {
                description += "[sqlState=" + sqlException.getSQLState()
                        + ",vendorCode=" + sqlException.getErrorCode() + "]";
                // JDBC drivers frequently attach the actionable Oracle/TLS
                // diagnostic through SQLException.getNextException(), not
                // Throwable.getCause(). Include it without exposing raw URLs
                // or credentials.
                SQLException next = sqlException.getNextException();
                if (next != null && !seen.contains(next)) {
                    pending.addLast(next);
                }
            }
            String safeMessage = sanitizeFailureMessage(current.getMessage());
            if (!safeMessage.isBlank()) {
                description += "[detail=" + safeMessage + "]";
            }
            causes.add(description);

            Throwable cause = current.getCause();
            if (cause != null && !seen.contains(cause)) {
                pending.addLast(cause);
            }
            for (Throwable suppressed : current.getSuppressed()) {
                if (suppressed != null && !seen.contains(suppressed)) {
                    pending.addLast(suppressed);
                }
            }
        }
        return causes.isEmpty() ? "Unknown" : String.join(" -> ", causes);
    }

    /**
     * Retain useful parser/driver diagnostics while removing common credential
     * and connection-string patterns. Messages are bounded to keep logs safe.
     */
    static String sanitizeFailureMessage(String message) {
        if (message == null || message.isBlank()) {
            return "";
        }
        String safe = message
                .replaceAll("(?i)(password|passwd|pwd|token|secret|credential)(\\s*[=:]\\s*)[^\\s,;]+",
                        "$1$2[REDACTED]")
                .replaceAll("(?i)jdbc:[^\\s,;]+", "[JDBC_URL_REDACTED]")
                .replaceAll("(?i)https?://[^\\s,;]+", "[URL_REDACTED]")
                .replaceAll("(?i)(wallet|keystore|truststore)(\\s*[=:]\\s*)[^\\s,;]+",
                        "$1$2[PATH_REDACTED]");
        safe = safe.replaceAll("[\\r\\n\\t]+", " ").trim();
        // Only retain known technical diagnostics; generic exception text can
        // contain arbitrary configuration or application data.
        if (!safe.matches("(?is).*(ASN.?1|length is too big|unable to initialize|network adapter|ORA-[0-9]{4,5}|SQLRecoverableException|keystore|truststore|wallet).*")) {
            return "";
        }
        return safe.length() > 240 ? safe.substring(0, 240) + "..." : safe;
    }


    /**
     * Oracle Autonomous Database can intermittently time out during JDBC/TLS
     * authentication. Retry only connection/transport failures; never retry
     * SQL migration errors such as constraint violations or invalid DDL.
     */
    static void migrateWithTransientRetry(Flyway flyway) {
        migrateWithTransientRetry(flyway, false);
    }

    static void migrateWithTransientRetry(Flyway flyway, boolean enabled) {
        for (int attempt = 1; ; attempt++) {
            try {
                if (enabled) baselineToolsOnlySchema(flyway);
                migrateWithKnownV30Recovery(flyway);
                if (attempt > 1) {
                    log.info("Flyway migration recovered after {} attempts.", attempt);
                }
                return;
            } catch (RuntimeException failure) {
                if (attempt >= MAX_MIGRATION_ATTEMPTS || !isTransientDatabaseConnectionFailure(failure)) {
                    throw failure;
                }
                long delay = RETRY_BACKOFF_MILLIS[attempt - 1];
                log.warn("Transient Oracle connection failure during Flyway startup (attempt {}/{}). Retrying in {} ms. Safe cause summary: {}",
                        attempt, MAX_MIGRATION_ATTEMPTS, delay, safeFailureSummary(failure));
                try {
                    TimeUnit.MILLISECONDS.sleep(delay);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted while waiting to retry Flyway startup", interrupted);
                }
            }
        }
    }

    static boolean isTransientDatabaseConnectionFailure(Throwable failure) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Throwable> pending = new ArrayDeque<>();
        if (failure != null) pending.add(failure);
        while (!pending.isEmpty()) {
            Throwable current = pending.removeFirst();
            if (!seen.add(current)) continue;
            if (current instanceof SQLRecoverableException
                    || current instanceof SQLTransientConnectionException
                    || current instanceof java.net.SocketTimeoutException
                    || current instanceof java.net.ConnectException
                    || current instanceof java.net.SocketException) {
                return true;
            }
            if (current instanceof SQLException sql) {
                String state = sql.getSQLState();
                if (state != null && state.startsWith("08")) return true;
                SQLException next = sql.getNextException();
                if (next != null && !seen.contains(next)) pending.addLast(next);
            }
            if (current instanceof IOException) return true;
            if (current.getCause() != null && !seen.contains(current.getCause())) {
                pending.addLast(current.getCause());
            }
            for (Throwable suppressed : current.getSuppressed()) {
                if (suppressed != null && !seen.contains(suppressed)) pending.addLast(suppressed);
            }
        }
        return false;
    }

    enum FreshSchemaDisposition { EMPTY, TOOLS_ONLY, HAS_HISTORY, UNEXPECTED }

    static FreshSchemaDisposition classifyFreshSchema(java.util.Map<String, String> objects) {
        if (objects.isEmpty()) return FreshSchemaDisposition.EMPTY;
        if (objects.containsKey("flyway_schema_history:TABLE")) return FreshSchemaDisposition.HAS_HISTORY;
        if ("TABLE".equals(objects.get("DBTOOLS$EXECUTION_HISTORY"))
                && objects.entrySet().stream().allMatch(entry ->
                (entry.getKey().equals("DBTOOLS$EXECUTION_HISTORY") && entry.getValue().equals("TABLE"))
                || (entry.getKey().equals("DBTOOLS$EXECUTION_HISTORY_SEQ") && entry.getValue().equals("SEQUENCE")))) {
            return FreshSchemaDisposition.TOOLS_ONLY;
        }
        return FreshSchemaDisposition.UNEXPECTED;
    }

    static void baselineToolsOnlySchema(Flyway flyway) {
        java.util.Map<String, String> objects = new java.util.HashMap<>();
        try (Connection connection = flyway.getConfiguration().getDataSource().getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT OBJECT_NAME, OBJECT_TYPE FROM USER_OBJECTS
                     WHERE OBJECT_TYPE IN ('TABLE','SEQUENCE','VIEW','MATERIALIZED VIEW',
                       'TRIGGER','PROCEDURE','FUNCTION','PACKAGE','SYNONYM','TYPE')
                     """)) {
            while (result.next()) {
                String name = result.getString(1);
                String type = result.getString(2);
                objects.put(name.equals("flyway_schema_history") ? name + ":" + type : name, type);
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Fresh-schema inspection failed; baseline was not performed.", failure);
        }
        FreshSchemaDisposition disposition = classifyFreshSchema(objects);
        if (disposition == FreshSchemaDisposition.EMPTY || disposition == FreshSchemaDisposition.HAS_HISTORY) return;
        if (disposition != FreshSchemaDisposition.TOOLS_ONLY
                || !"0".equals(flyway.getConfiguration().getBaselineVersion().getVersion())) {
            throw new IllegalStateException("Fresh-schema baseline refused: unexpected objects or baseline version.");
        }
        log.warn("Oracle tools-only schema verified; creating Flyway baseline at version 0 before V1.");
        flyway.baseline();
    }

    static void migrateWithKnownV30Recovery(Flyway flyway) {
        List<MigrationInfo> failedMigrations = Arrays.stream(flyway.info().all())
                .filter(info -> info.getState() == MigrationState.FAILED)
                .collect(Collectors.toList());

        if (!failedMigrations.isEmpty()) {
            boolean onlyKnownV30Failure = failedMigrations.size() == 1
                    && failedMigrations.get(0).getVersion() != null
                    && RECOVERABLE_VERSION.equals(failedMigrations.get(0).getVersion().getVersion());

            boolean onlyKnownV77Failure = failedMigrations.size() == 1
                    && failedMigrations.get(0).getVersion() != null
                    && RECOVERABLE_V77.equals(failedMigrations.get(0).getVersion().getVersion());
            if (onlyKnownV77Failure) {
                try (Connection connection = flyway.getConfiguration().getDataSource().getConnection()) {
                    V77__Require_immutable_role_profile_ownership.verifyRepairableSchema(connection);
                } catch (SQLException failure) {
                    throw new IllegalStateException("Unable to verify failed V77 schema; automatic repair was not performed.", failure);
                }
                log.warn("Verified failed V77 schema. Removing only the approved failed history entry and rerunning pending migrations.");
                flyway.repair();
            } else if (!onlyKnownV30Failure) {
                String versions = failedMigrations.stream()
                        .map(info -> info.getVersion() == null ? "repeatable" : info.getVersion().getVersion())
                        .collect(Collectors.joining(", "));
                throw new IllegalStateException(
                        "Flyway startup found failed migration(s) outside the approved V30 recovery scope: "
                                + versions + ". Automatic repair was not performed.");
            } else {
            log.warn("Detected the known failed Flyway V30 migration. Repairing its failed schema-history entry "
                    + "and rerunning the corrected, idempotent V30 migration.");
            flyway.repair();
            }
        }

        flyway.migrate();
    }
}
