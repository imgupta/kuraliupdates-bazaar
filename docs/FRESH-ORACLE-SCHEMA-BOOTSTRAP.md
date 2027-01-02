# Fresh Oracle schema bootstrap

PR #523 restores a non-destructive foundation for an empty Oracle schema.

## Source and scope

The historical migration-removal commit `1c43319281573d23f1b22e1bc97f64ae5548e292` contains the deleted V5–V10 DDL. The fresh V1 migration reconstructs the table creation portion of V5 and the required V6–V10 definitions, excluding the negotiation tables already owned by V14. It excludes the V5 DROP block, V12 address backfill and V13 staging reset. Existing V14+ migrations remain unchanged.

## Foundation tables

- Identity: USERS, USER_ADDRESSES, AUTH_OTPS, USER_SESSIONS.
- Marketplace: SELLERS, PRODUCTS, BILL_DISCOUNTS, COUPONS.
- Orders and delivery: ORDERS, ORDER_ITEMS, DELIVERY_AGENTS.
- Negotiation (created by V14, not V1): NEGOTIATION_CHATS, CHAT_MESSAGES.
- Search: SEARCH_TRENDS.
- Daily Help: DAILY_HELP_SERVICES, DAILY_HELP_PROFESSIONALS, DAILY_HELP_BOOKINGS, DAILY_HELP_PROFESSIONAL_SLOTS.

The Daily Help catalogue seed is retained; no buyer, seller, order or historical operational data is seeded. Later Flyway migrations remain responsible for current columns, constraints, configuration and audit tables.

## Distinguishing bootstrap failures from history drift

At main `3772bde4`, V1 line 287 contains a standalone `COMMIT;` between seed inserts and later DDL. This is a source observation only. Oracle DDL also commits implicitly. Neither the statement nor a later V14 error establishes which statement failed. Removing it changes the SQL checksum and cannot correct a V1 already recorded or skipped. Preserve historical SQL.

- Record the release SHA, resolved Flyway settings, schema identity and redacted first error (version, script, line and Oracle code). For every relevant environment compare installed rank, type, version, script, checksum where available and success, including any baseline row. A baseline is distinct from executing V1. Missing-migration tolerance is not fresh-install evidence.
- The default baseline version is 0 with automatic baselining off. The tools-only opt-in is conditional. The recovery strategy handles specific V30 and V77 failures only. V1, V14 and V49 failures require investigation before any write.
- Check PRODUCTS.PRODUCT_ID and SELLERS.SELLER_ID keys and column compatibility before V14, then negotiation tables, foreign keys and indexes for partial DDL. The source audit checks both exact V14 CREATE owners, not live constraints.
- V49 guards the initial ORDERS.BUYER_USER_ID column and its foreign key. Later DDL must be inventoried separately. Do not assume a partially completed script can be replayed.
- Keep startup blocked pending a verified recovery point and isolated Oracle replay of the exact artifact, including Flyway validation, Hibernate validation and post-migration checks. No change to a later migration can unblock an earlier failed step by itself.

## Release gate

Run the complete Flyway chain on a genuinely empty Oracle application schema. Verify Hibernate schema validation, authentication, onboarding, catalogue, checkout, delivery and Daily Help before deployment. A failed V14 history row must not be treated as proof of a successful fresh migration. Do not run this baseline manually against a populated schema.

## Minimal-schema audit gate

The V1 foundation contains 16 distinct tables; V14 owns two negotiation tables. These are not the final application table count: later migrations must be audited against active JPA mappings, direct JDBC SQL, runtime security and financial requirements, and foreign-key dependencies. Do not remove a table solely because it has no entity. Temporary E2E-only objects and Oracle tooling must be classified separately. A complete migration rehearsal and a post-migration table inventory are required before merging or deploying the minimal-schema change. This branch does not authorize modifying existing Flyway history or resetting another environment.

## Initial table evidence (not a deletion approval)

