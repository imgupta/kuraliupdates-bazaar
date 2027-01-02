import assert from 'node:assert/strict';
import test from 'node:test';
import { readFileSync } from 'node:fs';

const read = path => readFileSync(new URL('../' + path, import.meta.url), 'utf8');

test('financial configuration drafts and approvals always remain inactive', () => {
  const controller = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/AdminFinancialConfigurationController.java');
  const service = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/AdminFinancialConfigurationService.java');
  const migration = read('backend-java-spring/src/main/resources/db/migration/V69__financial_configuration_audit_and_invoice_tax_components.sql');
  const ui = read('src/components/Admin/AdminFinancialConfiguration.tsx');
  assert.match(service, /VALUES \(\?,\?,\?,\?,\?,0,0/);
  assert.match(service, /SET APPROVED=1,ACTIVE=0/);
  assert.match(service, /SET APPROVED=0,ACTIVE=0/);
  assert.match(service, /FINANCIAL_CONFIGURATION_AUDIT/);
  assert.match(service, /createSellerTaxProfileDraft/);
  assert.match(migration, /CREATE TABLE SELLER_TAX_PROFILE_VERSIONS/);
  assert.doesNotMatch(service, /UPDATE SELLER_BILLING_TAX_PROFILES/);
  assert.match(controller, /requireAdmin/);
  assert.match(controller, /seller-tax-profiles/);
  assert.match(migration, /ACTIVE NUMBER\(1\) DEFAULT 0 NOT NULL/);
  assert.match(migration, /FINANCIAL_CONFIGURATION_AUDIT/);
  assert.match(migration, /REVIEW_STATUS=CASE WHEN ACTIVE=1 THEN 'LEGACY_ACTIVE'/);
  assert.match(migration, /ALTER TABLE SELLER_PLATFORM_FEE_RULES MODIFY ACTIVE DEFAULT 0/);
  assert.match(ui, /Approve/);
  assert.match(ui, /Reject/);
  assert.match(ui, /Approved records remain inactive/);
  assert.doesNotMatch(ui, /Activate rule/);
});

test('seller platform fee rules are saved inactive and require the separate approval queue', () => {
  const controller = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/SellerBillingController.java');
  const migration = read('backend-java-spring/src/main/resources/db/migration/V69__financial_configuration_audit_and_invoice_tax_components.sql');
  const service = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/AdminFinancialConfigurationService.java');
  const ui = read('src/components/Admin/AdminSellerBilling.tsx');
  assert.match(controller, /createSellerPlatformFeeRule/);
  assert.match(service, /VALUES \(\?,\?,\?,\?,\?,0,\?,\?,0,'DRAFT',\?,\?\)/);
  assert.match(service, /audit\("SELLER_PLATFORM_FEE", ruleId, "DRAFT_CREATED"/);
  assert.match(migration, /ALTER TABLE SELLER_PLATFORM_FEE_RULES ADD CONSTRAINT CK_SELLER_FEE_APPROVAL/);
  assert.match(migration, /ACTIVE=0 OR REVIEW_STATUS='LEGACY_ACTIVE'/);
  assert.match(migration, /APPROVED=0 OR REVIEW_STATUS='APPROVED'/);
  assert.match(service, /case "SELLER_PLATFORM_FEE"/);
  assert.match(service, /sellerPlatformFeeRules/);
  assert.match(ui, /active:false,changeReason:feeChangeReason,evidenceReference:feeEvidenceReference/);
  assert.doesNotMatch(ui, /feeActive|Rule active/);
});

test('financial configuration authoring rejects unsupported tiered fees and supplier models', () => {
  const service = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/AdminFinancialConfigurationService.java');
  assert.match(service, /FeeModel\.TIERED/);
  assert.match(service, /SupplierModel\.SELLER_SUPPLIED/);
  assert.match(service, /no classification was saved/);
});

test('admin reconciliation exposes all-period summaries and read-only exception detection', () => {
  const controller = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/AdminSellerFinancialReconciliationController.java');
  const ui = read('src/components/Admin/AdminSellerFinancialReconciliation.tsx');
  assert.match(controller, /\/summary/);
  assert.match(controller, /\/issues/);
  assert.match(controller, /return reconciliationReads\.issues\(/);
  const service = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerFinancialReconciliationReadService.java');
  assert.match(service, /MISSING_FINANCIAL_SNAPSHOT/);
  assert.match(service, /TAX_REVIEW_REQUIRED/);
  assert.match(service, /COMMISSION_BASIS_UNCONFIGURED/);
  assert.match(ui, /Export all matching CSV/);
  assert.match(ui, /Reconciliation issues/);
  assert.match(ui, /Summary cards cover the full selected period/);
});

test('commercial debit notes are append-only and idempotent without rewriting invoice totals', () => {
  const service = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingDebitNoteService.java');
  const migration = read('backend-java-spring/src/main/resources/db/migration/V69__financial_configuration_audit_and_invoice_tax_components.sql');
  const ui = read('src/components/Admin/AdminSellerBillingControls.tsx');
  assert.match(migration, /UX_SELLER_BILLING_DEBIT_IDEM UNIQUE \(INVOICE_ID,IDEMPOTENCY_KEY\)/);
  assert.match(service, /SELLER_BILLING_DEBIT_NOTES/);
  assert.match(service, /idempotentReplay/);
  assert.match(service, /COMMERCIAL_ADJUSTMENT/);
  assert.doesNotMatch(service, /SET TOTAL_AMOUNT/);
  assert.match(ui, /Issue commercial debit note/);
});

test('invoice tax components remain not assessed and billing email remains not enabled', () => {
  const migration = read('backend-java-spring/src/main/resources/db/migration/V69__financial_configuration_audit_and_invoice_tax_components.sql');
  const invoiceService = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingInvoiceService.java');
  const reconciliation = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerFinancialReconciliationReadService.java');
  assert.match(migration, /DEFAULT 'NOT_ASSESSED'/);
  assert.match(invoiceService, /COMMERCIAL_STATEMENT/);
  assert.match(invoiceService, /Tax not assessed/);
  assert.match(reconciliation, /deliveryEnabled", false/);
  assert.match(reconciliation, /No configured provider worker is present/);
});
