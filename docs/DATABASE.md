# Database and schema reference

**Source baseline:** `main` at `e2cd350487a9aa334eab64d50fc8b6e77b6eb7be` (7 December 2026).  
**Database engine:** Oracle. **Migration authority:** Flyway SQL/Java migrations under `backend-java-spring/src/main/resources/db/migration`.  
**Important:** this document describes source-controlled schema intent. It is not a live Oracle catalogue and does not prove which migrations are applied to any shared environment.

## Schema interpretation rules

1. Applied migrations are immutable. Correct schema through a new forward migration.
2. Migration file presence is not proof of application. Confirm target database identity and `flyway_schema_history` using approved read-only access.
3. JPA annotations are not a complete Oracle schema definition. SQL migrations may create tables/columns not represented by entities; JDBC SQL may access tables without JPA entities.
4. A migration may use conditional DDL or dynamic SQL. Review the complete SQL/Java migration before asserting final column types, defaults, indexes, constraints or FK behavior.
5. NULL on historical financial/refund data can mean unknown/not recorded; do not normalize it to zero without explicit migration semantics.
6. V13 is absent from the active chain. Do not restore or execute a historical reset. It was a one-time staging/test-data reset, not a schema repair.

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

At main `3772bde4` the active Flyway roots under `backend-java-spring/src/main/` contain 54 SQL migrations in `resources/db/migration` and 14 Java migrations in `java/db/migration`. The 68 files through V78 describe source only. See [fresh bootstrap evidence](FRESH-ORACLE-SCHEMA-BOOTSTRAP.md) before interpreting a failed startup.

- V1 creates the fresh Oracle foundation, including PRODUCTS and SELLERS. V5 and V10–V13 are absent from these roots.
- V14 creates NEGOTIATION_CHATS and CHAT_MESSAGES. Seller compliance and documents begin at V22.1.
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
- V69: financial configuration audit and invoice tax components.
- V70: configurable rider route capacity, detour, batching switches and ETA-window gap.
- V71: persisted delivery route headers, route-order links and ordered seller-pickup/buyer-drop-off stops.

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

## V70–V71 — configurable multi-order delivery routes

V70 adds Admin-controlled MAX_ACTIVE_ORDERS (default 3), MAX_PICKUP_STOPS (default 4), MAX_ROUTE_DETOUR_KM (default 2), MULTI_ORDER_BATCHING_ENABLED, INDEPENDENT_CHECKOUT_BATCHING_ENABLED, ADD_ORDERS_AFTER_ROUTE_START_ENABLED, and MAX_DELIVERY_WINDOW_GAP_MINS (nullable; Admin must explicitly configure before independent checkout batching is allowed). V70 does not alter existing order/payment/OTP/payout columns.

V71 adds:
- DELIVERY_ROUTES: one current OPEN/IN_PROGRESS route per rider, enforced by a function-based unique index; stores route status, verified distance snapshot, revision and lifecycle timestamps.
- DELIVERY_ROUTE_ORDERS: links each seller-order row to its rider route while retaining its buyer-order key; ORDER_ID is unique to prevent one order belonging to multiple routes.
- DELIVERY_ROUTE_STOPS: stable stop IDs and ordered seller-pickup/buyer-drop-off records with address/coordinates and pending/completed state. Stop identity is unique by route, stop type and order; route revisions update stop sequence without replacing completed stop IDs/timestamps.

The route API is GET /delivery/route. The delivery portal reads this endpoint and displays the persisted ordered stops. Order rows remain authoritative for commercial, payment, OTP and per-buyer-order completion state; route tables are dispatch/route projections only.

Route ordering is deterministic: remaining seller pickups first, then distinct buyer drop-offs. After a route starts, distance checks originate from the rider's latest GPS coordinates and omit seller pickups already marked complete; additions fail closed when current rider coordinates are unavailable. It is not a continuously optimized navigation itinerary. ETA compatibility compares PLACED_AT + ESTIMATED_DELIVERY_MINS (or Admin's configured estimate) across distinct buyer orders against MAX_DELIVERY_WINDOW_GAP_MINS. Independent-checkout additions fail closed until Admin explicitly sets this value. This is an estimate compatibility check, not a promised-delivery SLA. V70/V71 source presence does not prove either migration has been applied to an Oracle environment.

## V72–V75 — seller delivery liability, route payout and seller-fault cancellation

- **V72** adds the nullable Admin-configured `DELIVERY_CONFIGURATION.KU_DELIVERY_COMMISSION_RATE`, immutable per-order delivery economics snapshots, `SELLER_DELIVERY_CHARGE_LEDGER`, and `DELIVERY_PAYOUT_LEDGER`. No historical order snapshots are backfilled or rewritten.
- **V73** adds nullable `DELIVERY_PAYOUT_LEDGER.ROUTE_ID` and a unique route/entry index so a persisted route can have one payout entry.
- **V74** extends seller billing invoice-line source types to include delivery charges and delivery reversals.
- **V75** extends seller delivery ledger types and seller invoice-line source types with `RIDER_PAYOUT_ONLY`. This is used when a seller cancels after confirmed rider pickup: the buyer's full seller-direct payment amount is requested back, the seller is billed only the rider payout attributable to that seller order, and the cancelled order accrues neither seller delivery charge nor KU delivery commission.
- A seller cancellation from `PICKED_UP` is system-classified as `SELLER_FAULT_CANCELLED_AFTER_PICKUP`. Picked-up inventory is not restored. A confirmed seller-direct UPI refund is mandatory and cannot be rejected, but the seller executes the external transfer; the platform does not mark it completed without the actual reference. COD has no collected payment to refund.
- Persisted route payout is single-entry and becomes payout-eligible when every route order is delivered or system-classified as seller-caused cancellation after pickup. Remaining active orders in a combined checkout can still be delivered.
- The automatic classification covers the seller-originated cancellation event after pickup. Subjective reports such as wrong/damaged/expired goods are not inferred without a verified issue/evidence event. Buyer-caused and rider-caused failure policies are unchanged.
- V72–V75 source presence does not prove any migration has been applied to Oracle staging or production. No shared-environment migration or schema rehearsal is claimed by this source update.

