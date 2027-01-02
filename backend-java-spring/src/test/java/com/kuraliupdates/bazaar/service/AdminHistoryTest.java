package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

public class AdminHistoryTest {
    private final JdbcTemplate db = new JdbcTemplate(new DriverManagerDataSource(
            "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=Oracle;DB_CLOSE_DELAY=-1"));
    public static String context(String namespace, String attribute) { return "FIXTURE"; }

    @BeforeEach void setup() {
        db.execute("CREATE ALIAS SYS_CONTEXT FOR 'com.kuraliupdates.bazaar.service.AdminHistoryTest.context'");
        db.execute("CREATE VIEW USER_TABLES AS SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA='PUBLIC' AND TABLE_TYPE='BASE TABLE'");
    }

    @SuppressWarnings("unchecked")
    private Map<String,Object> history() {
        return (Map<String,Object>) new AdminDiagnosticsService(db).getDiagnostics(null).get("migrations");
    }

    @Test void oracleQuotedHistory() {
        db.execute("""
                CREATE TABLE "flyway_schema_history" ("installed_rank" INT, "version" VARCHAR,
                "description" VARCHAR, "installed_on" TIMESTAMP, "success" NUMBER(1))
                """);
        for (int i=13; i<=24; i++) db.update("INSERT INTO \"flyway_schema_history\" VALUES (?,?,'fixture',CURRENT_TIMESTAMP,?)",i,""+i,i==24?0:1);
        var result = history();
        assertEquals("OK",result.get("historyStatus"));
        assertEquals("SUCCESS",result.get("v13Status"));
        var latest = (List<?>) result.get("latest");
        assertEquals(10,latest.size());
        var first = (Map<?,?>) latest.getFirst();
        assertEquals("24",first.get("version"));
        assertEquals(false,first.get("success"));
        assertNotNull(first.get("installedOn"));
    }

    @Test void unquotedHistory() {
        db.execute("CREATE TABLE FLYWAY_SCHEMA_HISTORY (INSTALLED_RANK INT, VERSION VARCHAR, DESCRIPTION VARCHAR, INSTALLED_ON TIMESTAMP, SUCCESS NUMBER(1))");
        assertEquals("NOT_FOUND",history().get("v13Status"));
        db.execute("INSERT INTO FLYWAY_SCHEMA_HISTORY VALUES(1,'13','fixture',CURRENT_TIMESTAMP,0)");
        assertEquals("FAILED",history().get("v13Status"));
    }

    private void error(String reason) {
        assertEquals(Map.of("historyStatus","ERROR","historyReason",reason,"latest",List.of(),"v13Status","UNKNOWN"),history());
    }

    @Test void absentInvalidAndAmbiguous() {
        error("NOT_FOUND");
        db.execute("CREATE TABLE FLYWAY_SCHEMA_HISTORY (PRIVATE_FIXTURE INT)");
        error("READ_FAILED");
        db.execute("CREATE TABLE \"flyway_schema_history\" (PRIVATE_FIXTURE INT)");
        error("AMBIGUOUS");
    }

    @Test void differentCurrentSchemaCannotEstablishAbsence() {
        db.execute("DROP ALIAS SYS_CONTEXT");
        db.execute("CREATE ALIAS SYS_CONTEXT FOR 'com.kuraliupdates.bazaar.service.AdminHistoryTest.differentSchema'");
        error("SCHEMA_MISMATCH");
    }

    public static String differentSchema(String namespace, String attribute) { return attribute; }

    @Test void metadataUnavailableIsNotAbsence() {
        db.execute("DROP VIEW USER_TABLES");
        error("READ_FAILED");
    }
}
