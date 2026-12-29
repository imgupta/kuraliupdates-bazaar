package db.migration;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class FreshOracleFoundationTest {
    @Test
    void foundationCreatesDependenciesBeforeV14WithoutDestructiveDdl() throws Exception {
        String sql;
        try (InputStream in = getClass().getResourceAsStream("/db/migration/V1__fresh_oracle_foundation.sql")) {
            assertNotNull(in);
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String ddl = sql.replaceAll("(?m)^--.*$", "");
        Matcher matcher = Pattern.compile("(?i)\\bCREATE\\s+TABLE\\s+(\\w+)").matcher(ddl);
        Set<String> tables = matcher.results().map(m -> m.group(1)).collect(Collectors.toSet());
        assertEquals(Set.of("SELLERS", "PRODUCTS", "BILL_DISCOUNTS", "COUPONS",
                "DELIVERY_AGENTS", "USERS", "USER_ADDRESSES", "ORDERS", "ORDER_ITEMS",
                "NEGOTIATION_CHATS", "CHAT_MESSAGES", "AUTH_OTPS", "USER_SESSIONS",
                "SEARCH_TRENDS", "DAILY_HELP_SERVICES", "DAILY_HELP_PROFESSIONALS",
                "DAILY_HELP_BOOKINGS", "DAILY_HELP_PROFESSIONAL_SLOTS"), tables);
        assertTrue(ddl.indexOf("CREATE TABLE SELLERS") < ddl.indexOf("CREATE TABLE PRODUCTS"));
        assertTrue(ddl.indexOf("CREATE TABLE PRODUCTS") < ddl.indexOf("CREATE TABLE NEGOTIATION_CHATS"));
        assertTrue(ddl.indexOf("CREATE TABLE NEGOTIATION_CHATS") < ddl.indexOf("CREATE TABLE CHAT_MESSAGES"));
        assertFalse(Pattern.compile("(?i)\\b(DROP|TRUNCATE)\\s+TABLE\\b").matcher(ddl).find());
        assertFalse(Pattern.compile("(?i)\\bDELETE\\s+FROM\\b").matcher(ddl).find());
    }
}