## V72–V75 migration rehearsal and release gate

These migrations change financial snapshots, append-only ledgers and seller invoice source constraints. Before applying them to a shared Oracle environment, rehearse the complete V72–V75 chain in an isolated schema, verify all constraints/indexes and test both configured and legacy route payout paths, seller-fault refund requests, seller invoice inclusion and duplicate/replay behavior. Do not manually execute partial DDL, reset shared staging, or rewrite historical rows. A failed Oracle DDL migration requires dictionary inspection and a reviewed Flyway repair/corrective migration plan.

## V70–V71 migration rehearsal and rollback gate

These migrations are additive but are **not approved for unattended application to a shared Oracle schema**. Oracle DDL can commit implicitly; a failed Flyway migration may leave some DDL objects present and require a reviewed repair before retry.

### Isolated-schema preflight
1. Confirm the schema is the intended isolated rehearsal target and record the Flyway history, current schema version, Oracle version and current object counts.
2. Confirm the parent columns exist and match: DELIVERY_AGENTS.AGENT_ID and ORDERS.ORDER_ID are VARCHAR2(64); DELIVERY_CONFIGURATION has exactly one CONFIG_ID=1 row.
3. Confirm no existing object names collide with DELIVERY_ROUTES, DELIVERY_ROUTE_ORDERS, DELIVERY_ROUTE_STOPS, UX_DELIVERY_ROUTE_ACTIVE_AGENT, IX_DELIVERY_ROUTE_ORDERS_KEY or IX_DELIVERY_ROUTE_STOPS_ROUTE.
4. Apply V70 and V71 through Flyway only. Do not manually execute only part of a migration in the shared schema.
5. Verify all new columns, tables, constraints and indexes in USER_TAB_COLUMNS, USER_TABLES, USER_CONSTRAINTS and USER_INDEXES. Verify the active-agent function-based unique index rejects a second OPEN/IN_PROGRESS route for the same AGENT_ID while allowing a new route after the previous one is COMPLETED/CANCELLED.
6. Run backend integration tests against the isolated Oracle schema, including create route, attach multiple orders, concurrent claim serialization, pickup stop completion, one buyer drop-off completion, route revision, route closure and ETA policy unset/configured behavior.
7. Verify the rider's persisted route API and Admin configuration read/write using the isolated application deployment. Capture evidence before considering a shared-environment release.

### Rollback and recovery
- Preferred operational rollback is application rollback plus disabling MULTI_ORDER_BATCHING_ENABLED, INDEPENDENT_CHECKOUT_BATCHING_ENABLED and ADD_ORDERS_AFTER_ROUTE_START_ENABLED in Admin. This stops new route combinations without deleting route history.
- Do not drop V71 tables or V70/V71 columns after routes have been created; doing so destroys dispatch history and may break a running application version.
- If a migration fails before any route data exists, stop deployment. Inspect Flyway history and Oracle dictionary objects first. A DBA must prepare and review a schema-specific cleanup/repair script that drops only objects created by the failed migration, in dependency order, and then reconcile Flyway history. Do not blindly run DROP statements or Flyway repair against a shared schema.
- If route data exists, use a forward corrective migration; do not destructively roll back the route tables.
- No migration has been applied to staging or production as part of PR #490. No isolated Oracle rehearsal evidence is currently attached; this remains a merge/release gate.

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

The entity property map covers all 22 JPA entities. The SQL register summarizes every source SQL migration's created/altered tables, but it does not duplicate every JDBC-only table's full column declaration. The migration source remains authoritative for those exact DDL definitions; a live Oracle parity check is still required before claiming environment completeness.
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
| V69 | FINANCIAL_CONFIGURATION_AUDIT, SELLER_BILLING_DEBIT_NOTES, SELLER_TAX_PROFILE_VERSIONS | Extends GST_TAX_RULES, BUYER_PLATFORM_FEE_RULES, SELLER_PLATFORM_FEE_RULES, KU_FINANCIAL_TAX_PROFILE, DELIVERY_FINANCIAL_CLASSIFICATION and SELLER_BILLING_INVOICE_LINES/INVOICES with review, audit and tax-component metadata | New drafts default DRAFT/APPROVED=0/ACTIVE=0; existing V64 seller fee rules retain active state and are marked LEGACY_ACTIVE/LEGACY_INACTIVE; invoice tax status defaults NOT_ASSESSED; audit/debit-note rows have append-only triggers; invoice tax classification is immutable while paid/status fields remain mutable; debit notes are idempotent per invoice/key |

### Migration source coverage and baseline limitations
- SQL source files in the PR3 branch cover V22_1, V23–V40, V42–V46 and V49–V69. V14–V22, V41, V47 and V48 are Java migration classes under src/main/java/db/migration, not SQL resource files.
- V5 and V10–V13 were not found as SQL or Java migration files in the current recursive source tree. Do not invent DDL or describe V13 as an executable migration based on old documentation. Confirm any historical baseline or out-of-tree migration artifact through release records and the target environment's flyway_schema_history.
- V67–V69 source presence does not prove application to staging or production. PR3 adds no Oracle execution or migration verification.