| Table | Current evidence | Disposition |
|---|---|---|
| NEGOTIATION_CHATS, CHAT_MESSAGES | V14 creates both; AdminDiagnosticsService reads them | Retain; remove duplicate V1 DDL |
| SEARCH_TRENDS | SearchTrendEntity and AdminDiagnosticsService | Retain |
| E2E_CLEANUP_MUTEX | E2eRunCleanupService locks GLOBAL during cleanup; V36 seeds it | Retain while that runtime cleanup path exists |
| SELLER_AI_USAGE_LEDGER | V66 and billing completion tests found; runtime writer not yet verified | Pending full source and dependency audit; do not remove yet |

Evidence is from repository source inspection. Search results alone cannot establish that a table has no indirect or dynamically constructed SQL references.

## Oracle Database Tools-only staging bootstrap

The reset Oracle ADMIN schema retains `DBTOOLS$EXECUTION_HISTORY` and `DBTOOLS$EXECUTION_HISTORY_SEQ`. Flyway normally refuses to migrate a non-empty schema without history. `baseline-on-migrate` remains disabled. For this specific staging reset, the startup strategy supports the explicit opt-in `KU_FLYWAY_FRESH_TOOLS_BASELINE_ENABLED=true`. It inspects USER_OBJECTS and permits an explicit version-zero baseline only when the sole relevant objects are the exact Database Tools table and sequence, and no Flyway history exists. Empty schemas use ordinary Flyway startup. Existing Flyway history is never re-baselined; unexpected application tables, views, triggers or other inspected objects fail closed. The baseline version is 0, so V1 still executes. Do not enable this flag on a populated environment or use it to repair failed migrations. Disable the flag after the clean staging migration is verified.

| Additional table | Runtime source found | Disposition |
|---|---|---|
| BARGAIN_NOTIFICATIONS | NegotiationChatService | Retain |
| SELLER_ONBOARDING_LEADS | SellerOnboardingLeadService and SellerApplicationStatusService | Retain |
| API_RATE_LIMIT_BUCKETS | ApiRateLimitService, DeliveryOtpResendGuard and OtpService | Retain |

These are positive runtime references only. The remaining historical tables have not been approved for deletion; a complete direct-SQL and dependency inventory is still required.

## Repeatable required-table review

Run `node scripts/audit-schema-ownership.mjs > /tmp/schema-ownership.json` from the repository root. Review `createdTableCount`, `objects[].createFiles`, `objects[].runtimeReferences`, `objects[].referencedByMigrations`, `tablesWithMultipleCreateSites`, and `createdTablesWithoutStaticRuntimeReferencesOrForeignKeys`. The latter is a manual review queue, never an automatic DROP list. Dynamic SQL, triggers, external integrations, indirect access and configuration tables can be required without a lexical runtime hit. Remove a candidate only after tracing its complete migration and runtime dependency graph and removing obsolete code in the same PR.

After a successful isolated migration, capture the Oracle inventory with this read-only query:

```sql
SELECT table_name
FROM user_tables
WHERE table_name <> 'DBTOOLS$EXECUTION_HISTORY'
ORDER BY table_name;
```

Compare this inventory to the source CREATE sites, Flyway history and the approved required-table register. Verify all versioned migrations succeeded and no unexpected application tables exist. Do not execute this query as ADMIN against another environment without confirming the target.

## Additional runtime evidence (retain)

Repository search found active application source references for the following groups. These are required by the checked-in functionality; absence of a JPA entity is not a reason to remove them.

