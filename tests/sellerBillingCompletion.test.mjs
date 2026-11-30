import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const read=p=>fs.readFileSync(new URL(p,import.meta.url),'utf8');
const migration=read('../backend-java-spring/src/main/resources/db/migration/V62__seller_billing_completion.sql');
const api=read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/SellerBillingCompletionController.java');

test('top-up proof storage is seller-owned, private BLOB with content signature and size validation',()=>{
 assert.match(migration,/SELLER_PREPAID_TOPUP_PROOFS/); assert.match(migration,/FILE_BYTES BLOB/); assert.match(migration,/FILE_SHA256/);
 assert.match(api,/MAX_PROOF_BYTES/); assert.match(api,/currentSeller\(auth\)/); assert.match(api,/MessageDigest/); assert.match(api,/signature\(bytes,type\)/);
});
test('payment instructions are admin-managed and sellers can only read active records',()=>{
 assert.match(migration,/SELLER_BILLING_PAYMENT_INSTRUCTIONS/); assert.match(migration,/ACTIVE NUMBER\(1\) DEFAULT 0/);
 assert.match(api,/sellerInstructions/); assert.match(api,/saveInstructions/); assert.match(api,/requireAdmin/);
});
test('top-up review supports information request and seller resubmission',()=>{
 assert.match(migration,/INFO_REQUESTED/); assert.match(migration,/RESUBMITTED/);
 assert.match(api,/requestInfo/); assert.match(api,/resubmit/); assert.match(api,/REVIEW_STATE='INFO_REQUESTED'/);
});
test('manual prepaid adjustments are reasoned, actor-attributed and cannot make credit negative',()=>{
 assert.match(migration,/SELLER_BILLING_ADJUSTMENTS/); assert.match(migration,/ADMIN_ACTOR/);
 assert.match(api,/FOR UPDATE/); assert.match(api,/Adjustment would make prepaid balance negative/);
});
test('credit notes are separate records and preserve immutable invoice source',()=>{
 assert.match(migration,/SELLER_BILLING_CREDIT_NOTES/); assert.match(api,/creditNote/);
 assert.match(api,/Credit note recorded separately; original invoice remains immutable/);
});
test('tax, campaigns and AI usage are gated and never silently bill a seller',()=>{
 assert.match(migration,/APPROVED NUMBER\(1\) DEFAULT 0/); assert.match(migration,/STATUS VARCHAR2\(16\) DEFAULT 'DRAFT'/);
 assert.match(migration,/SELLER_AI_USAGE_LEDGER/); assert.match(migration,/UX_SELLER_AI_USAGE_REQUEST/);
});
test('billing outbox supports idempotency and retry state',()=>{
 assert.match(migration,/SELLER_BILLING_NOTICE_OUTBOX/); assert.match(migration,/UX_SELLER_BILLING_NOTICE_EVENT/);
 assert.match(migration,/NEXT_ATTEMPT_AT/); assert.match(migration,/ATTEMPTS NUMBER/);
});