## PR3 financial configuration and billing additions (source only)

- V69 adds `FINANCIAL_CONFIGURATION_AUDIT` for draft/approval/rejection events and `SELLER_BILLING_DEBIT_NOTES` linked to the existing invoice header. `SELLER_TAX_PROFILE_VERSIONS` stores immutable effective-dated seller tax-profile drafts; it is separate from the legacy current-profile projection and does not activate seller tax treatment. Seller platform-fee rules gain approval metadata; existing active/inactive state is preserved and labelled `LEGACY_ACTIVE` / `LEGACY_INACTIVE` rather than silently disabled. It also adds review metadata to `SELLER_PLATFORM_FEE_RULES`, preserves pre-existing V64 active/inactive behavior as LEGACY_ACTIVE/LEGACY_INACTIVE without treating it as newly approved, defaults new rules inactive, records legacy classification in the audit table, and makes commercial terms immutable after insertion. Tax-rule effective uniqueness now includes charge code; buyer-fee uniqueness is scoped by fee scope/reference/effective date. Debit notes use an invoice-scoped idempotency key; they do not update the original statement amount.
- V69 adds approval/review metadata and explicit configuration fields to existing V67 tax, buyer platform fee, KU legal/tax and delivery classification tables. Newly authored configuration is always `APPROVED=0` and `ACTIVE=0`; approval endpoint still forces `ACTIVE=0`.
- V69 adds invoice header document classification and tax status plus nullable invoice-line tax component columns. Existing rows default to `COMMERCIAL_STATEMENT` / `NOT_ASSESSED`; these values do not mean zero-rated, exempt or tax-free.
- The invoice tax component columns are persistence/read-model extension only. This PR does not calculate or assess statutory GST, activate tax rules, or issue a statutory tax invoice.
- No migration was run against Oracle. Fresh-install and upgrade validation must be performed in an isolated Oracle test environment before staging approval.

## Entity-level mapping boundary
There are 22 JPA entity classes in the current source tree. The entity property-to-column table below records the declared @Column/@JoinColumn/@Id mappings for all 22 classes; it must be reconciled against the actual migration-defined columns. JDBC-only tables listed in migrations also require SQL call-site mapping. No JPA-only assumption is used to infer foreign keys or cascade behavior.

## JPA entity property-to-column catalogue (22 entity classes)

These are the exact declared entity fields and @Column/@JoinColumn mappings read from the 22 entity source files. This catalogue describes ORM mappings, not a substitute for migration DDL. Where JPA does not declare an FK constraint, do not infer one. Types below are Java property types; Oracle storage type is governed by migration DDL.