| Tables | Runtime evidence |
|---|---|
| ADMIN_ACCOUNT_AUDIT | AdminAccountManagementService and seller/admin order services |
| ADMIN_MFA_FACTORS, ADMIN_MFA_RECOVERY_CODES | AdminMfaFactorEntity, AdminMfaRecoveryCodeEntity |
| ADMIN_ORDER_NOTICE_OUTBOX | Admin order item, support, fulfillment and refund services |
| BUYER_CHECKOUT_IDEMPOTENCY | OrderService |
| DELIVERY_FINANCIAL_CLASSIFICATION | OrderFinancialSnapshotService, AdminFinancialConfigurationService |
| FINANCIAL_CONFIGURATION_AUDIT, KU_FINANCIAL_TAX_PROFILE | AdminFinancialConfigurationService |
| KU_COMPLIANCE_CONFIG | PrivacyComplianceService, DailyHelpConfigurationService, seller document and registration services |
| KU_PRIVACY_NOTICE_ACKS, KU_PRIVACY_REQUESTS, KU_SECURITY_AUDIT_EVENTS | PrivacyComplianceService |
| KU_RETURN_POLICIES | ReturnPolicyService, SellerReturnService |
| ORDER_FINANCIAL_COMPONENTS, ORDER_FINANCIAL_SNAPSHOTS | Financial read, snapshot, reconciliation and refund services |
| SELLER_BILLING_NOTICE_OUTBOX | SellerBillingInvoiceService, SellerFinancialReconciliationReadService |
| SELLER_CREDIT_ENFORCEMENT_CONFIG, SELLER_CREDIT_NOTICES | SellerCreditPolicyService |
| SELLER_DOCUMENTS, SELLER_REGISTRATION_DRAFTS, SELLER_SERVICE_AREA_CONFIG_HISTORY | Mapped application entities |
| SELLER_ONBOARDING_LEAD_NOTES | SellerOnboardingLeadService |
| SELLER_PREPAID_TOPUP_PROOFS | SellerBillingProofService, SellerPrepaidTopupProofService |
| SELLER_SUBSCRIPTION_INVOICES | SellerSubscriptionBillingService, SellerBillingSummaryService, SellerCreditPolicyService |
| SELLER_TAX_PROFILE_VERSIONS | AdminFinancialConfigurationService |

### Candidates requiring deeper verification

`SELLER_AI_USAGE_LEDGER` and `SELLER_BILLING_CAMPAIGNS` did not produce a direct application-source match in the targeted repository search. This is not sufficient to delete either table: verify indirect writers, external integrations, tests, and billing feature scope first. Both remain in V66 until that review is complete. No production or staging table was dropped by this change.

## Extended historical table review

| ADMIN_ORDER_EVENTS, ADMIN_ORDER_NOTES, ADMIN_ORDER_REFUNDS | AdminOrderReadService, AdminOrderSupportService, AdminOrderRefundService |
| AUTH_PORTAL_HANDOFFS, AUTH_OTPS, USER_SESSIONS | PortalHandoffEntity, AuthOtpEntity, UserSessionEntity |
| DAILY_HELP_BOOKINGS, DAILY_HELP_PROFESSIONALS, DAILY_HELP_PROFESSIONAL_SLOTS, DAILY_HELP_SERVICES | Daily Help mapped entities |
| DELIVERY_AGENTS, DELIVERY_PAYOUT_LEDGER, DELIVERY_ROUTES, DELIVERY_ROUTE_ORDERS, DELIVERY_ROUTE_STOPS, DELIVERY_CONFIGURATION | DeliveryAgentEntity, DeliveryService, DeliveryChargeAccountingService, DeliveryConfigurationService |
| GST_TAX_RULES, BUYER_PLATFORM_FEE_RULES | AdminFinancialConfigurationService |
| KU_RETURN_POLICY_EVENTS, KU_RETURN_POLICIES, SELLER_RETURN_CASES, SELLER_RETURN_EVENTS | ReturnPolicyService, SellerReturnService |
| ORDER_ISSUES, ORDER_ISSUE_AUDIT, ORDER_ISSUE_MESSAGES, ORDER_SELLER_PAYMENTS | SellerDirectPaymentService |
| ORDER_ITEMS | OrderItemEntity |
| SELLER_APPLICATIONS, SELLER_APPLICATION_AUDIT, SELLER_APPLICATION_DOCUMENTS | Seller application command, review and submission services |
| SELLER_BILLING_ADJUSTMENTS, SELLER_BILLING_ALLOCATIONS, SELLER_BILLING_CREDIT_NOTES, SELLER_BILLING_DEBIT_NOTES | Seller billing adjustment, invoice, credit and debit services |
| SELLER_BILLING_INVOICES, SELLER_BILLING_INVOICE_LINES, SELLER_BILLING_PAYMENT_INSTRUCTIONS, SELLER_BILLING_TAX_PROFILES | SellerBillingInvoiceService, SellerBillingInstructionsService, OrderFinancialSnapshotService |
| SELLER_COMMERCIAL_TERMS, SELLER_COMMISSION_LEDGER, SELLER_ORDER_CHARGES, SELLER_PLATFORM_FEE_RULES | Seller commercial, billing and financial services |
| SELLER_COMPLAINT_POLICY_AUDIT, SELLER_PAYMENT_AUDIT, SELLER_PAYMENT_DESTINATIONS | SellerDirectPaymentService |
| SELLER_CREDIT_AUDIT, SELLER_CREDIT_POLICIES, SELLER_DELIVERY_CHARGE_LEDGER | SellerCreditPolicyService, DeliveryChargeAccountingService |
| SELLER_ORDER_ADJUSTMENT_BATCHES, SELLER_ORDER_ADJUSTMENT_EVENTS, SELLER_ORDER_ADJUSTMENT_ITEMS | SellerOrderAdjustmentService |
| SELLER_PREPAID_LEDGER, SELLER_PREPAID_TOPUPS | Seller prepaid and billing services |
| SELLER_PURCHASE_INVOICES, SELLER_PURCHASE_INVOICE_ITEMS | Seller purchase invoice ingestion, review and read services |
| SELLER_REGISTRATION_OTP_CONFIG, SELLER_REGISTRATION_OTP_CONFIG_AUDIT | SellerRegistrationOtpConfigService |
| SELLER_SERVICE_AREA_CONFIG | SellerServiceAreaConfigEntity |
| USER_ADDRESSES, USERS | UserAddressEntity, UserEntity |
| SECURITY_AUDIT_EVENTS | AdminSecurityAuditService |

