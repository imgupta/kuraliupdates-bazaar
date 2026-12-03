# JPA schema coverage audit

## Purpose and evidence boundary

This is a repository-derived reconciliation starting point for the JPA-only Oracle rebuild. It is not a declaration that every historical table is still active, nor a substitute for a live Oracle dictionary export.

Inputs inspected:
- 45 SQL migration files under `src/main/resources/db/migration` (V22_1 and V23–V69).
- 12 Java migration classes under `src/main/java/db/migration` (V14–V22, V41, V47, V48).
- 22 current JPA entity classes under `com/kuraliupdates/bazaar/entity`.
- Repository interfaces were enumerated, but repository enumeration alone does not establish that a table is fully represented.

The SQL migration directory begins at V22_1; this audit does not claim to have a complete historical baseline for objects created before that point. The Java migrations were inspected for table creation and index creation, but dynamic DDL and conditional column alterations require a deeper line-by-line review.

## Existing entity-to-table mappings

| Entity class | Table |
|---|---|
| `AdminMfaFactorEntity` | `ADMIN_MFA_FACTORS` |
| `AdminMfaRecoveryCodeEntity` | `ADMIN_MFA_RECOVERY_CODES` |
| `AuthOtpEntity` | `AUTH_OTPS` |
| `BillDiscountEntity` | `BILL_DISCOUNTS` |
| `DailyHelpBookingEntity` | `DAILY_HELP_BOOKINGS` |
| `DailyHelpProfessionalEntity` | `DAILY_HELP_PROFESSIONALS` |
| `DailyHelpProfessionalSlotEntity` | `DAILY_HELP_PROFESSIONAL_SLOTS` |
| `DailyHelpServiceEntity` | `DAILY_HELP_SERVICES` |
| `DeliveryAgentEntity` | `DELIVERY_AGENTS` |
| `OrderEntity` | `ORDERS` |
| `OrderItemEntity` | `ORDER_ITEMS` |
| `PortalHandoffEntity` | `AUTH_PORTAL_HANDOFFS` |
| `ProductEntity` | `PRODUCTS` |
| `SearchTrendEntity` | `SEARCH_TRENDS` |
| `SellerDocumentEntity` | `SELLER_DOCUMENTS` |
| `SellerEntity` | `SELLERS` |
| `SellerRegistrationDraftEntity` | `SELLER_REGISTRATION_DRAFTS` |
| `SellerServiceAreaConfigEntity` | `SELLER_SERVICE_AREA_CONFIG` |
| `SellerServiceAreaConfigHistoryEntity` | `SELLER_SERVICE_AREA_CONFIG_HISTORY` |
| `UserAddressEntity` | `USER_ADDRESSES` |
| `UserEntity` | `USERS` |
| `UserSessionEntity` | `USER_SESSIONS` |
| `ApiRateLimitBucketEntity` + `ApiRateLimitBucketId` | `API_RATE_LIMIT_BUCKETS` |
| `DeliveryConfigurationEntity` | `DELIVERY_CONFIGURATION` |
| `AdminAccountAuditEntity` | `ADMIN_ACCOUNT_AUDIT` |
| `E2eCleanupMutexEntity` | `E2E_CLEANUP_MUTEX` |
| `NegotiationChatEntity` | `NEGOTIATION_CHATS` |
| `ChatMessageEntity` | `CHAT_MESSAGES` |
| `BargainNotificationEntity` | `BARGAIN_NOTIFICATIONS` |

## Migration-discovered table candidates

The following names were found in SQL/Java migration DDL as created or altered. “No direct JPA entity found” means the current entity directory did not contain an obvious one-to-one mapping; it does not prove the table is still used or should be dropped.