| Entity / table | Property-to-column map (Java property = Oracle column) |
|---|---|
| UserEntity / USERS | userId=USER_ID; email=EMAIL; phone=PHONE; name=NAME; role=ROLE; locality=LOCALITY; address=ADDRESS; addressLine1=ADDRESS_LINE1; landmark=LANDMARK; formattedAddress=FORMATTED_ADDRESS; placeId=PLACE_ID; latitude=LATITUDE; longitude=LONGITUDE; isVerified=IS_VERIFIED; isAdmin=IS_ADMIN; accountStatus=ACCOUNT_STATUS; accountStatusReason=ACCOUNT_STATUS_REASON; accountStatusUpdatedAt=ACCOUNT_STATUS_UPDATED_AT; accountSuspendedUntil=ACCOUNT_SUSPENDED_UNTIL; avatarUrl=AVATAR_URL; createdAt=CREATED_AT; lastLogin=LAST_LOGIN. |
| UserSessionEntity / USER_SESSIONS | sessionToken=SESSION_TOKEN; userId=USER_ID; createdAt=CREATED_AT; expiresAt=EXPIRES_AT; absoluteExpiresAt=ABSOLUTE_EXPIRES_AT; e2eRunId=E2E_RUN_ID; activeRole=ACTIVE_ROLE. |
| UserAddressEntity / USER_ADDRESSES | addressId=ADDRESS_ID; userId=USER_ID; label=LABEL; addressLine1=ADDRESS_LINE1; landmark=LANDMARK; formattedAddress=FORMATTED_ADDRESS; placeId=PLACE_ID; latitude=LATITUDE; longitude=LONGITUDE; isDefault=IS_DEFAULT; createdAt=CREATED_AT; updatedAt=UPDATED_AT. |
| SellerEntity / SELLERS | sellerId=SELLER_ID; userId=USER_ID; storeName=STORE_NAME; ownerName=OWNER_NAME; email=EMAIL; phone=PHONE; avatarUrl=AVATAR_URL; category=CATEGORY; address=ADDRESS; locality=LOCALITY; distanceKm=DISTANCE_KM; latitude=LATITUDE; longitude=LONGITUDE; locationVerified=LOCATION_VERIFIED; rating=RATING; reviewCount=REVIEW_COUNT; status=STATUS; storeOpen=STORE_OPEN; complaintSuspended=COMPLAINT_SUSPENDED; complaintSuspendedAt=COMPLAINT_SUSPENDED_AT; complaintSuspensionReason=COMPLAINT_SUSPENSION_REASON; codEnabled=COD_ENABLED; gstNumber=GST_NUMBER; fssaiNumber=FSSAI_NUMBER; minOrderForFreeDelivery=MIN_ORDER_FREE_DELIVERY; baseDeliveryFee=BASE_DELIVERY_FEE; description=DESCRIPTION; registeredAt=REGISTERED_AT; approvedAt=APPROVED_AT; businessType=BUSINESS_TYPE; registeredBusinessName=REGISTERED_BUSINESS_NAME; shopNumber=SHOP_NUMBER; wardNumber=WARD_NUMBER; streetLocality=STREET_LOCALITY; pinCode=PIN_CODE; landmark=LANDMARK; gstVerificationStatus=GST_VERIFICATION_STATUS; fssaiVerificationStatus=FSSAI_VERIFICATION_STATUS; fssaiLicenseType=FSSAI_LICENSE_TYPE; fssaiExpiryDate=FSSAI_EXPIRY_DATE; openingTime=OPENING_TIME; closingTime=CLOSING_TIME; weeklyClosedDay=WEEKLY_CLOSED_DAY; preparationMinutes=PREPARATION_MINUTES; agreementVersion=AGREEMENT_VERSION; agreementAcceptedAt=AGREEMENT_ACCEPTED_AT; agreementAcceptedIp=AGREEMENT_ACCEPTED_IP; e2eRunId=E2E_RUN_ID. |
| ProductEntity / PRODUCTS | productId=PRODUCT_ID; seller=SELLER_ID (ManyToOne); title=TITLE; category=CATEGORY; description=DESCRIPTION; imageUrl=IMAGE_URL; mrp=MRP; sellerPrice=SELLER_PRICE; additionalDiscountPercent=ADDITIONAL_DISCOUNT_PCT; hsnCode=HSN_CODE; taxCategoryCode=TAX_CATEGORY_CODE; taxPriceMode=TAX_PRICE_MODE; effectivePrice=EFFECTIVE_PRICE (read-only); stock=STOCK; unit=UNIT; tags=TAGS; isFeatured=IS_FEATURED; createdAt=CREATED_AT; updatedAt=UPDATED_AT; e2eRunId=E2E_RUN_ID. |
| OrderEntity / ORDERS | orderId=ORDER_ID; buyerName=BUYER_NAME; buyerPhone=BUYER_PHONE; buyerEmail=BUYER_EMAIL; buyerUserId=BUYER_USER_ID; deliveryAddress=DELIVERY_ADDRESS; deliveryLocality=DELIVERY_LOCALITY; deliveryLatitude=DELIVERY_LATITUDE; deliveryLongitude=DELIVERY_LONGITUDE; deliveryPlaceId=DELIVERY_PLACE_ID; seller=SELLER_ID (ManyToOne); checkoutGroupId=CHECKOUT_GROUP_ID; fulfilmentStatus=FULFILMENT_STATUS; fulfilmentMode=FULFILMENT_MODE; riderPayoutSnapshot=RIDER_PAYOUT_SNAPSHOT; riderPayoutSnapshottedAt=RIDER_PAYOUT_SNAPSHOTTED_AT; combinedDeliveryBatchId=COMBINED_DELIVERY_BATCH_ID; subtotal=SUBTOTAL; billDiscountAmount=BILL_DISCOUNT_AMOUNT; couponDiscountAmount=COUPON_DISCOUNT_AMOUNT; couponCode=COUPON_CODE; deliveryFee=DELIVERY_FEE; isFreeDelivery=IS_FREE_DELIVERY; totalAmount=TOTAL_AMOUNT; paymentMethod=PAYMENT_METHOD; paymentStatus=PAYMENT_STATUS; status=STATUS; deliveryAgent=DELIVERY_AGENT_ID (ManyToOne); deliveryOtp=DELIVERY_OTP; distanceKm=DISTANCE_KM; estimatedDeliveryMins=ESTIMATED_DELIVERY_MINS; e2eRunId=E2E_RUN_ID; placedAt=PLACED_AT; deliveredAt=DELIVERED_AT; updatedAt=UPDATED_AT; items=OneToMany ORDER_ITEMS. |
| OrderItemEntity / ORDER_ITEMS | itemId=ITEM_ID; order=ORDER_ID (ManyToOne); product=PRODUCT_ID (ManyToOne); quantity=QUANTITY; unitPrice=UNIT_PRICE; negotiatedPrice=NEGOTIATED_PRICE; totalPrice=TOTAL_PRICE. |
| DeliveryAgentEntity / DELIVERY_AGENTS | agentId=AGENT_ID; userId=USER_ID; fullName=FULL_NAME; phone=PHONE; email=EMAIL; avatarUrl=AVATAR_URL; vehicleType=VEHICLE_TYPE; vehicleNumber=VEHICLE_NUMBER; licenseNumber=LICENSE_NUMBER; status=STATUS; availableForJobs=AVAILABLE_FOR_JOBS; rating=RATING; totalTrips=TOTAL_TRIPS; todayEarnings=TODAY_EARNINGS; totalEarnings=TOTAL_EARNINGS; currentLocality=CURRENT_LOCALITY; wardNumber=WARD_NUMBER; currentLatitude=CURRENT_LATITUDE; currentLongitude=CURRENT_LONGITUDE; locationUpdatedAt=LOCATION_UPDATED_AT; registeredAt=REGISTERED_AT. |
| DailyHelpServiceEntity / DAILY_HELP_SERVICES | serviceId=SERVICE_ID; category=CATEGORY; name=NAME; description=DESCRIPTION; pricingUnit=PRICING_UNIT; pricePerHour=PRICE_PER_HOUR; minHours=MIN_HOURS; imageUrl=IMAGE_URL; active=ACTIVE; createdAt=CREATED_AT; updatedAt=UPDATED_AT; e2eRunId=E2E_RUN_ID. |
| DailyHelpProfessionalEntity / DAILY_HELP_PROFESSIONALS | professionalId=PROFESSIONAL_ID; userId=USER_ID; fullName=FULL_NAME; phone=PHONE; rating=RATING; reviewCount=REVIEW_COUNT; currentLocality=CURRENT_LOCALITY; wardNumber=WARD_NUMBER; status=STATUS; verified=VERIFIED; currentLatitude=CURRENT_LATITUDE; currentLongitude=CURRENT_LONGITUDE; registeredAt=REGISTERED_AT; updatedAt=UPDATED_AT. |
| DailyHelpProfessionalSlotEntity / DAILY_HELP_PROFESSIONAL_SLOTS | slotId=SLOT_ID; professional=PROFESSIONAL_ID (ManyToOne); slotDate=SLOT_DATE; startTime=START_TIME; endTime=END_TIME; status=STATUS; bookingId=BOOKING_ID; createdAt=CREATED_AT; updatedAt=UPDATED_AT; e2eRunId=E2E_RUN_ID. |
| DailyHelpBookingEntity / DAILY_HELP_BOOKINGS | bookingId=BOOKING_ID; service=SERVICE_ID (ManyToOne); professional=PROFESSIONAL_ID (ManyToOne); buyerName=BUYER_NAME; buyerPhone=BUYER_PHONE; address=ADDRESS; locality=LOCALITY; scheduledStart=SCHEDULED_START; requestedHours=REQUESTED_HOURS; hourlyRate=HOURLY_RATE; estimatedTotal=ESTIMATED_TOTAL; status=STATUS; startOtp=START_OTP; otpExpiresAt=OTP_EXPIRES_AT; otpAttempts=OTP_ATTEMPTS; otpVerifiedAt=OTP_VERIFIED_AT; serviceStartedAt=SERVICE_STARTED_AT; serviceCompletedAt=SERVICE_COMPLETED_AT; completionOtp=COMPLETION_OTP; completionOtpAttempts=COMPLETION_OTP_ATTEMPTS; completionOtpVerifiedAt=COMPLETION_OTP_VERIFIED_AT; completionOverrideReason=COMPLETION_OVERRIDE_REASON; completionOverrideBy=COMPLETION_OVERRIDE_BY; completionOverrideAt=COMPLETION_OVERRIDE_AT; e2eRunId=E2E_RUN_ID; createdAt=CREATED_AT; updatedAt=UPDATED_AT. |
| AuthOtpEntity / AUTH_OTPS | otpId=OTP_ID; identifier=IDENTIFIER; otpCode=OTP_CODE; otpType=OTP_TYPE; isUsed=IS_USED; attempts=ATTEMPTS; expiresAt=EXPIRES_AT; createdAt=CREATED_AT. |
| BillDiscountEntity / BILL_DISCOUNTS | ruleId=RULE_ID; seller=SELLER_ID (ManyToOne); minBillAmount=MIN_BILL_AMOUNT; discountPercentage=DISCOUNT_PCT; flatDiscount=FLAT_DISCOUNT; description=DESCRIPTION; createdAt=CREATED_AT. |
| PortalHandoffEntity / AUTH_PORTAL_HANDOFFS | codeHash=CODE_HASH; sessionToken=SESSION_TOKEN; role=TARGET_ROLE; createdAt=CREATED_AT; expiresAt=EXPIRES_AT; consumedAt=CONSUMED_AT. |
| SearchTrendEntity / SEARCH_TRENDS | searchId=SEARCH_ID; queryText=QUERY_TEXT; normalizedQuery=NORMALIZED_QUERY; userId=USER_ID; createdAt=CREATED_AT. |
| SellerDocumentEntity / SELLER_DOCUMENTS | documentId=DOCUMENT_ID; sellerId=SELLER_ID; documentType=DOCUMENT_TYPE; fileName=FILE_NAME; contentType=CONTENT_TYPE; fileSize=FILE_SIZE; documentData=DOCUMENT_DATA (lazy BLOB); verificationStatus=VERIFICATION_STATUS; scanStatus=SCAN_STATUS; scanResult=SCAN_RESULT; scannedAt=SCANNED_AT; scannerVersion=SCANNER_VERSION; verifiedBy=VERIFIED_BY; verifiedAt=VERIFIED_AT; rejectionReason=REJECTION_REASON; uploadedAt=UPLOADED_AT. |
| SellerRegistrationDraftEntity / SELLER_REGISTRATION_DRAFTS | userId=USER_ID; draftJson=DRAFT_JSON (CLOB); currentStep=CURRENT_STEP; updatedAt=UPDATED_AT. |
| SellerServiceAreaConfigEntity / SELLER_SERVICE_AREA_CONFIG | configKey=CONFIG_KEY; centerLatitude=CENTER_LATITUDE; centerLongitude=CENTER_LONGITUDE; radiusKm=RADIUS_KM; enabled=ENABLED; configVersion=CONFIG_VERSION; updatedBy=UPDATED_BY; updatedAt=UPDATED_AT. |
| SellerServiceAreaConfigHistoryEntity / SELLER_SERVICE_AREA_CONFIG_HISTORY | historyId=HISTORY_ID; configKey=CONFIG_KEY; centerLatitude=CENTER_LATITUDE; centerLongitude=CENTER_LONGITUDE; radiusKm=RADIUS_KM; enabled=ENABLED; configVersion=CONFIG_VERSION; updatedBy=UPDATED_BY; updatedAt=UPDATED_AT. |
| AdminMfaFactorEntity / ADMIN_MFA_FACTORS | userId=USER_ID; encryptedSecret=ENCRYPTED_SECRET; enabled=ENABLED; stepUpTokenHash=STEP_UP_TOKEN_HASH; stepUpSessionHash=STEP_UP_SESSION_HASH; stepUpExpiresAt=STEP_UP_EXPIRES_AT; lastTotpCounter=LAST_TOTP_COUNTER; createdAt=CREATED_AT; updatedAt=UPDATED_AT. |
| AdminMfaRecoveryCodeEntity / ADMIN_MFA_RECOVERY_CODES | codeHash=CODE_HASH; userId=USER_ID; usedAt=USED_AT; createdAt=CREATED_AT. |