All rows in this section are retained based on direct source evidence. The two unresolved billing candidates above remain explicitly unapproved for removal. Oracle's DBTOOLS table is tooling, not application schema. This source audit does not substitute for a live Oracle inventory or external-consumer verification.

Core marketplace tables `PRODUCTS`, `ORDERS`, and `SELLERS` are explicitly mapped by ProductEntity, OrderEntity, and SellerEntity. Retain.

### Audit conclusion and release boundary

The historical inventory has been reviewed for direct application ownership. No historical table has been approved for deletion based solely on repository search. The two billing candidates remain unresolved; they require confirmation that no external producer, consumer, scheduled job or indirect billing path depends on them. Consequently this audit cannot certify a smaller final table count. The safe implementation is the existing 16-table V1 foundation plus the later feature migrations, with duplicate negotiation DDL excluded. Before merging, run the full migration on an isolated Oracle schema and compare the resulting table list to this register; investigate any unexpected object. Do not treat an absent source-search hit as authorization to drop a table or rewrite an already-applied migration.

### Executable Oracle release verification

Use `scripts/verify-fresh-oracle.sql` after migration on the isolated application schema. The first four queries report failed Flyway versions, missing foundation tables, disabled/unvalidated constraints and invalid objects. Each should return zero rows. The final query intentionally returns the application table inventory for manual comparison. The script is read-only and does not drop, repair or baseline anything. A zero-row first four result is not proof that external billing integrations do not use the two unresolved tables.

### Historical inventory register and final source-audit disposition

The exact 102-table inventory supplied from Oracle before the staging reset is recorded in `docs/oracle-historical-table-register.json`. It includes 100 application tables, one Oracle Database Tools table and one Flyway metadata table. Every entry is explicitly classified; the register is historical evidence, not a claim about the current live schema.

The source audit now also scans exact table identifiers in checked-in backend, frontend, scripts and workflows, and reports test references separately. Run both:

```sh
node scripts/audit-schema-ownership.mjs > /tmp/schema-ownership.json
node --test tests/oracleHistoricalTableRegister.test.mjs
```

**Decision on the two billing candidates:** retain both for this PR. V66 defines campaign lifecycle and AI usage accounting as part of the seller billing completion contract. Targeted repository search found no direct runtime implementation, but no checked-in evidence establishes that external consumers are absent or that these features were intentionally retired. Removing their historical DDL would silently change feature scope and alter an already-applied Flyway migration. They are explicitly classified as retained pending external dependency verification, not as proven active or obsolete.

