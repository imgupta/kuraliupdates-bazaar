-- Read-only post-migration verification for the CURRENT Oracle application schema.
-- Run after Flyway completes; DBTOOLS$EXECUTION_HISTORY is intentionally excluded.
-- Any returned rows indicate a condition requiring review. No repair or DDL is performed.

-- 1. Failed migrations must be absent.
SELECT "installed_rank", "version", "description", "success"
FROM "flyway_schema_history"
WHERE "success" = 0
ORDER BY "installed_rank";

-- 2. All mandatory V1 foundation tables must exist.
WITH required(table_name) AS (
  SELECT 'SELLERS' FROM dual UNION ALL SELECT 'PRODUCTS' FROM dual UNION ALL
  SELECT 'BILL_DISCOUNTS' FROM dual UNION ALL SELECT 'COUPONS' FROM dual UNION ALL
  SELECT 'DELIVERY_AGENTS' FROM dual UNION ALL SELECT 'USERS' FROM dual UNION ALL
  SELECT 'USER_ADDRESSES' FROM dual UNION ALL SELECT 'ORDERS' FROM dual UNION ALL
  SELECT 'ORDER_ITEMS' FROM dual UNION ALL SELECT 'AUTH_OTPS' FROM dual UNION ALL
  SELECT 'USER_SESSIONS' FROM dual UNION ALL SELECT 'SEARCH_TRENDS' FROM dual UNION ALL
  SELECT 'DAILY_HELP_SERVICES' FROM dual UNION ALL SELECT 'DAILY_HELP_PROFESSIONALS' FROM dual UNION ALL
  SELECT 'DAILY_HELP_BOOKINGS' FROM dual UNION ALL SELECT 'DAILY_HELP_PROFESSIONAL_SLOTS' FROM dual
)
SELECT required.table_name AS missing_table
FROM required
LEFT JOIN user_tables actual ON actual.table_name = required.table_name
WHERE actual.table_name IS NULL
ORDER BY required.table_name;

-- 3. Disabled or unvalidated application constraints must be investigated.
SELECT table_name, constraint_name, constraint_type, status, validated
FROM user_constraints
WHERE table_name <> 'DBTOOLS$EXECUTION_HISTORY'
  AND (status <> 'ENABLED' OR validated <> 'VALIDATED')
ORDER BY table_name, constraint_name;

-- 4. Invalid application code objects must be investigated.
SELECT object_type, object_name, status
FROM user_objects
WHERE status = 'INVALID'
  AND object_name NOT LIKE 'DBTOOLS$%'
ORDER BY object_type, object_name;

-- 5. Final inventory for comparison against source audit. This result is expected.
SELECT table_name
FROM user_tables
WHERE table_name <> 'DBTOOLS$EXECUTION_HISTORY'
ORDER BY table_name;