| Table | Current entity coverage | Required disposition |
|---|---|---|
| `ADMIN_ACCOUNT_AUDIT` | JPA entity added | V17 DDL and indexes mapped; confirm call-site and exact index parity in full audit |
| `ADMIN_MFA_FACTORS` | Existing JPA entity | Migration-created or altered; verify live use and full column parity |
| `ADMIN_MFA_RECOVERY_CODES` | Existing JPA entity | Migration-created or altered; verify live use and full column parity |
| `ADMIN_ORDER_EVENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `ADMIN_ORDER_NOTES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `ADMIN_ORDER_NOTICE_OUTBOX` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `ADMIN_ORDER_REFUNDS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `API_RATE_LIMIT_BUCKETS` | JPA entity added | V33 DDL and active ApiRateLimitService JdbcTemplate usage inspected |
| `AUTH_OTPS` | Existing JPA entity | Migration-created or altered; verify live use and full column parity |
| `AUTH_PORTAL_HANDOFFS` | Existing JPA entity | Migration-created or altered; verify live use and full column parity |
| `BARGAIN_NOTIFICATIONS` | JPA entity added | V22 DDL and active NegotiationChatService SQL inspected |
| `BUYER_CHECKOUT_IDEMPOTENCY` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `BUYER_PLATFORM_FEE_RULES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `CHAT_MESSAGES` | JPA entity added | V14 DDL and active NegotiationChatService SQL inspected |
| `DELIVERY_CONFIGURATION` | JPA entity added | V19 DDL mapped; confirm call-site and exact column precision/default parity |
| `DELIVERY_FINANCIAL_CLASSIFICATION` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `E2E_CLEANUP_MUTEX` | JPA entity added | V36 DDL and active E2eRunCleanupService row-lock usage inspected; singleton seed still required |
| `FINANCIAL_CONFIGURATION_AUDIT` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `GST_TAX_RULES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `KU_COMPLIANCE_CONFIG` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `KU_FINANCIAL_TAX_PROFILE` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `KU_PRIVACY_NOTICE_ACKS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `KU_PRIVACY_REQUESTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `KU_RETURN_POLICIES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `KU_RETURN_POLICY_EVENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `KU_SECURITY_AUDIT_EVENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `NEGOTIATION_CHATS` | JPA entity added | V14/V15/V22 DDL and active NegotiationChatService SQL inspected; confirm every selected/updated column in final parity test |
| `ORDER_FINANCIAL_COMPONENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `ORDER_FINANCIAL_SNAPSHOTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `ORDER_ISSUES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `ORDER_ISSUE_AUDIT` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `ORDER_ISSUE_MESSAGES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `ORDER_SELLER_PAYMENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SECURITY_AUDIT_EVENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_AI_USAGE_LEDGER` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_APPLICATIONS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_APPLICATION_AUDIT` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_APPLICATION_DOCUMENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_ADJUSTMENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_ALLOCATIONS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_CAMPAIGNS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_CREDIT_NOTES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_DEBIT_NOTES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_INVOICES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_INVOICE_LINES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_NOTICE_OUTBOX` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_PAYMENT_INSTRUCTIONS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_BILLING_TAX_PROFILES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_COMMERCIAL_TERMS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_COMMISSION_LEDGER` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_COMPLAINT_POLICY_AUDIT` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_DOCUMENTS` | Existing JPA entity | Migration-created or altered; verify live use and full column parity |
| `SELLER_ONBOARDING_LEADS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_ONBOARDING_LEAD_AUDIT` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_ONBOARDING_LEAD_NOTES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_ORDER_ADJUSTMENT_BATCHES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_ORDER_ADJUSTMENT_EVENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_ORDER_ADJUSTMENT_ITEMS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_ORDER_CHARGES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_PAYMENT_AUDIT` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_PAYMENT_DESTINATIONS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_PLATFORM_FEE_RULES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_PREPAID_LEDGER` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_PREPAID_TOPUPS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_PREPAID_TOPUP_PROOFS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_PURCHASE_INVOICES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_PURCHASE_INVOICE_ITEMS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_REGISTRATION_DRAFTS` | Existing JPA entity | Migration-created or altered; verify live use and full column parity |
| `SELLER_REGISTRATION_OTP_CONFIG` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_REGISTRATION_OTP_CONFIG_AUDIT` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_RETURN_CASES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_RETURN_EVENTS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_SERVICE_AREA_CONFIG` | Existing JPA entity | Migration-created or altered; verify live use and full column parity |
| `SELLER_SERVICE_AREA_CONFIG_HISTORY` | Existing JPA entity | Migration-created or altered; verify live use and full column parity |
| `SELLER_SUBSCRIPTION_INVOICES` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `SELLER_TAX_PROFILE_VERSIONS` | No direct JPA entity found | Migration-created or altered; verify live use and full column parity |
| `USER_SESSIONS` | Existing JPA entity | Migration-created or altered; verify live use and full column parity |

