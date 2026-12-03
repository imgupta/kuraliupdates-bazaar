-- KuraliUpdates Oracle staging schema inventory
-- READ ONLY: SELECT statements only. No DDL/DML is executed.
-- Run as the application schema owner in the dedicated staging database.
-- Export every result set securely; trigger/view source can contain sensitive logic.

-- Connection identity: verify all three values against the approved staging target.
SELECT USER AS connected_schema,
       SYS_CONTEXT('USERENV', 'DB_NAME') AS database_name,
       SYS_CONTEXT('USERENV', 'SERVICE_NAME') AS service_name
FROM DUAL;

-- Base tables and complete column definitions.
SELECT table_name, num_rows, last_analyzed
FROM user_tables ORDER BY table_name;

SELECT table_name, column_id, column_name, data_type, data_length,
       data_precision, data_scale, nullable, data_default, char_length,
       char_used
FROM user_tab_columns ORDER BY table_name, column_id;

-- Constraints and ordered participating columns.
SELECT table_name, constraint_name, constraint_type, status, validated,
       deferrable, deferred, r_constraint_name, delete_rule, search_condition_vc
FROM user_constraints ORDER BY table_name, constraint_name;

SELECT table_name, constraint_name, column_name, position
FROM user_cons_columns ORDER BY table_name, constraint_name, position;

-- Indexes, ordered columns/directions and function-based expressions.
SELECT i.table_name, i.index_name, i.uniqueness, i.index_type, i.status,
       i.visibility, i.compression, i.prefix_length,
       c.column_name, c.column_position, c.descend
FROM user_indexes i
LEFT JOIN user_ind_columns c ON c.index_name = i.index_name
ORDER BY i.table_name, i.index_name, c.column_position;

SELECT index_name, column_position, column_expression
FROM user_ind_expressions
ORDER BY index_name, column_position;

-- Sequences and identity-column metadata.
SELECT sequence_name, min_value, max_value, increment_by,
       cycle_flag, order_flag, cache_size, last_number
FROM user_sequences ORDER BY sequence_name;

SELECT table_name, column_name, generation_type, identity_options
FROM user_tab_identity_cols ORDER BY table_name, column_name;

-- Trigger definitions and enabled state.
SELECT trigger_name, table_name, status, triggering_event, trigger_type,
       when_clause
FROM user_triggers ORDER BY table_name, trigger_name;

SELECT name, type, line, text
FROM user_source
WHERE type = 'TRIGGER'
ORDER BY name, line;

-- View and materialized-view definitions and refresh properties.
SELECT view_name, text_length, text
FROM user_views ORDER BY view_name;

SELECT mview_name, refresh_mode, refresh_method, staleness, compile_state,
       query
FROM user_mviews ORDER BY mview_name;

-- Stored program units, types, synonyms and grants.
SELECT object_type, object_name, status, last_ddl_time
FROM user_objects
WHERE object_type IN ('FUNCTION','PROCEDURE','PACKAGE','PACKAGE BODY',
                      'TYPE','TYPE BODY','TRIGGER','VIEW','MATERIALIZED VIEW')
ORDER BY object_type, object_name;

SELECT name, type, line, text
FROM user_source
WHERE type IN ('FUNCTION','PROCEDURE','PACKAGE','PACKAGE BODY',
               'TYPE','TYPE BODY')
ORDER BY type, name, line;

SELECT synonym_name, table_owner, table_name, db_link
FROM user_synonyms ORDER BY synonym_name;

SELECT grantee, table_name, privilege, grantable
FROM user_tab_privs ORDER BY grantee, table_name, privilege;

-- Foreign-key targets and referential actions are in USER_CONSTRAINTS above.
-- Database links are listed by name only; do not export credentials.
SELECT db_link, username, host
FROM user_db_links ORDER BY db_link;

-- Historical Flyway inventory is included only to reconcile the current schema.
-- It will be removed after JPA + Oracle bootstrap parity has been verified.
SELECT installed_rank, version, description, type, script, checksum,
       installed_on, success
FROM flyway_schema_history ORDER BY installed_rank;

SELECT object_type, COUNT(*) AS object_count
FROM user_objects GROUP BY object_type ORDER BY object_type;