### Java migration catalogue (source read)

- V14 NegotiationChatSchema: creates NEGOTIATION_CHATS (CHAT_ID, PRODUCT_ID, SELLER_ID, BUYER_NAME, BUYER_EMAIL, CURRENT_AGREED_PRICE, LAST_UPDATED) and CHAT_MESSAGES (MESSAGE_ID, CHAT_ID, SENDER_ROLE, SENDER_NAME, MESSAGE_TEXT, OFFER_PRICE, OFFER_STATUS, CREATED_AT); creates seller/product/buyer/chat/time indexes; idempotently tolerates existing tables/indexes.
- V15 E2eRunScopedCleanup: adds E2E_RUN_ID to ORDERS, DAILY_HELP_BOOKINGS, NEGOTIATION_CHATS and USER_SESSIONS; adds indexes.
- V16 Link_role_profiles_to_users: adds USER_ID to SELLERS, DELIVERY_AGENTS and DAILY_HELP_PROFESSIONALS; links only uniquely matched normalized email/phone; adds indexes and FKs to USERS.
- V17 Admin_account_permissions_control: adds USERS.ACCOUNT_STATUS, ACCOUNT_STATUS_REASON, ACCOUNT_STATUS_UPDATED_AT, ACCOUNT_SUSPENDED_UNTIL; creates ADMIN_ACCOUNT_AUDIT with actor/target/action/status/reason/time and actor/target indexes.
- V18 Seller_and_rider_availability: adds SELLERS.STORE_OPEN and DELIVERY_AGENTS.AVAILABLE_FOR_JOBS.
- V19 Multi_seller_delivery_foundation: adds seller latitude/longitude/location verified and order checkout group/fulfilment status; creates DELIVERY_CONFIGURATION with radius, seller cap, route, customer fee, rider payout, wait and fallback/pickup flags; seeds config ID 1.
- V20 Pickup_fulfilment_and_rider_payout_snapshots: adds ORDERS.FULFILMENT_MODE, RIDER_PAYOUT_SNAPSHOT, RIDER_PAYOUT_SNAPSHOTTED_AT, COMBINED_DELIVERY_BATCH_ID; backfills fulfilment mode DELIVERY.
- V21 Configurable_otp_resend_timeout: adds DELIVERY_CONFIGURATION.OTP_RESEND_TIMEOUT_SECONDS default 20; normalizes values outside 5–300 to 20.
- V22 BargainLifecycleAndNotifications: adds NEGOTIATION_CHATS.BARGAIN_STATUS, EXPIRES_AT, CLOSED_AT; backfills status/expiry; creates BARGAIN_NOTIFICATIONS (notification, chat, recipient, role, event, message, read state/timestamps) and indexes.
- V41 Partner_ward_numbers: adds DELIVERY_AGENTS.WARD_NUMBER and DAILY_HELP_PROFESSIONALS.WARD_NUMBER.
- V47 DailyHelpCompletionOtpAndOverride: adds DAILY_HELP_BOOKINGS.COMPLETION_OTP, COMPLETION_OTP_ATTEMPTS, COMPLETION_OTP_VERIFIED_AT, COMPLETION_OVERRIDE_REASON, COMPLETION_OVERRIDE_BY, COMPLETION_OVERRIDE_AT.
- V48 is a Java migration and adds DELIVERY_CONFIGURATION.ESTIMATED_DELIVERY_MINS NUMBER(3). The Java migration inventory covers V14–V22, V41, V47 and V48; the other source files are SQL resources.