## Java-migration-only table definitions found

- `NEGOTIATION_CHATS`, `CHAT_MESSAGES` (V14)
- `ADMIN_ACCOUNT_AUDIT` (V17)
- `DELIVERY_CONFIGURATION` (V19)
- `BARGAIN_NOTIFICATIONS` (V22)

V15, V16, V18, V20, V21, V41, V47 and V48 also modify existing schema and/or add indexes/columns; their effects must be captured in the column/index parity pass.

## Oracle-specific objects explicitly found in migration source

### Triggers
- `TRG_SELLER_TOPUP_REVIEW_STATE` (V66)
- `TRG_ORDER_FINANCIAL_SNAPSHOT_IMMUTABLE`, `TRG_ORDER_FINANCIAL_COMPONENT_IMMUTABLE` (V67)
- `TRG_SELLER_FEE_IMMUTABLE`, `TRG_SELLER_TAX_IMMUTABLE`, `TRG_SELLER_TAX_NO_DELETE`, `TRG_FIN_CONFIG_AUDIT_IMMUTABLE`, `TRG_SELLER_DEBIT_IMMUTABLE`, `TRG_SELLER_INV_TAX_IMMUTABLE` (V69)

### Function-based index
- `UX_USER_ADDRESS_ONE_DEFAULT` (V34), expression must be taken from migration source and verified against `USER_IND_EXPRESSIONS`.

### Index families
Migrations V22_1–V69 define indexes for seller documents/onboarding, API rate limiting, E2E cleanup, seller applications, admin order/privacy/security, MFA/session lifecycle, direct payments, returns, commercial terms, complaints, adjustments, prepaid wallet, billing, tax configuration and immutable financial snapshots. Exact index definitions and column order must be reconciled from source and live metadata; this summary intentionally does not synthesize DDL.

## Required next reconciliation

1. For every candidate table, inspect the full migration DDL and current Java call sites (JPA, JdbcTemplate, JDBC, native SQL and stored-object calls).
2. Capture the live staging schema inventory with the updated read-only script and reconcile table/column definitions, defaults, constraints, indexes and all non-table objects.
3. Mark each table as **JPA-owned**, **Oracle-specific support object**, or **proven obsolete** with evidence. Do not infer obsolescence from lack of an entity or repository.
4. For JPA-owned tables, implement and test exact entity parity. For support objects, add ordered Oracle bootstrap SQL plus metadata assertions.
5. Only after this manifest has no unresolved entries can Flyway be removed and the guarded staging reset be considered.

## Status

- [x] Enumerated the initial 22 entity classes; added 7 JPA mappings for active migration-backed tables (29 entity classes plus 1 composite ID class).
- [x] Enumerated 45 SQL migration files and 12 Java migration classes.
- [x] Extracted initial migration-created/altered table candidates and explicitly named trigger/function-index objects.
- [ ] Complete line-by-line SQL and Java migration reconciliation.
- [ ] Reconcile repository/service SQL call sites and prove live usage.
- [ ] Import live Oracle dictionary inventory.
- [ ] Decide JPA ownership versus Oracle support object versus evidenced obsolete.
- [ ] Complete entity and bootstrap parity tests.
