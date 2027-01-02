import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const read=p=>fs.readFileSync(new URL(p,import.meta.url),'utf8');
const topups=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerPrepaidTopupService.java');
const summary=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingSummaryService.java');
const api=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/SellerBillingController.java');
const financialService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/AdminFinancialConfigurationService.java');
const migration=read('../backend-java-spring/src/main/resources/db/migration/V63__seller_prepaid_wallet.sql');
const sellerUi=read('../src/components/Seller/SellerBillingWorkspace.tsx');
const sellerNav=read('../src/components/Seller/SellerWorkspaceNavigation.tsx');
const sellerPortal=read('../src/features/seller/SellerPortal.tsx');
const adminUi=read('../src/components/Admin/AdminSellerBilling.tsx');
const adminPortal=read('../src/features/admin/AdminPortal.tsx');

test('seller billing APIs are scoped to the authenticated seller session',()=>{
 assert.match(api,/requireSessionRole\(token\)/);
 assert.match(api,/findByUserId\(user\.getUserId\(\)\)/);
 assert.match(api,/sellers\/me\/billing/);
 assert.match(api,/sellers\/me\/prepaid-topups/);
});
test('unverified top-ups never become prepaid credits and duplicate references are rejected',()=>{
 assert.match(api,/return topupService\.submit\(/);
 assert.match(api,/requireAdmin\(authentication\);\s*return topupService\.decide\(/);
 assert.match(topups,/STATUS='PENDING'/);
 assert.match(topups,/DuplicateKeyException/);
 assert.match(topups,/Only pending top-ups can be reviewed/);
 assert.match(topups,/if \("VERIFY"\.equals\(decision\)\) \{\s*String reference = "TOPUP:" \+ topupId;\s*jdbc\.update\("""\s*INSERT INTO SELLER_PREPAID_LEDGER/);
 assert.match(migration,/UX_SELLER_TOPUP_REFERENCE/);
 assert.match(migration,/UX_SELLER_PREPAID_REFERENCE/);
});
test('prepaid credit is an append-only audited ledger entry and admin verification is role protected',()=>{
 assert.match(migration,/CREATE TABLE SELLER_PREPAID_LEDGER/);
 assert.match(migration,/CREATED_BY/);
 assert.match(api,/ROLE_ADMIN/);
 assert.match(topups,/FROM SELLER_PREPAID_TOPUPS WHERE TOPUP_ID=\? FOR UPDATE/);
 assert.match(topups,/VERIFY/);
 assert.match(topups,/REJECT/);
});
test('seller can see real commission charge basis and submit a top-up from mobile billing workspace',()=>{
 assert.match(sellerUi,/Charges by order/);
 assert.match(sellerUi,/Basis/);
 assert.match(sellerUi,/UTR \/ transaction reference/);
 assert.match(sellerUi,/Prepaid top-up history/);
 assert.match(sellerNav,/id: 'billing', label: 'Billing & prepaid'/);
 assert.match(sellerPortal,/SellerBillingWorkspace/);
});
test('admin has a dedicated prepaid top-up verification screen',()=>{
 assert.match(adminUi,/Verify & credit prepaid/);
 assert.match(adminUi,/rejection reason/);
 assert.match(adminPortal,/AdminSellerBilling/);
 assert.match(adminPortal,/seller-billing/);
});
test('billing summary never labels buyer delivery fees as seller payable',()=>{
 assert.match(api,/return billingSummaryService\.sellerBilling\(/);
 assert.match(summary,/Delivery fees shown on customer orders are not seller charges/);
 assert.match(summary,/platformFeeStatus/);
 assert.match(summary,/ORDER_ID IS NOT NULL/);
});

test('seller platform fee is effective-dated, seller-configured and snapshotted once per delivered paid order',()=>{
 const feeMigration=read('../backend-java-spring/src/main/resources/db/migration/V64__seller_platform_fee_rules_and_order_snapshots.sql');
 const ledger=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerCommercialLedgerService.java');
 assert.match(feeMigration,/SELLER_PLATFORM_FEE_RULES/);
 assert.match(feeMigration,/SELLER_ORDER_CHARGES/);
 assert.match(feeMigration,/UX_SELLER_ORDER_CHARGE/);
 assert.match(ledger,/accruePlatformFee/);
 assert.match(ledger,/ENTRY_TYPE/);
 assert.match(ledger,/WHERE NOT EXISTS/);
 assert.match(api,/configurePlatformFee/);
 assert.match(financialService,/REVIEW_STATUS/);
 assert.match(financialService,/VALUES \(\?,\?,\?,\?,\?,0,\?,\?,0,'DRAFT'/);
 assert.match(adminUi,/It awaits separate review/);
 assert.match(adminUi,/Configure seller-side platform fee/);
});

test('monthly invoices are consolidated, immutable by source identity and prepaid allocations are oldest due first',()=>{
 const invoiceMigration=read('../backend-java-spring/src/main/resources/db/migration/V65__seller_billing_invoices_and_allocations.sql');
 const invoiceService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingInvoiceService.java');
 assert.match(invoiceMigration,/SELLER_BILLING_INVOICES/);
 assert.match(invoiceMigration,/UX_SELLER_BILLING_SOURCE/);
 assert.match(invoiceMigration,/SELLER_BILLING_ALLOCATIONS/);
 assert.match(invoiceService,/ORDER BY I\.DUE_DATE,I\.ISSUED_AT,I\.INVOICE_ID/);
 assert.match(invoiceService,/PARTIALLY_PAID/);
 assert.match(invoiceService,/allocateSellerPrepaid/);
 assert.match(invoiceService,/Only closed billing months/);
 assert.match(api,/invoices\/generate/);
 assert.match(api,/sellers\/me\/billing\/invoices/);
});
test('seller order workspace renders ledger-backed commission and platform fee details',()=>{
 const orders=read('../src/components/Seller/SellerOrdersWorkspace.tsx');
 assert.match(orders,/KuraliUpdates seller charges/);
 assert.match(orders,/orderCharges/);
 assert.match(orders,/Customer delivery fees and buyer-paid amounts are not seller charges/);
});

test('seller billing balances and invoice detail include linked debit notes without changing the original statement',()=>{
 const debitService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingDebitNoteService.java');
 const invoiceService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingInvoiceService.java');
 assert.match(api,/return invoiceService\.sellerInvoiceDetail\(/);
 assert.match(summary,/DEBIT_AMOUNT/);
 assert.match(invoiceService,/DEBIT_NOTE_AMOUNT/);
 assert.match(invoiceService,/I\.DOCUMENT_TYPE,I\.TAX_STATUS,I\.STATUTORY_ENABLED,I\.ISSUER_TYPE/);
 assert.match(invoiceService,/SELLER_BILLING_DEBIT_NOTES/);
 assert.match(debitService,/UX_SELLER_BILLING_DEBIT_IDEM|IDEMPOTENCY_KEY/);
 assert.match(debitService,/SET STATUS=\?/);
 assert.match(invoiceService,/DEBIT_NOTE_AMOUNT/);
 assert.match(invoiceService,/L\.CGST_AMOUNT/);
});

test('seller invoice history distinguishes commercial statements from statutory tax invoices',()=>{
 const invoiceService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingInvoiceService.java');
 const sellerTypes=read('../src/features/seller/sellerBillingActions.ts');
 assert.match(invoiceService,/I\.DOCUMENT_TYPE,I\.TAX_STATUS,I\.STATUTORY_ENABLED,I\.ISSUER_TYPE/);
 assert.match(sellerTypes,/DOCUMENT_TYPE\?/);
 assert.match(sellerUi,/Monthly KuraliUpdates commercial statements/);
 assert.match(sellerUi,/Commercial statement · Not a GST\/tax invoice/);
});

test('admin financial report outstanding includes linked commercial debit notes',()=>{
 const report=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerFinancialReportService.java');
 assert.match(report,/SELLER_BILLING_DEBIT_NOTES/);
 assert.match(report,/I\.TOTAL_AMOUNT-I\.PAID_AMOUNT-NVL\(CN\.CREDIT_AMOUNT,0\)/);
 assert.match(report,/NVL\(DN\.DEBIT_AMOUNT,0\)/);
});