### Remaining schema parity checks
The JPA field map now covers all 22 entity classes. It does not imply every entity field has a corresponding migration in this repository: some initial tables are baseline schema objects. The exhaustive final parity step is to compare this source catalogue against approved read-only Oracle USER_TAB_COLUMNS, USER_CONSTRAINTS, USER_CONS_COLUMNS, USER_INDEXES and Flyway schema history for the named environment. No environment database was queried in this documentation PR.


## Proposed clean-start schema strategy

See [Clean-start simplification plan](CLEAN-START-SIMPLIFICATION-PLAN.md) for the proposed fresh-schema baseline, legacy table/column removal inventory and reset rehearsal. This section does not authorize a reset. Existing Flyway migrations must not be rewritten for an environment where they have already been applied; a clean baseline is only for a verified new empty schema, with a separate forward-migration path where history must be retained. The target Oracle database/schema must be explicitly identified and backed up before any destructive operation.


---

## Migration and persistence inventory

### Complete migration filename inventory at main `3772bde4`

```text
V1__fresh_oracle_foundation.sql
V14__NegotiationChatSchema.java
V15__E2eRunScopedCleanup.java
V16__Link_role_profiles_to_users.java
V17__Admin_account_permissions_control.java
V18__Seller_and_rider_availability.java
V19__Multi_seller_delivery_foundation.java
V20__Pickup_fulfilment_and_rider_payout_snapshots.java
V21__Configurable_otp_resend_timeout.java
V22__BargainLifecycleAndNotifications.java
V22_1__seller_compliance_and_documents.sql
V23__seller_service_area_config.sql
V24__seller_service_area_audit_history.sql
V25__seller_registration_drafts.sql
V26__seller_document_malware_scan_quarantine.sql
V27__seller_onboarding_leads.sql
V28__seller_registration_otp_admin_config.sql
V29__registration_otp_config_audit.sql
V30__allow_seller_registration_otp_types.sql
V31__persist_portal_handoffs.sql
V32__tag_synthetic_e2e_fixtures.sql
V33__api_rate_limit_buckets.sql
V34__enforce_one_default_address_per_user.sql
V35__bind_active_role_to_user_sessions.sql
V36__serialize_e2e_cleanup_transactions.sql
V37__shared_seller_applications.sql
V38__link_seller_users_to_shared_applications.sql
V39__admin_order_operations.sql
V40__privacy_and_compliance_controls.sql
V41__Partner_ward_numbers.java
V42__daily_help_turnaround_configuration.sql
V43__hash_session_tokens_at_rest.sql
V44__admin_security_audit_events.sql
V45__admin_totp_mfa.sql
V46__session_idle_timeout_and_rotation.sql
V47__DailyHelpCompletionOtpAndOverride.java
V48__Configurable_buyer_delivery_eta.java
V49__seller_direct_payment_lifecycle.sql
V50__extend_order_payment_status_for_seller_upi.sql
V51__seller_item_returns_and_agent_pickup.sql
V52__configurable_item_return_policies.sql
V53__non_returnable_default_and_product_overrides.sql
V54__seller_invoice_inventory_and_commercial_plans.sql
V55__seller_subscription_billing_and_ledger_reversals.sql
V56__effective_dated_seller_commercial_terms.sql
V57__configurable_seller_document_malware_scanning.sql
V58__production_order_complaint_workflow.sql
V59__complaint_seller_suspension.sql
V60__complaint_sla_reminder_idempotency.sql
V61__seller_order_item_unavailability_and_refunds.sql
V62__configurable_seller_complaint_suspension_threshold.sql
V63__seller_prepaid_wallet.sql
V64__seller_platform_fee_rules_and_order_snapshots.sql
V65__seller_billing_invoices_and_allocations.sql
V66__seller_billing_completion.sql
V67__order_financial_snapshot_foundation.sql
V68__admin_order_refund_commission_basis.sql
V69__financial_configuration_audit_and_invoice_tax_components.sql
V70__configurable_delivery_route_capacity.sql
V71__persisted_delivery_routes.sql
V72__seller_delivery_liability_and_rider_payout_ledgers.sql
V73__route_level_delivery_payout_ledger.sql
V74__seller_delivery_billing_line_types.sql
V75__seller_fault_cancellation_rider_only_liability.sql
V76__seller_credit_policy_and_enforcement.sql
V76_1__Backfill_verified_role_profile_owners.java
V77__Require_immutable_role_profile_ownership.java
V78__Backfill_canonical_buyer_addresses.sql
```

