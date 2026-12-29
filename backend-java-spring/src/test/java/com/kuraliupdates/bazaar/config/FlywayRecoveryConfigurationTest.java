package com.kuraliupdates.bazaar.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

import java.sql.SQLException;
import java.sql.SQLRecoverableException;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import org.flywaydb.core.api.MigrationState;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;

class FlywayRecoveryConfigurationTest {

    @Test
    void runsMigrationSynchronouslyOnTheCallingStartupThread() {
        Flyway flyway = mock(Flyway.class);
        MigrationInfoService infoService = mock(MigrationInfoService.class);
        when(flyway.info()).thenReturn(infoService);
        when(infoService.all()).thenReturn(new MigrationInfo[0]);

        FlywayRecoveryConfiguration.migrateSynchronously(flyway);

        verify(flyway).migrate();
    }

    @Test
    void propagatesMigrationFailureSoSpringBootStartupFails() {
        Flyway flyway = mock(Flyway.class);
        when(flyway.info()).thenThrow(new IllegalStateException("sensitive database details"));

        assertThrows(IllegalStateException.class,
                () -> FlywayRecoveryConfiguration.migrateSynchronously(flyway));
        verify(flyway, never()).migrate();
    }

    @Test
    void safeFailureSummaryIncludesJdbcCodesButNeverExceptionMessages() {
        SQLException sqlException = new SQLException("jdbc:oracle:thin password=do-not-log", "08001", 17002);
        RuntimeException failure = new RuntimeException("sensitive connection details", sqlException);

        String summary = FlywayRecoveryConfiguration.safeFailureSummary(failure);

        assertEquals("RuntimeException -> SQLException[sqlState=08001,vendorCode=17002]", summary);
        assertFalse(summary.contains("password"));
        assertFalse(summary.contains("sensitive"));
    }

    @Test
    void safeFailureSummaryTraversesJdbcNextExceptionAndSuppressedFailures() {
        SQLException root = new SQLException("connection attempt failed", "08001", 17002);
        SQLException oracle = new SQLException(
                "ORA-12514: listener does not currently know of service password=hidden",
                "08006", 12514);
        root.setNextException(oracle);
        root.addSuppressed(new IllegalStateException("sensitive private directory"));

        String summary = FlywayRecoveryConfiguration.safeFailureSummary(root);

        assertTrue(summary.contains("sqlState=08001,vendorCode=17002"));
        assertTrue(summary.contains("sqlState=08006,vendorCode=12514"));
        assertTrue(summary.contains("ORA-12514"));
        assertFalse(summary.contains("password=hidden"));
        assertFalse(summary.contains("sensitive private directory"));
    }

    @Test
    void safeFailureSummaryRetainsParserDetailAndRedactsSecretsAndUrls() {
        RuntimeException failure = new RuntimeException(
                "Unable to load wallet password=topsecret jdbc:oracle:thin:@example.invalid/service",
                new IllegalArgumentException("Length is too big: takes 111 bytes"));

        String summary = FlywayRecoveryConfiguration.safeFailureSummary(failure);

        assertEquals(true, summary.contains("Length is too big: takes 111 bytes"));
        assertFalse(summary.contains("topsecret"));
        assertFalse(summary.contains("example.invalid"));
        assertFalse(summary.contains("jdbc:oracle"));
        assertTrue(summary.contains("[REDACTED]"));
    }


    @Test
    void identifiesOracleSocketReadTimeoutAsTransientAndDoesNotRetryConstraintViolations() {
        SQLException oracleTimeout = new SQLException("Socket read timed out", "08006", 17002);
        RuntimeException wrappedTimeout = new RuntimeException("Flyway could not connect", oracleTimeout);
        SQLException uniqueConstraint = new SQLException("duplicate key", "23000", 1);

        assertTrue(FlywayRecoveryConfiguration.isTransientDatabaseConnectionFailure(wrappedTimeout));
        assertFalse(FlywayRecoveryConfiguration.isTransientDatabaseConnectionFailure(uniqueConstraint));
    }

    @Test
    void recognizesRecoverableOracleJdbcExceptions() {
        SQLRecoverableException recoverable = new SQLRecoverableException("connection lost", "08006", 17002);
        assertTrue(FlywayRecoveryConfiguration.isTransientDatabaseConnectionFailure(
                new RuntimeException("database unavailable", recoverable)));
    }

