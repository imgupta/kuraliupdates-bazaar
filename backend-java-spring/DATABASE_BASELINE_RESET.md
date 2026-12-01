# Oracle Staging Database Reset and Clean Baseline

## Decision

- Treat the current main application code as the functional baseline.
- The target is the disposable staging Oracle schema only.
- Preserve Flyway as the forward schema-change mechanism. Replace the historical migration chain with a fresh, reviewed baseline only after that baseline has been proven against an empty Oracle schema.
- Do not use Hibernate schema auto-create/update as the schema-management mechanism.
- No reset is performed by this document. Reset execution requires a verified staging connection, an export/backup, and a successful rehearsal.

## Repository facts audited

At the baseline commit reviewed for this work:

- 45 SQL migrations are under src/main/resources/db/migration (versions V22.1 and V23–V40, V42–V46, V49–V69).
- 12 Java migrations are under src/main/java/db/migration (V14–V22, V41, V47–V48).
- The current backend contains 22 JPA entity classes.
- application.yml has Hibernate DDL generation disabled, Flyway enabled, baseline-on-migrate enabled, baseline version 13, and ignores missing migrations.
- Flyway is wired into a custom asynchronous startup migration and readiness gate. This behavior must be deliberately simplified or retained; it must not be accidentally orphaned.
- schema-oracle.sql is a legacy bootstrap script. Its opening section drops a limited list of old tables and its table definitions do not represent the complete current application schema. It is not an acceptable reset or current baseline.
- data-oracle.sql contains historical demo records and must not be run automatically as part of a clean reset.

## Why the old migration files cannot simply be deleted

The migration chain starts from an assumed pre-existing schema at version 13. The repository does not contain a complete, authoritative V1–V13 migration chain. The older schema-oracle.sql is not sufficient to reconstruct the current schema by itself. Later SQL and Java migrations add business-critical features, including seller onboarding/compliance, sessions and portal handoffs, multi-seller fulfilment, complaints/suspension, returns/refunds, seller billing, wallets, financial snapshots, invoice tax components, admin security and Daily Help OTP behavior.

A new baseline must therefore be generated from a reconciled current schema—not guessed from the legacy bootstrap file.

## Safe execution sequence

1. **Freeze the baseline commit.** Record the exact main commit SHA and do not mix unrelated feature changes into the baseline.
2. **Inventory staging.** Run scripts/oracle-staging-schema-inventory.sql as the application schema owner. Save all result sets, including Flyway history.
3. **Back up staging.** Take an Oracle Data Pump schema export (or an equivalent restorable Oracle backup) and verify the export completed. Keep the backup outside the schema being reset.
4. **Reconcile.** Compare inventory with all current JPA entities, repository/native SQL usage, SQL migrations and Java migrations. Resolve every table, column, index, constraint, sequence, trigger and required reference-data dependency.
5. **Build the clean baseline.** Produce a single ordered Oracle DDL baseline plus separately reviewed reference-data seeds. Do not include customer/order/OTP/demo records.
6. **Rehearse on an empty disposable schema.** Create a fresh schema, apply the baseline, start the exact baseline application commit, and verify Flyway history, Hibernate validation/startup, repositories and application readiness.
7. **Reset staging.** Only after rehearsal and backup verification, reset the staging schema objects and apply the same baseline. Do not drop the Autonomous Database instance or alter unrelated schemas.
8. **Verify application behavior.** Run backend tests and staging smoke/E2E for admin, buyer, seller, delivery, Daily Help, OTP, order lifecycle, returns/refunds, seller billing, invoices/tax and financial reconciliation.
9. **Retire historical migrations.** Remove/archive the old migration chain in the same reviewed code change that installs the new baseline. Keep a copy/tag of the pre-baseline migration history for audit and rollback reference.
10. **Document recovery.** Record the baseline version, schema owner, backup identifier, application commit, deployment and verification results.

## Explicit safety boundaries

- The reset target must be the dedicated staging schema owner, not a production schema or a shared Oracle account.
- No database credentials, wallet contents, OTPs, tokens or customer data belong in Git.
- No DROP USER CASCADE, database deletion, wallet rotation, or changes to unrelated schemas.
- Do not execute a reset if the backup cannot be restored or the schema owner cannot be positively identified.
- Staging test accounts and fixtures must be recreated through the approved staging fixture workflow after the baseline is installed.

## Current execution status

- [x] Repository migration inventory
- [x] Entity inventory
- [x] Legacy schema script assessed as incomplete/unsafe for this reset
- [x] Read-only Oracle inventory script prepared
- [ ] Execute inventory against the actual staging Oracle schema
- [ ] Verify and retain a restorable schema backup
- [ ] Reconcile and generate the complete baseline DDL
- [ ] Rehearse baseline against an empty schema
- [ ] Reset staging schema and apply baseline
- [ ] Run full staging regression and readiness checks

The Oracle inventory script is intentionally read-only. The repository integration available for this task does not expose direct Oracle SQL execution or Data Pump export, so the actual database inventory/reset cannot be truthfully marked complete until run through an Oracle-authorized connection.