This completes the classification of the supplied historical inventory. It does not certify that the reconstructed migration chain creates exactly those tables, nor that every checked-in runtime query works on Oracle. Those remain release verification steps. Do not claim a successful Oracle rehearsal until the full migration and inventory comparison actually run.

## C4 source-only schema cleanup checkpoint

**Baseline:** main commit 3772bde4d089575c2e52345237876d448e242c8b. The source audit now reconciles the complete historical CREATE set and separates direct Java SQL/JPA references from exact Java identifier matches. All claims below are repository evidence, not an Oracle dictionary or applied-migration claim.

### Retired alternative bootstrap scripts

| Removed repository resource | Deletion proof and replacement |
|---|---|
| backend-java-spring/src/main/resources/schema-oracle.sql | Obsolete manual 375-line schema script, including 12 DROP TABLE blocks. No checked-in supported caller; former references were only the audit's explicit scan exclusion and the companion manual negotiation script's warning. V1 plus the versioned Flyway chain are authoritative. |
| backend-java-spring/src/main/resources/data-oracle.sql | Obsolete manual 59-line demo seed script with hardcoded example marketplace identities and orders. No checked-in filename caller; Spring SQL initialization is disabled. Use intended onboarding and isolated run-scoped test fixtures; V1 retains its required service catalogue seed. |
| backend-java-spring/src/main/resources/negotiation-chat-runtime.sql | Obsolete manual 52-line alternate negotiation DDL, with no checked-in supported caller. V14 owns the authoritative NEGOTIATION_CHATS and CHAT_MESSAGES creation. |

The complete checked-out repository was searched for these three filenames, Spring SQL-initialization overrides and SQL resource-location settings; no supported invocation was found. The source audit now rejects any non-Flyway SQL resource packaged under src/main/resources, and requires Spring SQL initialization to remain explicitly disabled in checked-in application configurations. Manual read-only operational scripts under scripts/ and backend-java-spring/scripts/ remain separate and are not runtime bootstrap resources. The three retired files remain recoverable from Git history, but must never be run against staging or production. No live database record was changed or deleted. No active Flyway migration, V1 foundation table, Hibernate mapping, runtime configuration value or schema object was changed.

### Exact source-history reconciliation

- 68 versioned migration files (14 Java, 54 SQL) at the baseline, from V1 through V78 with intentional gaps and V22.1/V76.1. Existing active migration source is retained.
- 100 distinct lexical CREATE TABLE identifiers, matching the historical register's 100 application tables exactly, with no table having multiple CREATE-owner files. The 102-row historical register also retains the Oracle tooling and Flyway metadata rows.
- The full 245-production-Java-file scan found 97 tables with direct lexical SQL/JPA matches and 98 tables with exact Java identifier matches. The direct/exact distinction prevents administrative diagnostics and test references being misrepresented as proof of active business persistence.
- The source scan found 128 distinct named explicit CREATE INDEX declarations across the migration history and ten named trigger declarations; a later migration drops an index. These are CREATE-history inventories, not current live index/trigger counts. Implicit Oracle indexes, dynamic definitions, external consumers and actual applied state require dictionary verification.
- The audit now makes CREATE-set mismatch and multiple CREATE-owner files a failing source gate. Keep the historical inventory unchanged. For each new table after V78, include one reviewed entry in `docs/oracle-forward-table-owners.json` with the migration change. Forward DROP operations will not erase CREATE history and are never certified by this lexical comparison.

#### Forward CREATE review

The forward file starts as an empty JSON array. Each entry requires an uppercase Oracle identifier in `name`, a canonical dotted string in `version`, the exact versioned SQL or Java filename in `migration`, and a nonempty business `purpose`. For example, a synthetic `V901_1__example.sql` would use version `"901.1"`. The file must own the named CREATE at the root of the corresponding Flyway migration directory. Multiple tables in one migration require individual entries. Do not register proposed tables before their migration review. Reviewers must independently verify the rationale, dependencies, data handling and recovery plan. A passing source audit does not authorize SQL execution or attest to deployment.

