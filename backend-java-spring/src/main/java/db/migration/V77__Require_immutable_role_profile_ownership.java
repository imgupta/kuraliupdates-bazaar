package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

/** Fail closed before enforcing one immutable owner for each role profile. */
public class V77__Require_immutable_role_profile_ownership extends BaseJavaMigration {
    private static final String[][] TABLES = {
        {"SELLERS", "UQ_SELLERS_USER_ID", "FK_SELLERS_OWNER_USER"},
        {"DELIVERY_AGENTS", "UQ_DELIVERY_AGENT_USER_ID", "FK_DELIVERY_OWNER_USER"},
        {"DAILY_HELP_PROFESSIONALS", "UQ_DHP_USER_ID", "FK_DHP_OWNER_USER"}
    };

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        // Oracle DDL commits implicitly: check every table before the first DDL.
        for (String[] table : TABLES) {
            String name = table[0];
            requireZero(connection, "SELECT COUNT(*) FROM " + name
                + " WHERE USER_ID IS NULL OR TRIM(USER_ID) IS NULL", name + " has unlinked profiles");
            requireZero(connection, "SELECT COUNT(*) FROM " + name + " p WHERE NOT EXISTS "
                + "(SELECT 1 FROM USERS u WHERE u.USER_ID = p.USER_ID)", name + " has orphan owners");
            requireZero(connection, "SELECT COUNT(*) FROM (SELECT USER_ID FROM " + name
                + " GROUP BY USER_ID HAVING COUNT(*) > 1)", name + " has duplicate owners");
        }
        for (String[] table : TABLES) {
            String name = table[0];
            if (!columnNotNull(connection, name)) {
                execute(connection, "ALTER TABLE " + name + " MODIFY (USER_ID NOT NULL)");
            }
            if (!ownerUniqueConstraintExists(connection, name)) {
                execute(connection, "ALTER TABLE " + name + " ADD CONSTRAINT " + table[1] + " UNIQUE (USER_ID)");
            }
            if (!ownerForeignKeyExists(connection, name)) {
                execute(connection, "ALTER TABLE " + name + " ADD CONSTRAINT " + table[2] + " FOREIGN KEY (USER_ID) REFERENCES USERS (USER_ID)");
            }
        }
    }

    /** Validate Oracle's possibly partially committed DDL before allowing history repair. */
    public static void verifyRepairableSchema(Connection c) throws SQLException {
        for (String[] table : TABLES) {
            try (PreparedStatement columns = c.prepareStatement(
                    "SELECT COUNT(*) FROM USER_TAB_COLUMNS WHERE TABLE_NAME = ? AND COLUMN_NAME = 'USER_ID'")) {
                columns.setString(1, table[0]);
                try (ResultSet result = columns.executeQuery()) {
                    if (!result.next() || result.getLong(1) != 1)
                        throw new IllegalStateException("V77 recovery refused: missing owner column");
                }
            }
            // Existing owner constraints must be enabled and validated; otherwise
            // V77's existence checks could mistake an unusable constraint for success.
            try (PreparedStatement constraints = c.prepareStatement(
                    "SELECT COUNT(*) FROM USER_CONSTRAINTS uc WHERE uc.TABLE_NAME = ? " +
                    "AND uc.CONSTRAINT_TYPE IN ('U','P','R') AND EXISTS (SELECT 1 FROM USER_CONS_COLUMNS cc " +
                    "WHERE cc.CONSTRAINT_NAME = uc.CONSTRAINT_NAME AND cc.COLUMN_NAME = 'USER_ID') " +
                    "AND (uc.STATUS <> 'ENABLED' OR uc.VALIDATED <> 'VALIDATED')")) {
                constraints.setString(1, table[0]);
                try (ResultSet result = constraints.executeQuery()) {
                    if (!result.next() || result.getLong(1) != 0)
                        throw new IllegalStateException("V77 recovery refused: disabled or unvalidated owner constraint");
                }
            }
            // Reserved names may be absent or already installed exactly as V77 expects.
            for (int i = 1; i <= 2; i++) {
                String expectedType = i == 1 ? "U" : "R";
                String sql = "SELECT COUNT(*) FROM USER_CONSTRAINTS uc WHERE uc.CONSTRAINT_NAME = ? " +
                    "AND (uc.TABLE_NAME <> ? OR uc.CONSTRAINT_TYPE <> ? OR uc.STATUS <> 'ENABLED' " +
                    "OR uc.VALIDATED <> 'VALIDATED' OR (SELECT COUNT(*) FROM USER_CONS_COLUMNS cc " +
                    "WHERE cc.CONSTRAINT_NAME = uc.CONSTRAINT_NAME AND cc.COLUMN_NAME = 'USER_ID') <> 1 " +
                    "OR (SELECT COUNT(*) FROM USER_CONS_COLUMNS cc WHERE cc.CONSTRAINT_NAME = uc.CONSTRAINT_NAME) <> 1 " +
                    (i == 2 ? "OR NOT EXISTS (SELECT 1 FROM USER_CONSTRAINTS pk JOIN USER_CONS_COLUMNS pc ON pc.CONSTRAINT_NAME = pk.CONSTRAINT_NAME WHERE pk.CONSTRAINT_NAME = uc.R_CONSTRAINT_NAME AND pk.TABLE_NAME = 'USERS' AND pc.COLUMN_NAME = 'USER_ID')" : "") + ")";
                try (PreparedStatement named = c.prepareStatement(sql)) {
                    named.setString(1, table[i]);
                    named.setString(2, table[0]);
                    named.setString(3, expectedType);
                    try (ResultSet result = named.executeQuery()) {
                        if (!result.next() || result.getLong(1) != 0)
                            throw new IllegalStateException("V77 recovery refused: conflicting reserved constraint");
                    }
                }
            }
        }
    }

    private static boolean ownerForeignKeyExists(Connection c, String table) throws Exception {
        try (PreparedStatement statement = c.prepareStatement(
                "SELECT COUNT(*) FROM USER_CONSTRAINTS fk JOIN USER_CONS_COLUMNS fkc ON fkc.CONSTRAINT_NAME = fk.CONSTRAINT_NAME " +
                "JOIN USER_CONSTRAINTS pk ON pk.CONSTRAINT_NAME = fk.R_CONSTRAINT_NAME " +
                "JOIN USER_CONS_COLUMNS pkc ON pkc.CONSTRAINT_NAME = pk.CONSTRAINT_NAME AND pkc.POSITION = fkc.POSITION " +
                "WHERE fk.CONSTRAINT_TYPE = 'R' AND fk.TABLE_NAME = ? AND fkc.COLUMN_NAME = 'USER_ID' " +
                "AND pk.TABLE_NAME = 'USERS' AND pkc.COLUMN_NAME = 'USER_ID'")) {
            statement.setString(1, table);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getLong(1) > 0;
            }
        }
    }

    private static void requireZero(Connection c, String sql, String message) throws Exception {
        try (Statement statement = c.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            if (!result.next() || result.getLong(1) != 0) {
                throw new IllegalStateException("C3 identity preflight failed: " + message);
            }
        }
    }

    private static boolean columnNotNull(Connection c, String table) throws Exception {
        try (PreparedStatement statement = c.prepareStatement(
                "SELECT NULLABLE FROM USER_TAB_COLUMNS WHERE TABLE_NAME = ? AND COLUMN_NAME = 'USER_ID'")) {
            statement.setString(1, table);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new IllegalStateException("Missing " + table + ".USER_ID");
                return "N".equals(result.getString(1));
            }
        }
    }

    private static boolean ownerUniqueConstraintExists(Connection c, String table) throws Exception {
        try (PreparedStatement statement = c.prepareStatement(
                "SELECT COUNT(*) FROM USER_CONSTRAINTS uc JOIN USER_CONS_COLUMNS col ON col.CONSTRAINT_NAME = uc.CONSTRAINT_NAME " +
                "WHERE uc.TABLE_NAME = ? AND uc.CONSTRAINT_TYPE IN ('U','P') AND col.COLUMN_NAME = 'USER_ID' " +
                "AND (SELECT COUNT(*) FROM USER_CONS_COLUMNS allcol WHERE allcol.CONSTRAINT_NAME = uc.CONSTRAINT_NAME) = 1")) {
            statement.setString(1, table);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getLong(1) > 0;
            }
        }
    }

    private static void execute(Connection c, String sql) throws Exception {
        try (Statement statement = c.createStatement()) {
            statement.execute(sql);
        }
    }
}
