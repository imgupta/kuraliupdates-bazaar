# Oracle Staging Database Reset and Clean Baseline

## Decision

Treat the current main application code as the functional baseline. The target is the dedicated disposable staging Oracle schema only. Preserve Flyway for future schema changes, but replace the historical migration chain with a fresh, reviewed baseline after it is proven against an empty schema.

## One-time code-driven reset

Script: `scripts/OracleStagingReset.java`

The script:
- Connects using `ORACLE_JDBC_URL`, `ORACLE_USERNAME` and `ORACLE_PASSWORD`.
- Requires the exact confirmation token `KU_STAGING_RESET_CONFIRM=DROP_ALL_TABLES_IN_STAGING`.
- Requires independently supplied expected schema, database name and service name.
- Verifies all three values against the live Oracle connection before executing DDL.
- Drops every table owned by that schema using `DROP TABLE ... CASCADE CONSTRAINTS PURGE`.
- Verifies that `USER_TABLES` is empty afterward.
- Stops at the first error and reports the failed table.

It does not drop the Oracle user/database, standalone sequences, standalone views, packages, procedures, functions or other non-table objects. The Flyway history table is a table and will be dropped with the rest.

**Oracle DDL implicitly commits.** A failed run can leave a partially emptied schema; it cannot be rolled back as one transaction.

## Required precautions

1. Pause the Render backend before running this script. The currently deployed application has Flyway startup migration enabled and may attempt to initialize the empty schema using the historical chain.
2. Confirm the connected target is the dedicated disposable staging schema, not production or a shared schema.
3. Take a restorable schema backup first if recovery may be required.
4. Obtain exact DB_NAME and SERVICE_NAME from the Oracle identity query while connected to staging. Do not guess these values.
5. Do not place database passwords, wallet contents or credentials in Git or chat.
6. Run from a controlled machine with Java 25 and backend Maven dependencies available.

## Run

From repository root:

```bash
cd backend-java-spring
mvn -q -DincludeScope=runtime dependency:build-classpath -Dmdep.outputFile=/tmp/ku-oracle-classpath.txt

export ORACLE_JDBC_URL='jdbc:oracle:thin:@<staging-connect-descriptor>'
export ORACLE_USERNAME='<staging-schema-owner>'
export ORACLE_PASSWORD='<staging-schema-password>'
export KU_STAGING_EXPECTED_SCHEMA='<exact-staging-schema-owner>'
export KU_STAGING_EXPECTED_DB_NAME='<exact-staging-db-name>'
export KU_STAGING_EXPECTED_SERVICE='<exact-staging-service-name>'
export KU_STAGING_RESET_CONFIRM='DROP_ALL_TABLES_IN_STAGING'

java --class-path "$(cat /tmp/ku-oracle-classpath.txt)" scripts/OracleStagingReset.java
```

Use the actual staging connection descriptor from Oracle Autonomous Database connection details. Do not paste credentials into chat or commit environment files.

## Repository audit

- 45 SQL migrations under src/main/resources/db/migration.
- 12 Java migrations under src/main/java/db/migration.
- 22 JPA entity classes.
- Hibernate ddl-auto is none; Flyway is enabled with baseline-on-migrate and baseline version 13.
- Legacy schema-oracle.sql does not represent the complete current schema and is not a valid baseline.
- data-oracle.sql contains historical demo records and must not be run automatically.

## After reset

1. Reconcile current application code, SQL/Java migrations, JPA entities, repositories and native SQL.
2. Generate complete baseline DDL and separately reviewed synthetic/reference-data seeds.
3. Rehearse the baseline against a separate empty disposable schema.
4. Replace the old migration chain with the new baseline and simplify Flyway startup/readiness integration.
5. Deploy the baseline application while Render remains paused until the code is ready.
6. Verify Flyway initialization, Oracle readiness and all staging portal workflows.

## Execution status

- [x] Repository migration inventory
- [x] Guarded one-time table-reset utility added
- [x] Reset runbook added
- [ ] Pause Render backend
- [ ] Execute against verified staging target
- [ ] Verify zero remaining tables
- [ ] Generate and rehearse new baseline
- [ ] Deploy and verify staging

The utility has not been executed by the repository integration; no Oracle tables have been deleted.
