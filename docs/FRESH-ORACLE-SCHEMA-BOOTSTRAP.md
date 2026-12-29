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
