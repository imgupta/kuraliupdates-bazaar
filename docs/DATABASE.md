# Database and schema reference

**Source baseline:** `main` at `d6b65c10dff1f91e79b96e69812b1a2229a490e4` (1 December 2026).  
**Database engine:** Oracle. **Migration authority:** Flyway SQL/Java migrations under `backend-java-spring/src/main/resources/db/migration`.  
**Important:** this document describes source-controlled schema intent. It is not a live Oracle catalogue and does not prove which migrations are applied to any shared environment.

## Schema interpretation rules

1. Applied migrations are immutable. Correct schema through a new forward migration.
2. Migration file presence is not proof of application. Confirm target database identity and `flyway_schema_history` using approved read-only access.
3. JPA annotations are not a complete Oracle schema definition. SQL migrations may create tables/columns not represented by entities; JDBC SQL may access tables without JPA entities.
4. A migration may use conditional DDL or dynamic SQL. Review the complete SQL/Java migration before asserting final column types, defaults, indexes, constraints or FK behavior.
5. NULL on historical financial/refund data can mean unknown/not recorded; do not normalize it to zero without explicit migration semantics.
6. Do not run destructive V13 against an unverified database. It is a one-time staging/test-data reset, not a schema repair.

## Source entity inventory

The following entity-to-table mappings were confirmed from explicit `@Table` declarations in the Java entity source during the earlier source inventory. Ownership is a proposed domain boundary, not proof that all reads/writes are isolated.

| Entity | Table | Functional area |
|---|---|---|
| AuthOtpEntity | `AUTH_OTPS` | Identity / OTP |
| UserEntity | `USERS` | Identity / account |
| UserSessionEntity | `USER_SESSIONS` | Identity / sessions |
| UserAddressEntity | `USER_ADDRESSES` | Identity / buyer profile |
| SellerEntity | `SELLERS` | Marketplace / seller |
| SellerDocumentEntity | `SELLER_DOCUMENTS` | Seller compliance documents |
| SellerRegistrationDraftEntity | `SELLER_REGISTRATION_DRAFTS` | Seller onboarding |
| SellerServiceAreaConfigEntity | `SELLER_SERVICE_AREA_CONFIG` | Seller service area |
| SellerServiceAreaConfigHistoryEntity | `SELLER_SERVICE_AREA_CONFIG_HISTORY` | Seller service area history |
| ProductEntity | `PRODUCTS` | Catalogue / inventory |
| BillDiscountEntity | `BILL_DISCOUNTS` | Seller discounts |
| OrderEntity | `ORDERS` | Order lifecycle |
| OrderItemEntity | `ORDER_ITEMS` | Order line items |
| DeliveryAgentEntity | `DELIVERY_AGENTS` | Delivery profile |
| DailyHelpServiceEntity | `DAILY_HELP_SERVICES` | Daily Help catalogue |
| DailyHelpProfessionalEntity | `DAILY_HELP_PROFESSIONALS` | Daily Help provider |
| DailyHelpProfessionalSlotEntity | `DAILY_HELP_PROFESSIONAL_SLOTS` | Provider availability |
| DailyHelpBookingEntity | `DAILY_HELP_BOOKINGS` | Daily Help booking |
| SearchTrendEntity | `SEARCH_TRENDS` | Search analytics |

The repository also contains financial, billing, refund, privacy, audit and onboarding tables accessed through JDBC. These must be inventoried from migration DDL and SQL call sites; they are not necessarily JPA entities.

## Migration inventory and chronology

The current tree contains 56 migration source files. The authoritative full ordered list is the directory listing in Git:
`backend-java-spring/src/main/resources/db/migration/`.

Important source milestones identified in the migration names and current code:
- V5: application schema rebuild baseline.
- V10–V12: Daily Help slots/workflow extensions and saved-address restoration.
- V13: destructive staging/test-data reset; never treat as a routine migration.
- V14: seller compliance/document support.
- V22_1–V30: seller compliance/service-area/registration-draft/quarantine/onboarding-lead/OTP configuration evolution.
- V36: serialized E2E cleanup transactions.
- V37–V38: shared seller applications and linking seller users to applications.
- V39: admin order operations.
- V40: privacy/compliance controls.
- V42: Daily Help turnaround configuration.
- V43: hash session tokens at rest.
- V44: admin security audit events.
- V45: admin TOTP MFA.
- V46: session idle timeout and rotation.
- V49: seller-direct payment lifecycle.
- V50: seller UPI payment status extension.
- V51–V53: seller item returns, agent pickup and configurable returnability.
- V54–V56: seller invoice/commercial plans, subscription billing/ledger reversals and effective-dated commercial terms.
- V57: configurable seller document malware scanning.
- V58–V60: order complaint workflow, seller suspension and SLA reminder idempotency.
- V61–V62: seller item unavailability/refunds and configurable complaint suspension threshold.
- V63: seller prepaid wallet/ledger.
- V64: seller platform fee rules and order snapshots.
- V65–V66: seller billing invoices/allocations and billing completion.
- V67: immutable order financial snapshot foundation.
- V68: admin refund commission-basis tracking.