Run `node scripts/audit-schema-ownership.mjs --check` and `node --test tests/oracleHistoricalTableRegister.test.mjs` together. Unknown tables, missing or mismatched owners, historical name reuse and duplicate declarations or owner files block validation.

### Retained candidates — no table deletion approval

| Object | Verified repository evidence | Remaining gate |
|---|---|---|
| COUPONS | V1 creates it; AdminDiagnosticsService lists it in a diagnostic allowlist, but no direct SQL/JPA business reader/writer was found in the production Java scan. CartDrawer, useMarketplaceCollections, useBuyerCommerceState and useSellerAdminOperations retain browser-local coupon state; repository search found no UI caller of addCoupon/deleteCoupon beyond context export. Backend checkout DTOs do not submit a coupon code, and historical order coupon amounts/components are consumed by financial snapshots, reports and refunds. | Product/financial owner must establish approved coupon workflow, then either remove obsolete local feature/dependencies or implement authoritative server promotion support; verify live row counts, grants, dependencies and external readers/writers. Preserve required historical coupon fields and immutable financial records. No change in C4 source cleanup. |
| SELLER_BILLING_CAMPAIGNS | V66 owns its CREATE; no production Java exact table identifier or migration FK references to the table; billing contract enum and schema tests reserve campaign concepts. | Confirm approved seller promotional billing scope, external jobs/integration dependencies, actual Oracle metadata and retention requirements before any versioned removal. |
| SELLER_AI_USAGE_LEDGER | V66 owns its CREATE; no production Java exact table identifier or migration FK references to the table; FinancialContract and schema tests retain AI usage accounting concepts. | Confirm approved metering/billing roadmap and external producer/consumer inventory; retain until data and audit obligations permit an independently reviewed forward migration. |

All three remain retained in the source and schema. No table, column, sequence, trigger, index or audit record is classified as safe to remove from this scan alone.

### Remaining Oracle release and C4 verification gates

1. Establish an authorized isolated Oracle schema, verify database/schema identity, exact Flyway history/checksums and current startup configuration. The existing live staging connectivity issue is a separate infrastructure blocker. Never modify applied Flyway migrations or delete/rebaseline history to pass validation.
2. Rehearse the full unmodified Flyway chain on the isolated empty schema, with the tools-only baseline flag permitted only for the exact documented tooling-only case and disabled after verification. Require successful V77 immutable-role ownership preflight/constraints and V78 canonical addresses, no missing migrations or failed history records, and run scripts/verify-fresh-oracle.sql.
3. Capture and compare read-only Oracle metadata: USER_TABLES, USER_TAB_COLUMNS, USER_CONSTRAINTS and USER_CONS_COLUMNS, USER_INDEXES and USER_IND_COLUMNS/USER_IND_EXPRESSIONS, USER_TRIGGERS, USER_SEQUENCES, USER_VIEWS, USER_OBJECTS, USER_DEPENDENCIES, USER_SYNONYMS and USER_TAB_PRIVS_MADE, plus authorized cross-schema dependencies/grants where applicable. Compare expected final table names and definitions, constraints/validation, trigger status and relevant privileges to the source manifest. Capture aggregate counts only for candidate retention review; never export customer/payment contents.
4. Verify Hibernate mapping and real JDBC SQL paths, synthetic five-role onboarding, authentication, checkout, delivery/returns, Daily Help, financial snapshots and reporting in that isolated schema. Source CI cannot replace runtime proof.
5. Before a later candidate-removal PR: prove direct, indirect, dynamic and external dependencies absent; obtain reviewed business/retention decisions and verified recoverability (backup/export, restore owner and isolated restore rehearsal); use a new forward Flyway migration with explicit preconditions and post-migration parity checks. Do not execute a destructive reset or drop on a populated/ambiguous target.

Repository-only validation commands: node scripts/audit-schema-ownership.mjs --check and node --test tests/oracleHistoricalTableRegister.test.mjs. The negative fixture tests use temporary synthetic files only; they do not execute SQL or connect to Oracle.
