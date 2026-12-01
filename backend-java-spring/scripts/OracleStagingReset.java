import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One-time destructive reset for the dedicated KuraliUpdates Oracle staging schema.
 * Requires explicit confirmation and exact expected schema/database/service values.
 * Drops tables owned by the connected schema only; it never drops the schema or database.
 * Oracle DDL commits implicitly, so a failed run may leave a partially emptied schema.
 */
public final class OracleStagingReset {
    private static final String CONFIRMATION = "DROP_ALL_TABLES_IN_STAGING";

    private OracleStagingReset() { }

    public static void main(String[] args) throws Exception {
        String jdbcUrl = required("ORACLE_JDBC_URL");
        String username = required("ORACLE_USERNAME");
        String password = requiredSecret("ORACLE_PASSWORD");
        String expectedSchema = required("KU_STAGING_EXPECTED_SCHEMA");
        String expectedDbName = required("KU_STAGING_EXPECTED_DB_NAME");
        String expectedService = required("KU_STAGING_EXPECTED_SERVICE");

        if (!jdbcUrl.toLowerCase(Locale.ROOT).startsWith("jdbc:oracle:")) {
            throw new IllegalStateException("ORACLE_JDBC_URL must be an Oracle JDBC URL.");
        }
        if (!CONFIRMATION.equals(required("KU_STAGING_RESET_CONFIRM"))) {
            throw new IllegalStateException("Explicit reset confirmation is missing.");
        }
        if (!username.equalsIgnoreCase(expectedSchema)) {
            throw new IllegalStateException(
                "ORACLE_USERNAME must match KU_STAGING_EXPECTED_SCHEMA."
            );
        }

        try (Connection connection = DriverManager.getConnection(jdbcUrl, username, password)) {
            connection.setAutoCommit(true);
            DatabaseIdentity identity = readIdentity(connection);
            requireMatch("schema", identity.schema(), expectedSchema);
            requireMatch("database name", identity.databaseName(), expectedDbName);
            requireMatch("service name", identity.serviceName(), expectedService);

            System.out.printf("Verified target: schema=%s, database=%s, service=%s%n",
                identity.schema(), identity.databaseName(), identity.serviceName());

            List<String> tables = readTableNames(connection);
            System.out.printf("Tables to drop: %d%n", tables.size());
            int dropped = 0;
            for (String table : tables) {
                String sql = "DROP TABLE " + quoteIdentifier(table)
                    + " CASCADE CONSTRAINTS PURGE";
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate(sql);
                    dropped++;
                    System.out.println("DROPPED " + table);
                } catch (Exception exception) {
                    System.err.printf("Stopped after %d drops; failed table %s: %s%n",
                        dropped, table, exception.getMessage());
                    throw exception;
                }
            }

            int remaining = countTables(connection);
            System.out.printf("Reset finished: dropped=%d, remainingTables=%d%n",
                dropped, remaining);
            if (remaining != 0) {
                throw new IllegalStateException("Oracle schema still contains tables.");
            }
        }
    }

    private static DatabaseIdentity readIdentity(Connection connection) throws Exception {
        String sql = """
            SELECT USER,
                   SYS_CONTEXT('USERENV', 'DB_NAME'),
                   SYS_CONTEXT('USERENV', 'SERVICE_NAME')
            FROM DUAL
            """;
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            if (!result.next()) {
                throw new IllegalStateException("Could not read Oracle connection identity.");
            }
            return new DatabaseIdentity(result.getString(1), result.getString(2),
                result.getString(3));
        }
    }

    private static List<String> readTableNames(Connection connection) throws Exception {
        List<String> tables = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT TABLE_NAME FROM USER_TABLES ORDER BY TABLE_NAME");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                tables.add(result.getString(1));
            }
        }
        return tables;
    }

    private static int countTables(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM USER_TABLES")) {
            result.next();
            return result.getInt(1);
        }
    }

    private static String quoteIdentifier(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    private static String requiredSecret(String name) {\n        String value = System.getenv(name);\n        if (value == null || value.isEmpty()) {\n            throw new IllegalStateException("Missing required environment variable: " + name);\n        }\n        return value;\n    }\n\n    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required environment variable: " + name);
        }
        return value.trim();
    }

    private static void requireMatch(String label, String actual, String expected) {
        if (actual == null || !actual.trim().equalsIgnoreCase(expected.trim())) {
            throw new IllegalStateException("Oracle " + label
                + " does not match the explicitly expected staging target.");
        }
    }

    private record DatabaseIdentity(String schema, String databaseName, String serviceName) { }
}
