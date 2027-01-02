package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;


import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminDiagnosticsServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private AdminDiagnosticsService service;

    @org.junit.jupiter.api.AfterEach
    void onlyReads() {
        for (var invocation : mockingDetails(jdbc).getInvocations()) {
            assertTrue(List.of("queryForObject", "queryForList").contains(invocation.getMethod().getName()));
            assertTrue(invocation.getArgument(0, String.class).stripLeading().startsWith("SELECT "));
        }
    }

    @Test
    void reportsDatabaseIdentityCountsAndMigrationHistoryWithoutChangingData() {
        Timestamp installedOn = Timestamp.from(Instant.parse("2026-12-01T10:15:30Z"));
        when(jdbc.queryForObject(contains("CURRENT_SCHEMA"), eq(String.class))).thenReturn("KU");
        when(jdbc.queryForObject(contains("LOWER(EMAIL)"), eq(Long.class), any(Object[].class))).thenReturn(1L);
        when(jdbc.queryForObject(startsWith("SELECT COUNT(*) FROM "), eq(Long.class))).thenReturn(12L);
        when(jdbc.queryForList(contains("USER_TABLES"), eq(String.class))).thenReturn(List.of("FLYWAY_SCHEMA_HISTORY"));
        when(jdbc.queryForList(contains("FLYWAY_SCHEMA_HISTORY"))).thenReturn(List.of(
                Map.of("VERSION", "66", "DESCRIPTION", "billing", "SUCCESS", true, "INSTALLED_ON", installedOn)));
        when(jdbc.queryForList(contains("VERSION = '13'"), eq(Boolean.class))).thenReturn(List.of(true));

        Map<String, Object> result = service.getDiagnostics("admin@example.test");

        assertEquals("UP", ((Map<?, ?>) result.get("database")).get("status"));
        assertEquals("KU", ((Map<?, ?>) result.get("database")).get("schema"));
        assertEquals(true, ((Map<?, ?>) result.get("identityCheck")).get("currentAdminAccountPresent"));
        assertEquals("OK", ((Map<?, ?>) ((Map<?, ?>) result.get("tableCounts")).get("users")).get("status"));
        assertEquals("SUCCESS", ((Map<?, ?>) result.get("migrations")).get("v13Status"));
        Map<?, ?> migration = (Map<?, ?>) ((List<?>) ((Map<?, ?>) result.get("migrations")).get("latest")).get(0);
        assertEquals(12L, ((Map<?, ?>) ((Map<?, ?>) result.get("tableCounts")).get("users")).get("count"));
        assertEquals("billing", migration.get("description"));
        assertEquals(true, migration.get("success"));
        assertEquals("66", migration.get("version"));
        assertEquals(installedOn.toInstant().toString(), migration.get("installedOn"));
        assertEquals(true, result.get("readOnly"));
        assertTrue(result.containsKey("checkedAt"));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void degradesGracefullyWhenDatabaseAndMigrationHistoryAreUnavailable() {
        when(jdbc.queryForObject(contains("CURRENT_SCHEMA"), eq(String.class)))
                .thenThrow(new DataAccessResourceFailureException("database unavailable"));
        when(jdbc.queryForList(contains("USER_TABLES"), eq(String.class))).thenReturn(List.of("FLYWAY_SCHEMA_HISTORY"));
        when(jdbc.queryForList(contains("FLYWAY_SCHEMA_HISTORY")))
                .thenThrow(new DataAccessResourceFailureException("history unavailable"));

        Map<String, Object> result = service.getDiagnostics(null);

        assertEquals("READ_FAILED", ((Map<?, ?>) result.get("migrations")).get("historyReason"));
        assertFalse(result.toString().contains("unavailable"));
        assertEquals("DEGRADED", ((Map<?, ?>) result.get("database")).get("status"));
        assertEquals("UNKNOWN", ((Map<?, ?>) result.get("identityCheck")).get("currentAdminAccountPresent"));
        assertEquals("ERROR", ((Map<?, ?>) result.get("migrations")).get("historyStatus"));
        assertEquals("UNKNOWN", ((Map<?, ?>) result.get("migrations")).get("v13Status"));
        assertEquals(List.of(), ((Map<?, ?>) result.get("migrations")).get("latest"));
    }

    @Test
    void recordsIndividualTableCountFailuresWithoutFailingWholeDiagnosticResponse() {
        when(jdbc.queryForObject(contains("CURRENT_SCHEMA"), eq(String.class))).thenReturn("KU");
        when(jdbc.queryForObject(startsWith("SELECT COUNT(*) FROM "), eq(Long.class)))
                .thenThrow(new DataAccessResourceFailureException("table unavailable"));
        when(jdbc.queryForList(contains("USER_TABLES"), eq(String.class))).thenReturn(List.of("FLYWAY_SCHEMA_HISTORY"));
        when(jdbc.queryForList(contains("FLYWAY_SCHEMA_HISTORY"))).thenReturn(List.of());
        when(jdbc.queryForList(contains("VERSION = '13'"), eq(Boolean.class))).thenReturn(List.of());

        Map<String, Object> result = service.getDiagnostics("admin@example.test");

        Map<?, ?> counts = (Map<?, ?>) result.get("tableCounts");
        assertEquals("ERROR", ((Map<?, ?>) counts.get("users")).get("status"));
        assertNull(((Map<?, ?>) counts.get("users")).get("count"));
        assertEquals(counts.size(), ((List<?>) result.get("tableCountErrors")).size());
        assertTrue(((List<?>) result.get("tableCountErrors")).contains("users"));
        assertEquals("NOT_FOUND", ((Map<?, ?>) result.get("migrations")).get("v13Status"));
    }
}
