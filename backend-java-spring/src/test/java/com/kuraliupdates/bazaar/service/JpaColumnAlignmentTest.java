package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.*;
import jakarta.persistence.Column;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.dao.DataIntegrityViolationException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class JpaColumnAlignmentTest {
    @Test
    void mappingsMatchKnownForwardMigrationContracts() throws Exception {
        assertFalse(column(ProductEntity.class, "taxPriceMode").nullable());
        assertEquals(16, column(ProductEntity.class, "taxPriceMode").length());
        assertFalse(column(SellerEntity.class, "status").nullable());
        assertFalse(column(SellerEntity.class, "gstVerificationStatus").nullable());
        assertFalse(column(SellerEntity.class, "fssaiVerificationStatus").nullable());
        assertFalse(column(UserEntity.class, "accountStatus").nullable());
        assertEquals(150, column(DeliveryAgentEntity.class, "fullName").length());
        assertEquals(30, column(DeliveryAgentEntity.class, "phone").length());
    }

    @Test
    void sellerConstructorsMatchUnsubmittedComplianceDefaultsWithoutOverridingExplicitStatus() {
        var fromBuilder = SellerEntity.builder().build();
        var fromConstructor = new SellerEntity();
        for (var seller : new SellerEntity[]{fromBuilder, fromConstructor}) {
            assertEquals("NOT_SUBMITTED", seller.getGstVerificationStatus());
            assertEquals("NOT_SUBMITTED", seller.getFssaiVerificationStatus());
        }
        var pending = SellerEntity.builder()
                .gstVerificationStatus("PENDING").fssaiVerificationStatus("PENDING").build();
        assertEquals("PENDING", pending.getGstVerificationStatus());
        assertEquals("PENDING", pending.getFssaiVerificationStatus());
    }

    @Test
    void explicitNullDoesNotReceiveOracleDefaultAndEntityCreatesUnconfiguredValue() throws Exception {
        // Synthetic Oracle-mode JDBC fixture: replay the checked-in V67 ALTER
        // against an isolated minimal PRODUCTS table, not a live database.
        var db = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=Oracle;DB_CLOSE_DELAY=-1"));
        db.execute("CREATE TABLE PRODUCTS (PRODUCT_ID VARCHAR2(64) PRIMARY KEY)");
        try (var stream = getClass().getResourceAsStream("/db/migration/V67__order_financial_snapshot_foundation.sql")) {
            assertNotNull(stream);
            String migration = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            String add = migration.substring(migration.indexOf("ALTER TABLE PRODUCTS ADD ("), migration.indexOf("ALTER TABLE PRODUCTS ADD CONSTRAINT"));
            db.execute(add.trim().replaceFirst(";\\s*$", ""));
        }
        assertThrows(DataIntegrityViolationException.class, () -> db.update(
                "INSERT INTO PRODUCTS (PRODUCT_ID, TAX_PRICE_MODE) VALUES (?, NULL)", "NULL-FIXTURE"));
        db.update("INSERT INTO PRODUCTS (PRODUCT_ID, TAX_PRICE_MODE) VALUES (?, ?)", "ENTITY-FIXTURE",
                ProductEntity.builder().build().getTaxPriceMode());
        assertEquals("UNCONFIGURED", db.queryForObject(
                "SELECT TAX_PRICE_MODE FROM PRODUCTS WHERE PRODUCT_ID=?", String.class, "ENTITY-FIXTURE"));
    }

    private Column column(Class<?> type, String field) throws Exception {
        return type.getDeclaredField(field).getAnnotation(Column.class);
    }
}
