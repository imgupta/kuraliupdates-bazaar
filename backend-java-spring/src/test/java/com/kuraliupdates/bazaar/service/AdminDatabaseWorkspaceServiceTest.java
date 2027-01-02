package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminDatabaseWorkspaceServiceTest {
    private JdbcTemplate jdbc;
    private AdminSecurityAuditService audit;
    private AdminDatabaseWorkspaceService service;

    @BeforeEach
    void isolatedFixture() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=Oracle;DB_CLOSE_DELAY=-1"));
        jdbc.execute("CREATE TABLE USERS (USER_ID VARCHAR2(64), EMAIL VARCHAR2(255))");
        jdbc.execute("CREATE TABLE SELLERS (USER_ID VARCHAR2(64))");
        jdbc.execute("CREATE TABLE DELIVERY_AGENTS (USER_ID VARCHAR2(64))");
        jdbc.execute("CREATE TABLE DAILY_HELP_PROFESSIONALS (USER_ID VARCHAR2(64))");
        jdbc.execute("CREATE TABLE USER_TABLES (TABLE_NAME VARCHAR2(128))");
        jdbc.execute("CREATE TABLE USER_TAB_COLUMNS (TABLE_NAME VARCHAR2(128), COLUMN_ID NUMBER, COLUMN_NAME VARCHAR2(128), DATA_TYPE VARCHAR2(128), DATA_LENGTH NUMBER, NULLABLE VARCHAR2(1))");
        jdbc.execute("CREATE TABLE USER_INDEXES (TABLE_NAME VARCHAR2(128))");
        jdbc.execute("CREATE TABLE USER_CONSTRAINTS (TABLE_NAME VARCHAR2(128), CONSTRAINT_TYPE VARCHAR2(1))");
        jdbc.execute("CREATE TABLE USER_SEQUENCES (SEQUENCE_NAME VARCHAR2(128))");
        jdbc.execute("CREATE TABLE USER_TRIGGERS (TRIGGER_NAME VARCHAR2(128))");
        jdbc.update("INSERT INTO USERS VALUES (?,?)", "qa", "qa@example.invalid");
        jdbc.update("INSERT INTO USERS VALUES (?,?)", "unrelated", "other@example.invalid");
        jdbc.update("INSERT INTO SELLERS VALUES (?)", "qa");
        jdbc.update("INSERT INTO SELLERS VALUES (?)", "unrelated");
        jdbc.update("INSERT INTO DELIVERY_AGENTS VALUES (?)", "qa");
        jdbc.update("INSERT INTO DAILY_HELP_PROFESSIONALS VALUES (?)", "qa");
        jdbc.update("INSERT INTO USER_TABLES VALUES (?)", "USERS");
        jdbc.update("INSERT INTO USER_TAB_COLUMNS VALUES (?,?,?,?,?,?)", "USERS", 1, "USER_ID", "VARCHAR2", 64, "N");
        jdbc.update("INSERT INTO USER_TABLES VALUES (?)", "flyway_schema_history");
        jdbc.update("INSERT INTO USER_TAB_COLUMNS VALUES (?,?,?,?,?,?)", "flyway_schema_history", 1, "version", "VARCHAR2", 50, "Y");
        audit = mock(AdminSecurityAuditService.class);
        service = new AdminDatabaseWorkspaceService(jdbc, audit, true, "staging", "qa@example.invalid");
    }

    @Test
    void fixtureCountsOnlyTheConfiguredIdentityAndAuditsThePreset() {
        var result = service.run("admin", "FIXTURE_PROFILES", null);
        assertEquals(4, result.rows().size());
        assertTrue(result.readOnly());
        assertFalse(result.truncated());
        for (var row : result.rows()) assertEquals(1L, ((Number) row.get(1)).longValue());
        assertFalse(result.toString().contains("qa@example.invalid"));
        assertFalse(result.toString().contains("unrelated"));
        verify(audit).recordDatabaseQuery("admin", "FIXTURE_PROFILES", "SUCCESS", 200, 4, false);
    }

    @Test
    void metadataIsBoundAndBoundedWithoutExposingRecordValues() {
        var result = service.run("admin", "TABLE_COLUMNS", "USERS");
        assertEquals(1, result.rows().size());
        assertEquals("USER_ID", result.rows().getFirst().getFirst());
        assertEquals(64L, ((Number) result.rows().getFirst().get(2)).longValue());
        var summary = service.run("admin", "SCHEMA_SUMMARY", null);
        assertEquals(6, summary.rows().size());
        assertEquals("Tables", summary.rows().getFirst().getFirst());
        assertEquals(2L, ((Number) summary.rows().getFirst().get(1)).longValue());
        assertEquals("version", service.run("admin", "TABLE_COLUMNS", "flyway_schema_history").rows().getFirst().getFirst());
        for (int i = 0; i < 110; i++) jdbc.update("INSERT INTO USER_TABLES VALUES (?)", "TABLE_" + i);
        var inventory = service.run("admin", "TABLE_INVENTORY", null);
        assertEquals(100, inventory.rows().size());
        assertTrue(inventory.truncated());
        verify(audit).recordDatabaseQuery("admin", "TABLE_INVENTORY", "SUCCESS", 200, 100, true);
    }

    @Test
    void releasesTheReadConnectionBeforeTheIndependentAudit() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(((DriverManagerDataSource) jdbc.getDataSource()).getUrl());
        config.setMaximumPoolSize(1);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(1000);
        try (HikariDataSource pool = new HikariDataSource(config)) {
            var pooledJdbc = new JdbcTemplate(pool);
            new ResourceDatabasePopulator(new ClassPathResource("db/migration/V44__admin_security_audit_events.sql"))
                    .execute(pool);
            var tx = new TransactionInterceptor(new DataSourceTransactionManager(pool),
                    new AnnotationTransactionAttributeSource());
            // Real V44 audit schema and transaction proxies, not a mocked audit.
            // The pre-fix outer read transaction holds the only connection,
            // causing the REQUIRES_NEW audit to time out and fail the request.
            var auditProxy = new ProxyFactory(new AdminSecurityAuditService(pooledJdbc));
            auditProxy.addAdvice(tx);
            var target = new AdminDatabaseWorkspaceService(pooledJdbc,
                    (AdminSecurityAuditService) auditProxy.getProxy(), true, "staging", "qa@example.invalid");
            var proxy = new ProxyFactory(target);
            proxy.addAdvice(tx);
            var result = ((AdminDatabaseWorkspaceService) proxy.getProxy()).run("admin", "TABLE_INVENTORY", null);
            assertEquals(2, result.rows().size());
            assertEquals(0, pool.getHikariPoolMXBean().getActiveConnections());
            assertEquals(1, pooledJdbc.queryForObject("SELECT COUNT(*) FROM SECURITY_AUDIT_EVENTS " +
                    "WHERE ACTOR_USER_ID='admin' AND EVENT_CATEGORY='ADMIN_DATABASE_QUERY' " +
                    "AND ACTION='TABLE_INVENTORY' AND OUTCOME='SUCCESS' AND HTTP_STATUS=200 " +
                    "AND DETAILS='rows=2;truncated=false' AND ACTOR_EMAIL IS NULL AND TARGET_ID IS NULL", Integer.class));
        }
    }

    @Test
    void rejectsArbitrarySqlAndInvalidTableParameter() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.run("admin", "SELECT * FROM USERS", null)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.run("admin", "TABLE_COLUMNS", "USERS UNION SELECT PASSWORD FROM SECRET")).getStatus());
        verify(audit).recordDatabaseQuery("admin", "INVALID_PRESET", "FAILURE", 400, 0, false);
        verify(audit).recordDatabaseQuery("admin", "TABLE_COLUMNS", "FAILURE", 400, 0, false);
    }

    @Test
    void disabledOutsideStagingAndFailsClosedWhenAuditUnavailable() {
        var noQuery = mock(JdbcTemplate.class);
        var noAudit = mock(AdminSecurityAuditService.class);
        var production = new AdminDatabaseWorkspaceService(noQuery, noAudit, true, "production", "qa@example.invalid");
        var disabled = new AdminDatabaseWorkspaceService(noQuery, noAudit, false, "staging", "qa@example.invalid");
        for (var unavailable : java.util.List.of(production, disabled)) {
            assertFalse(unavailable.enabled());
            assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class,
                    () -> unavailable.run("admin", "TABLE_INVENTORY", null)).getStatus());
        }
        verifyNoInteractions(noQuery, noAudit);
        doThrow(new DataAccessResourceFailureException("synthetic audit failure"))
                .when(audit).recordDatabaseQuery("admin", "FIXTURE_PROFILES", "SUCCESS", 200, 4, false);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ApiException.class,
                () -> service.run("admin", "FIXTURE_PROFILES", null)).getStatus());
    }
}
