-- KuraliUpdates Oracle staging schema inventory
-- READ ONLY: this script performs SELECTs only. It does not alter or delete data.
-- Run while connected as the application schema owner in Oracle SQL Developer.
-- Export/save each result set before approving any reset.

SELECT table_name, num_rows, last_analyzed FROM user_tables ORDER BY table_name;

SELECT table_name, column_id, column_name, data_type, data_length,
       data_precision, data_scale, nullable, data_default
FROM user_tab_columns ORDER BY table_name, column_id;

SELECT table_name, constraint_name, constraint_type, status,
       validated, deferrable, deferred, r_constraint_name, delete_rule
FROM user_constraints ORDER BY table_name, constraint_name;

SELECT table_name, constraint_name, column_name, position
FROM user_cons_columns ORDER BY table_name, constraint_name, position;

SELECT i.table_name, i.index_name, i.uniqueness, i.status,
       c.column_name, c.column_position, c.descend
FROM user_indexes i
LEFT JOIN user_ind_columns c ON c.index_name = i.index_name
ORDER BY i.table_name, i.index_name, c.column_position;

SELECT sequence_name, min_value, max_value, increment_by,
       cycle_flag, order_flag, cache_size, last_number
FROM user_sequences ORDER BY sequence_name;

SELECT trigger_name, table_name, status, triggering_event, trigger_type
FROM user_triggers ORDER BY table_name, trigger_name;

SELECT view_name, text_length FROM user_views ORDER BY view_name;

SELECT mview_name, refresh_mode, refresh_method, staleness
FROM user_mviews ORDER BY mview_name;

SELECT object_type, object_name, status, last_ddl_time
FROM user_objects
WHERE object_type IN ('FUNCTION','PROCEDURE','PACKAGE','PACKAGE BODY','TYPE',
                      'TYPE BODY','TRIGGER','VIEW','MATERIALIZED VIEW')
ORDER BY object_type, object_name;

SELECT installed_rank, version, description, type, script, checksum,
       installed_on, success
FROM flyway_schema_history ORDER BY installed_rank;

SELECT object_type, COUNT(*) AS object_count
FROM user_objects GROUP BY object_type ORDER BY object_type;
