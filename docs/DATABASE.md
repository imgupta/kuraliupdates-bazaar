# Database and migration operations

Oracle is the system of record. Flyway owns schema creation and migration history.

## Current migration facts
- V5: application schema rebuild baseline.
- V10–V12: Daily Help slots/workflow extensions and saved-address restoration.
- V13: destructive staging/test-data reset; not a routine migration to rerun.
- V14: `V14__seller_compliance_and_documents.sql`; seller compliance fields and private seller-document BLOB table.

The ordered migration files under `backend-java-spring/src/main/resources/db/migration/` are authoritative. Applied migrations are immutable.

## V14 seller documents
Seller document metadata and binary content are stored in Oracle BLOB storage. API access is intended to enforce seller ownership for upload/list and admin authorization for review/download/verification. Verify deployed schema and endpoint behavior before relying on this operationally.

## Safe migration procedure
1. Verify Render service and independently confirm Oracle database/schema identity.
2. Review migration SQL for destructive statements, locks, indexes, constraints and recovery implications.
3. Confirm backup/recovery plan.
4. Deploy and inspect sanitized Flyway startup logs.
5. Verify expected schema version and successful migration.
6. Run read-only schema/API checks.
7. Run synthetic tests only after isolation and scoped cleanup are proven.

## V13 warning
V13 clears staging/test business data and reseeds selected catalogue data. It is a one-time destructive operation. Never run against an unverified target, never rerun to fix application defects, and never edit the applied migration.

## Design/security rules
Use stable IDs and explicit PK/FK/UNIQUE/CHECK constraints; index real query predicates; avoid duplicate representations; do not store unnecessary sensitive data. Never log OTPs, tokens, document bytes, credentials or wallet material. Prefer forward corrective migrations over rewriting history.

## Financial contract checkpoint — G1

See [Order Financial Contract](ORDER-FINANCIAL-CONTRACT.md). G1 makes no DDL changes and does not edit applied migrations. Source already contains V66/V67 financial foundations. G2 must compare exact source and isolated-schema DDL and extend only proven gaps. V67 buyer platform-fee schema currently supports FIXED/PERCENTAGE only and lacks scope, basis, tiers and tax-category fields; TIERED is contract vocabulary only until an explicit tested forward migration.


## PR3 invoice and reconciliation data usage

PR3 adds no migration or DDL. Admin reconciliation reads the existing V67 immutable order snapshot/component tables, seller commission ledger, seller order charges and V65 invoice/line tables. Seller-specific invoice issuance reuses the existing unique `(SELLER_ID, PERIOD_START)` constraint and V66 `SELLER_BILLING_NOTICE_OUTBOX`; no parallel ledger, invoice header or outbox is created.

The outbox event remains `PENDING` because no verified email worker/provider is available in the repository. The status must not be advanced to SENT without provider confirmation. The invoice header's legacy `TAX_AMOUNT` storage default of zero is not evidence that tax is zero-rated/exempt: the PR3 preview/PDF explicitly label tax as not assessed until approved configuration exists.


## PR4 reporting and reversal usage

PR4 adds one additive Flyway migration, V68, for admin order refund commission-basis tracking. Reports otherwise read the existing immutable V67 order snapshots/components, seller commission ledger, seller order charges, V55/V61 return and adjustment records, V63 verified top-up/prepaid ledger, and V65/V66 invoices, allocations and credit notes.

Credit-note prepaid restoration is append-only: a credit note references its invoice; restored prepaid is a new `CREDIT` entry in `SELLER_PREPAID_LEDGER` with a unique `CREDIT_NOTE:{creditNoteId}:{allocationId}` reference. Original allocation rows and invoices remain unchanged. Invoice balances subtract issued credit notes; prepaid allocation logic excludes amounts already covered by credit notes. V68 adds nullable `ADMIN_ORDER_REFUNDS.COMMISSION_REFUND_BASIS NUMBER(10,2)`, a non-negative check and an `(ORDER_ID, STATUS)` index. New admin refund requests persist the admin-entered product-only basis (excluding GST and delivery); `0` is used for delivery/other-only refunds. Historical rows remain NULL to mean the basis was not recorded, not zero. The migration is included in the PR but has not been applied to staging or production; apply only after merge and explicit owner approval.


## V68 admin refund commission basis

V68 adds nullable `ADMIN_ORDER_REFUNDS.COMMISSION_REFUND_BASIS NUMBER(12,2)`, constrained to non-negative values and not greater than the total refund amount when present, plus an `(ORDER_ID, STATUS)` index. New refund requests require and explicitly persist the product refund basis used for seller commission reconciliation; it excludes delivery and GST. The server validates it against the refund amount and remaining captured commission basis, and blocks overlapping seller/admin refund workflows. Historical rows remain NULL because their product/delivery/tax split cannot be inferred safely. NULL must not be interpreted as a zero product refund. The migration is additive and included in PR4, but has not been applied to staging or production.



## Financial UI follow-up — no schema change

The December 1 responsive seller/admin UI commits do not add or modify database tables, columns, indexes, constraints or Flyway migrations. Seller selection reuses the existing admin seller directory query over `SELLERS`; it does not persist a new seller-name field or introduce a duplicate seller lookup table. Effective-dated platform-fee persistence remains governed by the existing V64 schema and backend service. The financial snapshot/report/refund schema remains as documented for V67/V68; merge status is not evidence that either migration has been applied to a shared Oracle database.

