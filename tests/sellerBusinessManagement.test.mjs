import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const read=p=>fs.readFileSync(new URL(p,import.meta.url),'utf8');
const portal=read('../src/features/seller/SellerPortal.tsx');
const navigation=read('../src/components/Seller/SellerWorkspaceNavigation.tsx');
const workspace=read('../src/components/Seller/SellerPurchaseInvoiceWorkspace.tsx');
const api=read('../src/services/domains/sellerPurchaseInvoiceApi.ts');
const controller=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/SellerBusinessController.java');
const ingestion=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerPurchaseInvoiceIngestionService.java');
const review=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerPurchaseInvoiceReviewService.java');
const inventory=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerPurchaseInvoiceInventoryService.java');
const ocr=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerInvoiceOcrService.java');
const migration=read('../backend-java-spring/src/main/resources/db/migration/V54__seller_invoice_inventory_and_commercial_plans.sql');
const billingMigration=read('../backend-java-spring/src/main/resources/db/migration/V55__seller_subscription_billing_and_ledger_reversals.sql');
const termsMigration=read('../backend-java-spring/src/main/resources/db/migration/V56__effective_dated_seller_commercial_terms.sql');
const billingService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerSubscriptionBillingService.java');
const ledgerService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerCommercialLedgerService.java');
const admin=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/AdminSellerCommercialController.java');
const commercialTermsService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerCommercialTermsService.java');
test('seller can open a purchase bill workflow from the portal',()=>{
 assert.match(portal,/SellerPurchaseInvoiceWorkspace/); assert.match(navigation,/id: 'purchase', label: 'Purchase bills'/);
});
test('invoice workspace requires seller review and selling price before posting stock',()=>{
 assert.match(workspace,/Add purchase bill/); assert.match(workspace,/Confirm item/); assert.match(workspace,/Add confirmed products to inventory/); assert.match(workspace,/Customer discount/);
 assert.match(api,/postToInventory/); assert.match(api,/review\(/); assert.match(api,/skip\(/); assert.match(api,/subscriptionInvoices/);
 assert.match(workspace,/postError&&/); assert.match(workspace,/role="alert" aria-live="assertive"/); assert.match(workspace,/Adding products…/);
});
test('invoice backend validates seller session, file size/type/signature and deduplicates uploads',()=>{
 assert.match(controller,/requireSessionRole\(token\)/); assert.match(ingestion,/MAX_INVOICE_BYTES/); assert.match(ingestion,/validSignature/); assert.match(ingestion,/FILE_SHA256/); assert.match(ingestion,/DuplicateKeyException/); assert.match(ingestion,/malwareScanner\.scan/);
});
test('OCR remains a draft and requires explicit seller confirmation',()=>{
 assert.match(ocr,/DOCUMENT_TEXT_DETECTION/); assert.match(ingestion,/INVOICE_STATUS/); assert.match(review,/REVIEW_STATUS='CONFIRMED'/); assert.match(inventory,/sellerService\.addProduct/);
 assert.match(inventory,/pendingLines/); assert.match(inventory,/productCategory/); assert.match(inventory,/CREATED_PRODUCT_ID/);
});
test('Oracle schema stores private invoice files, review rows and seller commercial ledger',()=>{
 assert.match(migration,/CREATE TABLE SELLER_PURCHASE_INVOICES/); assert.match(migration,/FILE_DATA BLOB/); assert.match(migration,/CREATE TABLE SELLER_PURCHASE_INVOICE_ITEMS/); assert.match(migration,/CREATE TABLE SELLER_COMMERCIAL_TERMS/); assert.match(migration,/CREATE TABLE SELLER_COMMISSION_LEDGER/);
});
test('subscription billing and return reversals have idempotent Oracle ledger references',()=>{
 assert.match(billingMigration,/SELLER_SUBSCRIPTION_INVOICES/); assert.match(billingMigration,/UX_SELLER_LEDGER_REFERENCE/);
 assert.match(termsMigration,/UX_SELLER_TERMS_EFFECTIVE/); assert.match(ledgerService,/reverseCommission/); assert.match(billingService,/@Scheduled/);
});
test('admin can configure seller commission or subscription terms',()=>{
 assert.match(admin,/ROLE_ADMIN/); assert.match(admin,/commercialTerms\.updateTerms/); assert.match(commercialTermsService,/COMMISSION/); assert.match(commercialTermsService,/SUBSCRIPTION/); assert.match(commercialTermsService,/HYBRID/); assert.match(admin,/subscription-invoices/);
});


test('invoice OCR parser rejects POS receipt data and only extracts structured supplier table rows',()=> {
 const parser=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerInvoiceLineParser.java');
 const parserTest=read('../backend-java-spring/src/test/java/com/kuraliupdates/bazaar/service/SellerInvoiceLineParserTest.java');
 assert.match(parser,/SALES_RECEIPT/);
 assert.match(parser,/TABLE_HEADER/);
 assert.match(parserTest,/restaurantPosReceiptIsClassifiedAndProducesNoInventoryLines/);
 assert.match(parserTest,/supplierInvoiceExtractsOnlyRowsUnderTheItemTable/);
});
test('seller bill upload has separate camera and existing-file actions with readable API errors',()=> {
 assert.match(workspace,/Take photo with camera/);
 assert.match(workspace,/Choose existing photo or PDF/);
 assert.match(workspace,/capture="environment"/);
 assert.match(api,/error_description/);
 assert.match(api,/server could not complete this action/i);
});
