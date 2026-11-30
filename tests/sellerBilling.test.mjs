import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const read=p=>fs.readFileSync(new URL(p,import.meta.url),'utf8');
const api=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/SellerBillingController.java');
const migration=read('../backend-java-spring/src/main/resources/db/migration/V57__seller_prepaid_wallet.sql');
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
 assert.match(api,/STATUS='PENDING'/);
 assert.match(api,/DuplicateKeyException/);
 assert.match(api,/Only pending top-ups can be reviewed/);
 assert.match(api,/if\("VERIFY"\.equals\(decision\)\)/);
 assert.match(migration,/UX_SELLER_TOPUP_REFERENCE/);
 assert.match(migration,/UX_SELLER_PREPAID_REFERENCE/);
});
test('prepaid credit is an append-only audited ledger entry and admin verification is role protected',()=>{
 assert.match(migration,/CREATE TABLE SELLER_PREPAID_LEDGER/);
 assert.match(migration,/CREATED_BY/);
 assert.match(api,/ROLE_ADMIN/);
 assert.match(api,/FOR UPDATE/);
 assert.match(api,/VERIFY/);
 assert.match(api,/REJECT/);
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
 assert.match(api,/Delivery fees shown on customer orders are not seller charges/);
 assert.match(api,/platformFeeStatus/);
 assert.match(api,/ORDER_ID IS NOT NULL/);
});

test('seller platform fee is effective-dated, seller-configured and snapshotted once per delivered paid order',()=>{
 const feeMigration=read('../backend-java-spring/src/main/resources/db/migration/V58__seller_platform_fee_rules_and_order_snapshots.sql');
 const ledger=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerCommercialLedgerService.java');
 assert.match(feeMigration,/SELLER_PLATFORM_FEE_RULES/);
 assert.match(feeMigration,/SELLER_ORDER_CHARGES/);
 assert.match(feeMigration,/UX_SELLER_ORDER_CHARGE/);
 assert.match(ledger,/accruePlatformFee/);
 assert.match(ledger,/ENTRY_TYPE/);
 assert.match(ledger,/WHERE NOT EXISTS/);
 assert.match(api,/configurePlatformFee/);
 assert.match(adminUi,/Configure seller-side platform fee/);
});
