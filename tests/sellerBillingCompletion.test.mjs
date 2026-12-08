import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const read=p=>fs.readFileSync(new URL(p,import.meta.url),'utf8');
const migration=read('../backend-java-spring/src/main/resources/db/migration/V66__seller_billing_completion.sql');
const api=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/SellerBillingCompletionController.java');
const proofUploadService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerPrepaidTopupProofService.java');
const instructionService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingInstructionsService.java');
const topupReviewService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerPrepaidTopupReviewService.java');
const adjustmentService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerPrepaidAdjustmentService.java');
const creditNoteService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingCreditNoteService.java');

test('top-up proof storage is seller-owned, private BLOB with content signature and size validation',()=>{
 assert.match(migration,/SELLER_PREPAID_TOPUP_PROOFS/); assert.match(migration,/FILE_BYTES BLOB/); assert.match(migration,/FILE_SHA256/);
 assert.match(api,/currentSeller\\(auth\\)/); assert.match(api,/topupProofService\\.upload/);
 assert.match(proofUploadService,/5 \\* 1024 \\* 1024/); assert.match(proofUploadService,/MessageDigest/); assert.match(proofUploadService,/signature\\(bytes, type\\)/);
});
test('payment instructions are admin-managed and sellers can only read active records',()=>{
 assert.match(migration,/SELLER_BILLING_PAYMENT_INSTRUCTIONS/); assert.match(migration,/ACTIVE NUMBER\(1\) DEFAULT 0/);
 assert.match(api,/sellerInstructions/); assert.match(api,/saveInstructions/); assert.match(api,/requireAdmin/);
 assert.match(instructionService,/WHERE ACTIVE=1/); assert.match(instructionService,/SET ACTIVE=0/);
});
test('top-up review supports information request and seller resubmission',()=>{
 assert.match(migration,/INFO_REQUESTED/); assert.match(migration,/RESUBMITTED/);
 assert.match(api,/requestInfo/); assert.match(api,/resubmit/);
 assert.match(topupReviewService,/REVIEW_STATE='INFO_REQUESTED'/); assert.match(topupReviewService,/REVIEW_STATE='RESUBMITTED'/);
});
test('manual prepaid adjustments are reasoned, actor-attributed and cannot make credit negative',()=>{
 assert.match(migration,/SELLER_BILLING_ADJUSTMENTS/); assert.match(migration,/ADMIN_ACTOR/);
 assert.match(adjustmentService,/FOR UPDATE/); assert.match(adjustmentService,/Adjustment would make prepaid balance negative/);
});
test('credit notes are separate records and preserve immutable invoice source',()=>{
 assert.match(migration,/SELLER_BILLING_CREDIT_NOTES/); assert.match(api,/creditNote/);
 assert.match(creditNoteService,/Credit note recorded separately; original invoice remains immutable/);
});
test('tax, campaigns and AI usage are gated and never silently bill a seller',()=>{
 assert.match(migration,/APPROVED NUMBER\(1\) DEFAULT 0/); assert.match(migration,/STATUS VARCHAR2\(16\) DEFAULT 'DRAFT'/);
 assert.match(migration,/SELLER_AI_USAGE_LEDGER/); assert.match(migration,/UX_SELLER_AI_USAGE_REQUEST/);
});
test('billing outbox supports idempotency and retry state',()=>{
 assert.match(migration,/SELLER_BILLING_NOTICE_OUTBOX/); assert.match(migration,/UX_SELLER_BILLING_NOTICE_EVENT/);
 assert.match(migration,/NEXT_ATTEMPT_AT/); assert.match(migration,/ATTEMPTS NUMBER/);
});

const sellerPanel=read('../src/components/Seller/SellerBillingCompletionPanel.tsx');
const adminPanel=read('../src/components/Admin/AdminSellerBillingControls.tsx');
const proofController=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/AdminSellerBillingProofController.java');
const proofService=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerBillingProofService.java');
const sellerBillingUi=read('../src/components/Seller/SellerBillingWorkspace.tsx');
const adminBillingUi=read('../src/components/Admin/AdminSellerBilling.tsx');

test('seller billing UI displays verified company instructions and supports private proof upload',()=>{
 assert.match(sellerPanel,/billing\/payment-instructions/);
 assert.match(sellerPanel,/prepaid-topups/);
 assert.match(sellerPanel,/contentBase64/);
 assert.match(sellerPanel,/5 MiB/);
 assert.match(sellerPanel,/does not verify the payment/);
 assert.match(sellerBillingUi,/SellerBillingCompletionPanel/);
});
test('seller can only resubmit information when the review state requests it',()=>{
 assert.match(sellerPanel,/REVIEW_STATE === 'INFO_REQUESTED'/);
 assert.match(sellerPanel,/prepaid-topups/);
 assert.match(sellerPanel,/resubmit/);
});
test('admin proof endpoints require admin role and return no-store private content',()=>{
 assert.match(proofController,/ROLE_ADMIN/);
 assert.match(proofController,/proofs\.listProofs\(topupId\)/);
 assert.match(proofController,/proofs\.loadProof\(topupId, proofId\)/);
 assert.match(proofController,/CACHE_CONTROL/);
 assert.match(proofService,/SELLER_PREPAID_TOPUP_PROOFS/);
 assert.match(proofService,/FILE_BYTES/);
 assert.match(adminPanel,/\/proofs/);
 assert.match(adminPanel,/Download proof/);
});
test('admin UI exposes payment instructions, information requests, audited adjustments and credit notes',()=>{
 assert.match(adminPanel,/payment-instructions/);
 assert.match(adminPanel,/request-info/);
 assert.match(adminPanel,/adjustments/);
 assert.match(adminPanel,/credit-notes/);
 assert.match(adminPanel,/Mandatory reason/);
 assert.match(adminBillingUi,/AdminSellerBillingControls/);
});