This is a milestone index, not a substitute for the exact ordered migration filenames or their DDL. Version gaps are intentional/legacy and must not be filled by guessing.

## Financial schema: current documented source contract

### V64 — seller platform fee rules and order snapshots
Introduces effective-dated seller platform-fee configuration and order-time fee snapshot support. Seller platform-fee settings are stored as effective-dated terms; the admin UI reuses the seller directory and existing fee-save operation. Do not create a duplicate seller directory or duplicate fee table. Inspect V64 SQL for exact key, precision, uniqueness, effective interval and default rules before altering.

### V65–V66 — seller billing
Seller billing invoice headers/lines, allocations and notice outbox are source-controlled. Seller invoice/statement generation reuses the existing unique seller-period identity and outbox. Outbox PENDING means queued, not delivered; no provider worker/configuration was verified in the source baseline. Commercial statements are not GST/tax invoices.

### V67 — immutable order financial snapshot foundation
Adds order-time financial snapshot/component storage and frozen commercial terms, deterministic calculation/reconciliation support and immutability guards. Buyer/seller financial-summary APIs are read-only and snapshot-backed. Legacy orders without snapshots are not reconstructed from mutable current settings. Commission basis remains UNCONFIGURED until owner/CA-approved configuration is present. Do not activate tax/fee defaults from the schema alone.

### V68 — admin refund commission basis
Adds nullable `ADMIN_ORDER_REFUNDS.COMMISSION_REFUND_BASIS`, constrained to non-negative values and not greater than refund amount when present, plus an `(ORDER_ID, STATUS)` lookup index. New admin refund requests explicitly persist product-only refund basis excluding GST and delivery. Historical NULL means unknown/not recorded, not zero. The current docs previously contained conflicting NUMBER(10,2) and NUMBER(12,2) descriptions; the actual V68 migration file is authoritative and must be read before relying on precision. V68 source presence does not prove application to staging/production.

## Source-confirmed relationship hints

These are entity/JPA relationship observations, not a complete Oracle FK inventory:
- `ORDERS` references `SELLERS` and `DELIVERY_AGENTS`; child `ORDER_ITEMS` references `PRODUCTS`.
- `DAILY_HELP_BOOKINGS` references `DAILY_HELP_SERVICES` and `DAILY_HELP_PROFESSIONALS`; professional slots reference professionals.
- `BILL_DISCOUNTS` and `PRODUCTS` reference `SELLERS`.

Oracle FK actions, cascade behavior, triggers, check constraints, unique constraints and indexes must be taken from migration DDL/live metadata, not inferred from these hints.

## Domain ownership and persistence coupling

Current source observations identify cross-domain repository coupling:
- OrderService uses SellerRepository and ProductRepository while creating orders.
- SellerService uses OrderRepository.
- DeliveryService uses OrderRepository.
- AuthService uses SellerRepository, DeliveryAgentRepository and DailyHelpProfessionalRepository.
- AdminController spans repositories across identity, marketplace, orders, delivery, analytics and Daily Help, plus JdbcTemplate.

These are modular-monolith coupling observations. They do not prove data ownership has been fully separated. Keep the database a shared Oracle schema until an approved migration strategy says otherwise; do not imply independent microservice databases.

## Required exhaustive catalogue — completion gate

The current entity list and migration milestone map are not yet a complete column-level schema catalogue. The following work is mandatory before describing this document as exhaustive:
- Parse every SQL migration and Java migration in version order, including conditional DDL and dynamic SQL.
- Build a table-by-table, column-by-column dictionary: exact name, Oracle type/precision/scale, nullability, default, generated/identity behavior, PK, FK target and delete/update behavior, unique/check constraints, indexes and comments.
- Include tables created or altered through JDBC/Java migrations and direct SQL that have no JPA entity.
- Map every entity field and JPA annotation to the final migration-defined column; flag mismatches.
- Map every repository/JdbcTemplate/EntityManager read/write to table and owning workflow.
- Resolve migration version gaps and duplicate-version caveats from actual filenames and Flyway naming rules; do not invent missing migrations.
- Compare to approved read-only Oracle metadata and Flyway history before claiming deployed schema parity.
- Attach tests proving key constraints, uniqueness, immutability and transactional behavior.

## Safe migration procedure

1. Record exact target service, environment designation and Oracle database/schema identity.
2. Review full migration source for DDL, data movement, locks, backfills, destructive statements and rollback/recovery limitations.
3. Confirm a tested backup/restore or approved recovery plan.
4. Validate against an isolated Oracle schema matching the expected baseline.
5. Deploy only through the approved release process and inspect sanitized Flyway logs.
6. Verify exact Flyway history and resulting metadata using read-only access.
7. Run read-only API/schema checks and synthetic tests only after isolation/cleanup are proven.
8. Record exact code SHA, migration versions, target identity evidence and test run IDs.

## Update rule

Any entity, repository SQL, JdbcTemplate statement or Flyway change must update this document in the same PR. Never mark a migration as applied solely because it is merged or present in source.
