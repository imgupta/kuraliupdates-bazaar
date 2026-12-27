package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.Statement;

/** Backfill only one-to-one, contact-verified legacy ownership before V77 enforcement. */
public class V76_1__Backfill_verified_role_profile_owners extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        Connection c = context.getConnection();
        backfill(c, "SELLERS", "EMAIL", "LOWER(TRIM(%s.EMAIL))");
        backfill(c, "DELIVERY_AGENTS", "EMAIL", "LOWER(TRIM(%s.EMAIL))");
        backfill(c, "DAILY_HELP_PROFESSIONALS", "PHONE",
                "REGEXP_REPLACE(TRIM(%s.PHONE), '[^0-9]', '')");
    }

    private void backfill(Connection c, String table, String contact, String expression) throws Exception {
        String userContact = expression.formatted("u");
        String profileContact = expression.formatted("p");
        String otherContact = expression.formatted("q");
        String candidate = "(SELECT MIN(u.USER_ID) FROM USERS u WHERE " + userContact + " = " + profileContact + ")";
        String sql = "UPDATE " + table + " p SET USER_ID = " + candidate
                + " WHERE p.USER_ID IS NULL AND TRIM(p." + contact + ") IS NOT NULL"
                + " AND (SELECT COUNT(*) FROM USERS u WHERE " + userContact + " = " + profileContact + ") = 1"
                + " AND (SELECT COUNT(*) FROM " + table + " q WHERE q.USER_ID IS NULL AND "
                + otherContact + " = " + profileContact + ") = 1"
                + " AND NOT EXISTS (SELECT 1 FROM " + table + " q WHERE q.USER_ID = " + candidate + ")";
        try (Statement statement = c.createStatement()) {
            statement.executeUpdate(sql);
        }
    }
}