    @Test
    void repairsOnlyKnownFailedV30ThenMigrates() {
        Flyway flyway = mock(Flyway.class);
        MigrationInfoService infoService = mock(MigrationInfoService.class);
        MigrationInfo failedV30 = mock(MigrationInfo.class);
        when(flyway.info()).thenReturn(infoService);
        when(infoService.all()).thenReturn(new MigrationInfo[]{failedV30});
        when(failedV30.getState()).thenReturn(MigrationState.FAILED);
        when(failedV30.getVersion()).thenReturn(MigrationVersion.fromVersion("30"));

        FlywayRecoveryConfiguration.migrateWithKnownV30Recovery(flyway);

        verify(flyway).repair();
        verify(flyway).migrate();
    }

    @Test
    void refusesV77RepairWhenSchemaInspectionCannotConnect() throws Exception {
        Flyway flyway = mock(Flyway.class);
        MigrationInfoService info = mock(MigrationInfoService.class);
        MigrationInfo failed = mock(MigrationInfo.class);
        org.flywaydb.core.api.configuration.Configuration configuration =
                mock(org.flywaydb.core.api.configuration.Configuration.class);
        javax.sql.DataSource dataSource = mock(javax.sql.DataSource.class);
        when(flyway.info()).thenReturn(info);
        when(info.all()).thenReturn(new MigrationInfo[]{failed});
        when(failed.getState()).thenReturn(MigrationState.FAILED);
        when(failed.getVersion()).thenReturn(MigrationVersion.fromVersion("77"));
        when(flyway.getConfiguration()).thenReturn(configuration);
        when(configuration.getDataSource()).thenReturn(dataSource);
        when(dataSource.getConnection()).thenThrow(new SQLException("unavailable"));
        assertThrows(IllegalStateException.class,
                () -> FlywayRecoveryConfiguration.migrateWithKnownV30Recovery(flyway));
        verify(flyway, never()).repair();
        verify(flyway, never()).migrate();
    }

    @Test
    void doesNotRepairWhenThereAreNoFailedMigrations() {
        Flyway flyway = mock(Flyway.class);
        MigrationInfoService infoService = mock(MigrationInfoService.class);
        when(flyway.info()).thenReturn(infoService);
        when(infoService.all()).thenReturn(new MigrationInfo[0]);

        FlywayRecoveryConfiguration.migrateWithKnownV30Recovery(flyway);

        verify(flyway, never()).repair();
        verify(flyway).migrate();
    }

    @Test
    void refusesToRepairAnyOtherFailedMigration() {
        Flyway flyway = mock(Flyway.class);
        MigrationInfoService infoService = mock(MigrationInfoService.class);
        MigrationInfo failedV29 = mock(MigrationInfo.class);
        when(flyway.info()).thenReturn(infoService);
        when(infoService.all()).thenReturn(new MigrationInfo[]{failedV29});
        when(failedV29.getState()).thenReturn(MigrationState.FAILED);
        when(failedV29.getVersion()).thenReturn(MigrationVersion.fromVersion("29"));

        assertThrows(IllegalStateException.class,
                () -> FlywayRecoveryConfiguration.migrateWithKnownV30Recovery(flyway));

        verify(flyway, never()).repair();
        verify(flyway, never()).migrate();
    }
    @Test
    void freshBaselineAcceptsOnlyOracleToolsObjects() {
        var toolsOnly = java.util.Map.of(
                "DBTOOLS$EXECUTION_HISTORY", "TABLE",
                "DBTOOLS$EXECUTION_HISTORY_SEQ", "SEQUENCE");
        assertEquals(FlywayRecoveryConfiguration.FreshSchemaDisposition.EMPTY,
                FlywayRecoveryConfiguration.classifyFreshSchema(java.util.Map.of()));
        assertEquals(FlywayRecoveryConfiguration.FreshSchemaDisposition.TOOLS_ONLY,
                FlywayRecoveryConfiguration.classifyFreshSchema(toolsOnly));
        var populated = new java.util.HashMap<>(toolsOnly);
        populated.put("USERS", "TABLE");
        assertEquals(FlywayRecoveryConfiguration.FreshSchemaDisposition.UNEXPECTED,
                FlywayRecoveryConfiguration.classifyFreshSchema(populated));
        populated.put("flyway_schema_history:TABLE", "TABLE");
        assertEquals(FlywayRecoveryConfiguration.FreshSchemaDisposition.HAS_HISTORY,
                FlywayRecoveryConfiguration.classifyFreshSchema(populated));
        assertEquals(FlywayRecoveryConfiguration.FreshSchemaDisposition.UNEXPECTED,
                FlywayRecoveryConfiguration.classifyFreshSchema(
                        java.util.Map.of("DBTOOLS$EXECUTION_HISTORY", "VIEW")));
    }
}
