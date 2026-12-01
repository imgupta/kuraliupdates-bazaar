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
 *
 * Required environment variables:
 * ORACLE_JDBC_URL, ORACLE_USERNAME, ORACLE_PASSWORD
 * KU_STAGING_RESET_CONFIRM=DROP_ALL_TABLES_IN_STAGING
 * KU_STAGING_EXPECTED_SCHEMA=<exact Oracle schema owner>
 * KU_STAGING_EXPECTED_DB_NAME=<expected DB_NAME from SYS_CONTEXT>
 * KU_STAGING_EXPECTED_SERVICE=<expected SERVICE_NAME from SYS_CONTEXT>
 *
 * This drops tables owned by the connected schema only. It does not drop the
 * schema/user, sequences, standalone views, packages, procedures, or the database.
 * Oracle DDL commits implicitly; a failed run can leave a partially emptied schema.
 */
public final class OracleStagingReset {
    private static final String CONFIRMATION = "DROP_ALL_TABLES_IN_STAGING";

    private OracleStagingReset() {
    }

    public static void main(String[] args) throws Exception {
        String jdbcUrl = required("ORACLE_JDBC_URL");
        String username = required("ORACLE_USERNAME");
        String password = required("ORACLE_PASSWORD");
        String expectedSchema = required("KU_STAGING_EXPECTED_SCHEMA");
        String expectedDbName = required("KU_STAGING_EXPECTED_DB_NAME");
        String expectedService = required("KU_STAGING_EXPECTED_SERVICE");
        String confirmation = required("KU_STAGING_RESET_CONFIRM");

        if (!"jdbc:oracle:".startsWith(jdbcUrl.substring(0, Math.min(jdbcUrl.length(), 12)))) {
            throw new IllegalStateException("ORACLE_JDBC_URL must be an Oracle JDBC URL.");
        }
        if (!CONFIRMATION.equals(confirmation)) {
            throw new IllegalStateException("Explicit reset confirmation is missing.");
        }
        if (!username.equalsIgnoreCase(expectedSchema)) {
            throw new IllegalStateException(
                "ORACLE_USERNAME must exactly match KU_STAGING_EXPECTED_SCHEMA."
            );
        }

        try (Connection connection = DriverManager.getConnection(jdbcUrl, username, password)) {
            connection.setAutoCommit(true);
            DatabaseIdentity identity = readIdentity(connection);

            requireMatch("connected schema", identity.schema(), expectedSchema);
            requireMatch("database name", identity.databaseName(), expectedDbName);
            requireMatch("service name", identity.serviceName(), expectedService);

            System.out.printf(
                "Verified Oracle target: schema=%s, database=%s, service=%s%n",
                identity.schema(), identity.databaseName(), identity.serviceName()
            );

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
                    System.err.printf(
                        "Stopped after %d successful drops. Failed table: %s. Reason: %s%n",
                        dropped, table, exception.getMessage()
                    );
                    throw exception;
                }
            }

            int remaining = countTables(connection);
            System.out.printf("Reset complete. Dropped=%d, remainingTables=%d%n",
                dropped, remaining);
            if (remaining != 0) {
                throw new IllegalStateException(
                    "Schema still contains tables; inspect USER_TABLES before proceeding."
                );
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
            return new DatabaseIdentity(
                result.getString(1), result.getString(2), result.getString(3)
            );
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
             ResultSet result = statement.executeQuery(
                 "SELECT COUNT(*) FROM USER_TABLES")) {
            result.next();
            return result.getInt(1);
        }
    }

    private static String quoteIdentifier(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is missing: " + name);
        }
        return value.trim();
    }

    private static void requireMatch(String label, String actual, String expected) {
        if (actual == null || !actual.trim().equalsIgnoreCase(expected.trim())) {
            throw new IllegalStateException(
                "Oracle " + label + " mismatch. Actual value does not match the expected staging target."
            );
        }
    }

    private record DatabaseIdentity(String schema, String databaseName, String serviceName) {
    }
}
