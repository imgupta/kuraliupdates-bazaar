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

## Full SQL migration DDL catalogue (V22_1 through V68)

This register was compiled from the SQL migration source files. Each row lists every created table and altered/backfilled table; exact columns, Oracle types, precision, defaults, nullability, constraints and indexes remain in the named migration and are not overridden by this summary.

| Version | Tables created | Tables altered/backfilled | Key controls |
|---|---|---|---|
| V22_1 | SELLER_DOCUMENTS | SELLERS adds business identity/address, GST/FSSAI verification, operating hours, preparation and agreement fields | Document seller FK cascade; type/status checks; seller/type index |
| V23 | SELLER_SERVICE_AREA_CONFIG | Seeds SELLER_REGISTRATION center/radius/enabled config | Radius and boolean checks |
| V24 | SELLER_SERVICE_AREA_CONFIG_HISTORY | Backfills initial config history | Config FK; unique config/version |
| V25 | SELLER_REGISTRATION_DRAFTS | — | User PK; step 1–5 |
| V26 | — | SELLER_DOCUMENTS adds scan fields; legacy files quarantined | Scan status check |
| V27 | SELLER_ONBOARDING_LEADS, SELLER_ONBOARDING_LEAD_NOTES, SELLER_ONBOARDING_LEAD_AUDIT | — | Status check; status/contact/note/audit indexes |
| V28 | SELLER_REGISTRATION_OTP_CONFIG | SELLER_ONBOARDING_LEADS adds required/skipped OTP flags; seeds disabled GLOBAL config | Boolean checks |
| V29 | SELLER_REGISTRATION_OTP_CONFIG_AUDIT | — | Boolean checks; changed-at index |
| V30 | — | Replaces AUTH_OTPS OTP_TYPE check | Dynamic PL/SQL constraint discovery |
| V31 | AUTH_PORTAL_HANDOFFS | — | Hash PK; role check; expiry index |
| V32 | — | PRODUCTS, SELLERS, DAILY_HELP_SERVICES, DAILY_HELP_PROFESSIONAL_SLOTS add E2E_RUN_ID | Run-id indexes |
| V33 | API_RATE_LIMIT_BUCKETS | — | Composite bucket/window PK; expiry index |
| V34 | — | USER_ADDRESSES duplicate-default cleanup and conditional unique index | One default per user |
| V35 | — | USER_SESSIONS adds ACTIVE_ROLE | — |
| V36 | E2E_CLEANUP_MUTEX | Seeds GLOBAL mutex | PK |
| V37 | SELLER_APPLICATIONS, SELLER_APPLICATION_DOCUMENTS, SELLER_APPLICATION_AUDIT | — | Application/document state checks; status/contact/document/audit indexes |
| V38 | — | SELLER_APPLICATIONS adds SELLER_USER_ID | Unique seller-user index |
| V39 | ADMIN_ORDER_EVENTS, ADMIN_ORDER_NOTES, ADMIN_ORDER_REFUNDS, ADMIN_ORDER_NOTICE_OUTBOX | — | Refund and notice checks; order/time/status indexes |
| V40 | KU_PRIVACY_REQUESTS, KU_PRIVACY_NOTICE_ACKS, KU_COMPLIANCE_CONFIG, KU_SECURITY_AUDIT_EVENTS | Seeds policy values including minimum age 18, minor registration false and notice version | Request type/status; unique notice ack; audit indexes |
| V42 | — | Seeds DAILY_HELP_TURNAROUND_MINUTES=15 in KU_COMPLIANCE_CONFIG | — |
| V43 | — | Hashes legacy USER_SESSIONS/AUTH_PORTAL_HANDOFFS tokens; caps legacy sessions at 12h | Data backfill |
| V44 | SECURITY_AUDIT_EVENTS | — | Outcome check; actor/target/time indexes |
| V45 | ADMIN_MFA_FACTORS, ADMIN_MFA_RECOVERY_CODES | — | Enabled boolean; recovery user/used index |
| V46 | — | USER_SESSIONS adds/backfills ABSOLUTE_EXPIRES_AT and caps idle expiry | Not-null and index |
| V49 | SELLER_PAYMENT_DESTINATIONS, ORDER_SELLER_PAYMENTS, SELLER_PAYMENT_AUDIT, ORDER_ISSUES, BUYER_CHECKOUT_IDEMPOTENCY | ORDERS adds BUYER_USER_ID and safe email backfill; SELLERS adds COD_ENABLED | Payment/issue status, UPI, idempotency and unique reference checks/indexes |
| V50 | — | Replaces ORDERS.PAYMENT_STATUS check | Finds prior check by column |
| V51 | SELLER_RETURN_CASES, SELLER_RETURN_EVENTS | — | Return quantity/amount checks; order/item/seller/agent FKs |
| V52 | KU_RETURN_POLICIES, KU_RETURN_POLICY_EVENTS | ORDERS adds DELIVERED_AT with historical approximation; return cases add accepted quantity, seller condition/note | Return flag/window checks |
| V53 | — | Wildcard return fallback changed to non-returnable/zero-day | Explicit category rules preserved |
| V54 | SELLER_PURCHASE_INVOICES, SELLER_PURCHASE_INVOICE_ITEMS, SELLER_COMMERCIAL_TERMS, SELLER_COMMISSION_LEDGER | — | OCR/review, dedupe, commercial model/rate/fee and ledger uniqueness |
| V55 | SELLER_SUBSCRIPTION_INVOICES | Changes ledger uniqueness for commission/references | Seller/period/payment-reference uniqueness |
| V56 | — | SELLER_COMMERCIAL_TERMS adds TERM_ID, populates and makes PK | Unique seller/effective date |
| V57 | — | Seeds malware scan settings; SELLER_PURCHASE_INVOICES adds scan state/time; backfills LEGACY_UNKNOWN | — |
| V58 | ORDER_ISSUE_MESSAGES, ORDER_ISSUE_AUDIT | ORDER_ISSUES adds priority, resolution, seller response and SLA/escalation fields | Role/internal checks; SLA/message/audit indexes |
| V59 | — | SELLERS adds complaint suspension fields | Escalation index |
| V60 | — | ORDER_ISSUES adds first response reminder timestamp | Reminder index |
| V61 | SELLER_ORDER_ADJUSTMENT_BATCHES, SELLER_ORDER_ADJUSTMENT_ITEMS, SELLER_ORDER_ADJUSTMENT_EVENTS | — | Status/amount/quantity/idempotency/reference checks |
| V62 | SELLER_COMPLAINT_POLICY_AUDIT | Seeds threshold 5 and reconciles existing suspension state | Threshold 1–50; audit index |
| V63 | SELLER_PREPAID_TOPUPS, SELLER_PREPAID_LEDGER | — | Payment/status, unique references, positive amounts |
| V64 | SELLER_PLATFORM_FEE_RULES, SELLER_ORDER_CHARGES | — | Fee model/value; unique seller/effective date and order/charge |
| V65 | SELLER_BILLING_INVOICES, SELLER_BILLING_INVOICE_LINES, SELLER_BILLING_ALLOCATIONS | — | Seller/period, source and prepaid allocation uniqueness |
| V66 | SELLER_PREPAID_TOPUP_PROOFS, SELLER_BILLING_PAYMENT_INSTRUCTIONS, SELLER_BILLING_ADJUSTMENTS, SELLER_BILLING_CREDIT_NOTES, SELLER_BILLING_TAX_PROFILES, SELLER_BILLING_CAMPAIGNS, SELLER_AI_USAGE_LEDGER, SELLER_BILLING_NOTICE_OUTBOX | SELLER_PREPAID_TOPUPS adds review/info-request/resubmit fields and trigger sync | Proof file checks; payment method; adjustment/tax/campaign/AI/outbox constraints |
| V67 | GST_TAX_RULES, KU_FINANCIAL_TAX_PROFILE, BUYER_PLATFORM_FEE_RULES, DELIVERY_FINANCIAL_CLASSIFICATION, ORDER_FINANCIAL_SNAPSHOTS, ORDER_FINANCIAL_COMPONENTS | PRODUCTS adds HSN/tax category/price mode | Approval/effective dates/amount checks, unique rules/components and immutable triggers |
| V68 | — | ADMIN_ORDER_REFUNDS adds nullable COMMISSION_REFUND_BASIS NUMBER(10,2) | Non-negative, <= refund amount when set; order/status index |

### Migration source coverage and baseline limitations
- SQL source files in the current tree cover V22_1, V23–V40, V42–V46 and V48–V68. V14–V22, V41 and V47 are Java migration classes under src/main/java/db/migration, not SQL resource files.
- V5 and V10–V13 were not found as SQL resources at the expected path. Do not invent DDL or conclude a full from-zero schema path. Confirm Flyway naming/location and historical baseline artifacts with repository source and the target environment's flyway_schema_history.
- V13 is a destructive staging/test-data reset; inspect its actual Java implementation and verify target DB identity before any execution.
- V67/V68 source presence does not prove application to staging or production.

## Entity-level mapping boundary
There are 22 JPA entity classes in the current source tree. The table inventory above is only the first half of the schema catalogue: a fully exhaustive field-by-field dictionary still requires each entity's @Column/@JoinColumn/@Id declarations and reconciliation to migration DDL. JDBC-only tables listed in migrations also require SQL call-site mapping. No JPA-only assumption is used to infer foreign keys or cascade behavior.