### Current persistence domains and source ownership

| Domain | Primary source records / tables | Authority and notes |
|---|---|---|
| Identity/session | `USERS`, `USER_SESSIONS`, `AUTH_OTPS`, `USER_ADDRESSES`, role-profile tables | Session/user/role binding and saved-address ownership are backend-enforced; session tokens are hashed at rest; OTPs are hashed and short-lived. |
| Seller onboarding | `SELLER_REGISTRATION_DRAFTS`, seller application/lead tables, `SELLER_DOCUMENTS` | Draft, lead, application, document and active seller profile are separate states/records. |
| Catalogue/commerce | `SELLERS`, `PRODUCTS`, `BILL_DISCOUNTS`, `ORDERS`, `ORDER_ITEMS` | Seller/product/order entities coexist with JDBC-managed domain tables; order state is not replaced by route projection. |
| Forward delivery | `DELIVERY_AGENTS`, `DELIVERY_ROUTES`, `DELIVERY_ROUTE_ORDERS`, `DELIVERY_ROUTE_STOPS`, `DELIVERY_PAYOUT_LEDGER` | Rider profile and route/stop dispatch projections; route payout is one idempotent ledger entry; `ORDERS` remains commercial/state authority. |
| Daily Help | `DAILY_HELP_SERVICES`, `DAILY_HELP_PROFESSIONALS`, `DAILY_HELP_PROFESSIONAL_SLOTS`, `DAILY_HELP_BOOKINGS` | Catalogue, provider, slot and booking records have separate lifecycle responsibilities. |
| Returns/adjustments | `SELLER_RETURN_CASES`, `SELLER_RETURN_EVENTS`, order adjustment/refund records | Return pickup is distinct from forward delivery. Adjustment/refund records append evidence and preserve original order facts. |
| Seller finance | `ORDER_FINANCIAL_SNAPSHOTS`, `SELLER_COMMERCIAL_TERMS`, `SELLER_PLATFORM_FEE_RULES`, `SELLER_ORDER_CHARGES`, `SELLER_COMMISSION_LEDGER`, `SELLER_DELIVERY_CHARGE_LEDGER`, subscription/billing invoice and allocation tables, prepaid wallet records | Snapshot-first historical terms and append-only ledger/adjustment model. Commercial statements are not statutory tax invoices. |
| Platform controls | rate-limit buckets, portal handoffs, MFA factors/recovery codes, privacy/compliance records, admin audit, E2E run fixtures | Sensitive operations have dedicated audit/guard records; E2E cleanup is run-scoped. |

