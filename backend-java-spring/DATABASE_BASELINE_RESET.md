# JPA-Only Oracle Staging Schema Rebuild

## Approved architecture

JPA/Hibernate owns creation of all application base tables. Flyway is to be removed completely after the replacement schema implementation is complete and verified. Do not merge a partial change that removes Flyway while required tables or database objects are missing.

Base table definitions must be represented by complete JPA entities: identifiers, columns, Oracle-compatible types, lengths, precision/scale, nullability, defaults, relationships, primary keys, foreign keys, unique constraints, check constraints and ordinary indexes where supported by Hibernate.

JPA annotations do not express every Oracle-specific object. A version-controlled Oracle bootstrap layer is required for the remaining objects. It is not a migration framework and must not create a competing definition of base tables.

## Objects that must be recreated

- All tables and columns used by the current application.
- Primary keys, foreign keys, unique and check constraints, including delete rules.
- Normal, composite, unique and covering indexes, preserving exact column order and ASC/DESC direction.
- Function-based indexes, preserving their exact expressions.
- Triggers, preserving audit, immutability, validation and automatic-maintenance logic.
- Sequences and identity-generation configuration.
- Views and materialized views, including refresh definitions.
- Procedures, functions, packages, types, synonyms and grants where current application code depends on them.

Do not invent performance indexes. Reconcile existing index definitions against repository/native SQL query predicates, joins, ordering and uniqueness rules. Avoid duplicate or overlapping indexes unless there is measured justification.

## Startup and reset lifecycle

1. Pause the Render backend before any destructive staging operation.
2. Confirm the connection is the dedicated disposable staging schema using the live Oracle schema, DB_NAME and SERVICE_NAME identity checks.
3. Run the explicitly guarded one-time staging reset. Oracle DDL commits implicitly; a partial reset is not transactionally reversible.
4. Start the application in an explicitly staging-only initialization mode with spring.jpa.hibernate.ddl-auto=create. This mode must be impossible to enable accidentally in production.
5. After Hibernate creates the base tables, execute the ordered Oracle object bootstrap. Fail fast on any missing dependency or DDL error; do not suppress failures with broad WHEN OTHERS handlers.
6. Verify the resulting schema using Oracle dictionary metadata, including USER_TABLES, USER_TAB_COLUMNS, USER_CONSTRAINTS, USER_CONS_COLUMNS, USER_INDEXES, USER_IND_COLUMNS, USER_IND_EXPRESSIONS, USER_SEQUENCES, USER_TRIGGERS, USER_VIEWS, USER_MVIEWS and USER_OBJECTS.
7. Only after verification, switch normal startup to spring.jpa.hibernate.ddl-auto=validate (or none only for a documented Oracle mapping limitation). Never keep create enabled for normal restarts.
8. Remove Flyway dependencies, configuration, Java migration classes, SQL migration files, migration startup/readiness classes, tests and logging/config references as part of the same completed PR.
9. Deploy and verify all major buyer, seller, admin, delivery and Daily Help flows against staging. Production must remain untouched.

## Repository inventory baseline

The initial audit found 22 JPA entity classes, 45 SQL migration files and 12 Java migration classes. This count is only an inventory starting point. It is not evidence that the JPA model already covers the current schema.

The implementation must produce a coverage manifest with one row per table and one row per non-table database object. Each entry must point to either its JPA mapping or its Oracle bootstrap definition, and include a verification result. Any omitted object must have a documented obsolete/unused justification.

The legacy schema-oracle.sql is not a valid current baseline. Historical data-oracle.sql must not be run automatically.

## Required implementation sequence

1. Inspect every SQL and Java migration, current entity, repository, JdbcTemplate/native SQL call and database metadata export available for staging.
2. Complete JPA entity coverage for every base table and add mapping/schema-generation tests.
3. Build the Oracle bootstrap definitions for all required indexes, triggers, sequences, views and other Oracle-specific objects.
4. Add metadata verification that compares expected object names, definitions, index columns/expressions, trigger source/status and constraints against Oracle dictionary views.
5. Prove clean creation against an empty Oracle-compatible schema. H2 alone is not sufficient evidence for Oracle-specific DDL.
6. Remove Flyway and all historical migration execution paths only after the new schema path is complete.
7. Run full backend tests, clean-start integration tests and staging workflow smoke tests.
8. Only then reset staging and deploy.

## Reset utility

The existing scripts/OracleStagingReset.java requires ORACLE_JDBC_URL, ORACLE_USERNAME, ORACLE_PASSWORD, KU_STAGING_EXPECTED_SCHEMA, KU_STAGING_EXPECTED_DB_NAME, KU_STAGING_EXPECTED_SERVICE and KU_STAGING_RESET_CONFIRM=DROP_ALL_TABLES_IN_STAGING. It verifies the connected identity and drops schema-owned tables only.

Dropping tables does not automatically remove standalone sequences, views, packages, procedures, functions or every other schema object. The reset implementation must inventory and clean up the remaining object types explicitly where required. Never infer that the schema is empty solely because USER_TABLES is empty.

## Status

- [x] Initial migration/entity count audit
- [x] Repository-derived JPA schema coverage audit added (candidate list; not yet proven complete)
- [x] Guarded table-reset utility added
- [ ] Complete JPA table/column/constraint/index coverage
- [ ] Complete Oracle-specific object inventory
- [ ] Oracle bootstrap SQL and metadata verifier implemented
- [ ] Clean-schema Oracle integration test passes
- [ ] Flyway dependencies, config, runners, readiness coupling and migration files removed
- [ ] Normal startup validated without schema destruction
- [ ] Staging reset executed against verified disposable schema
- [ ] All staging business workflows verified

No staging database objects have been deleted by this PR.