### ORM, JDBC and schema ownership

- The repository has 22 JPA entity source files and 49 production DTO source files plus 2 DTO test files in the current backend tree. This count excludes records/maps created dynamically and does not mean every persisted table has an entity.
- A material portion of finance, billing, routes, returns, privacy and audit persistence is accessed through JDBC/native SQL. Entity annotations alone are not a full schema catalogue.
- Flyway remains the schema authority. Hibernate DDL generation is disabled/validate-only in checked-in application configuration. The schema ownership audit is lexical and cannot detect environment-variable overrides, dynamically assembled SQL, stored procedures, triggers or external writers.
- V71 introduces persisted route records; V70 introduces configurable route capacity. V72–V75 add immutable delivery economics snapshots, seller delivery/rider payout ledgers, route-level payout identity and seller billing source types. Route membership/stop tables remain dispatch projections and must not be treated as the commercial order source of truth.
- Migration presence, source tests and migration ordering do not prove the migration history or current data state of the shared Oracle database.

### Required live-schema verification before declaring database parity

1. Confirm target account, service, schema owner and environment identity using approved read-only evidence.
2. Read `flyway_schema_history` and compare checksums/versions with the repository.
3. Inspect table/column types, nullability, defaults, PK/FK, unique constraints, indexes, sequences, triggers and views against migrations and all SQL call sites.
4. Run read-only null/duplicate/linkage and financial snapshot coverage queries approved for the environment.
5. Rehearse the full migration chain against a disposable Oracle schema/database, never shared staging or a presumed production target.
6. Record backup/restore rehearsal evidence separately. No such live inspection or rehearsal is claimed by this source audit.


## V76 — seller credit policy and enforcement

V76 adds the seller credit collection/enforcement foundation:

- `SELLER_CREDIT_ENFORCEMENT_CONFIG`: one global OFF/WARN_ONLY/ENFORCE gate, seeded to WARN_ONLY.
- `SELLER_CREDIT_POLICIES`: per-seller PREPAID/POSTPAID mode, minimum prepaid balance, credit limit, due days, grace days, explicit POSTPAID approval metadata and an administrator-controlled manual acceptance pause.
- `SELLER_CREDIT_NOTICES`: idempotent persisted notices for prepaid exposure, minimum balance, postpaid credit-limit/overdue warnings, verified top-ups and manual pauses.
- `SELLER_CREDIT_AUDIT`: append-only audit trail for policy, POSTPAID approval, manual pause/unpause and global gate changes.

A missing seller policy row resolves to PREPAID, minimum prepaid balance ₹0, credit limit ₹0, due days 7, grace days 3 and not paused. No existing seller is automatically paused. POSTPAID cannot be selected without an explicit admin approval and a reason/evidence reference.

Exposure calculation uses existing append-only billing sources:
- PREPAID exposure = unbilled commission/reversal, seller platform fee and seller delivery liabilities less verified prepaid balance, floored at zero.
- POSTPAID exposure = the same unbilled charges plus unpaid commercial/subscription invoices less verified prepaid balance, floored at zero.

The acceptance gate is evaluated only for PLACED → ACCEPTED_BY_SELLER. WARN_ONLY records notices without blocking. ENFORCE blocks only a new acceptance when the configured prepaid/credit/overdue rule is breached. Already accepted orders continue through fulfilment; automatic seller suspension is not implemented. Manual administrator pause is separately audited and applies only to new acceptances.

Seller row locking serializes acceptance checks with verified top-up allocation and invoice allocation. Top-up credits remain unavailable until admin verification. New commercial statements use the seller's configured due-days value; existing issued invoice due dates and financial rows are not rewritten.

**Migration safety:** V76 is additive. It does not reset Oracle, rewrite historical orders, activate tax/fee rules, change seller-direct buyer payment, or execute a migration in staging/production. File presence is not proof of application; rehearse the complete migration chain in an isolated Oracle schema before requesting staging approval.

### JPA mapping and persistence-boundary alignment

Flyway remains authoritative and Hibernate schema generation remains disabled.
The seller product creation path supplies the existing V67
`PRODUCTS.TAX_PRICE_MODE` default `UNCONFIGURED` explicitly; a null value sent by
Hibernate does not acquire Oracle's column default. Existing product tax
classification and HSN/category metadata are not changed by product edits.
The product entity also defaults both its Lombok builder and normal constructor
to the same unconfigured state, which does not imply GST approval or a zero tax
rate.

Seller product writes validate the persisted, trimmed title (255), category
(100), image URL (500), unit (50), joined tags (500), monetary precision
(`NUMBER(10,2)`), and existing discount bounds before repository writes,
including service calls outside the HTTP controller. Registration verifies a
trimmed full name of at most 150 characters and a role-specific ward number
(seller 40, delivery/Daily Help 30) before OTP verification or persistence.
The JPA metadata reflects existing NOT NULL product tax mode, seller status and
GST/FSSAI verification statuses, account status, and rider name/phone lengths.
Seller constructors use the V22.1 compliance-column default `NOT_SUBMITTED`
when no status is supplied, while registration preserves explicit `PENDING`
status for submitted numbers; neither default implies verification.
No DDL or historical migration changes are needed. Oracle character-length
semantics, metadata and full independently isolated Oracle/JPA write/read
validation remain deployment verification requirements.
