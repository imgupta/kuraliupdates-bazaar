import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const read = path => fs.readFileSync(new URL(path, import.meta.url), 'utf8');

test('admin seller credit controls use the audited PR B policy and global gate APIs', () => {
  const ui = read('../src/components/Admin/AdminSellerCreditPolicyControls.tsx');
  const controller = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/SellerCreditPolicyController.java');
  assert.match(ui, /\/admin\/seller-credit\/sellers\//);
  assert.match(ui, /\/admin\/seller-credit\/enforcement/);
  assert.match(ui, /minimumPrepaidBalance/);
  assert.match(ui, /creditLimit/);
  assert.match(ui, /approvePostpaid/);
  assert.match(ui, /changeReason/);
  assert.match(ui, /evidenceReference/);
  assert.match(ui, /adminPaused/);
  assert.match(controller, /requireAdmin\(actor\)/);
  assert.match(controller, /POSTPAID requires explicit administrator approval|updateSellerPolicy/);
});

test('seller credit notices are session-scoped and can be marked read', () => {
  const panel = read('../src/components/Seller/SellerCreditNoticesPanel.tsx');
  const controller = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/SellerCreditPolicyController.java');
  const workspace = read('../src/components/Seller/SellerBillingWorkspace.tsx');
  assert.match(panel, /\/sellers\/me\/credit-notices/);
  assert.match(panel, /Mark read/);
  assert.match(panel, /NOTICE_ID/);
  assert.match(workspace, /SellerCreditNoticesPanel/);
  assert.match(controller, /currentSeller\(authorization\)\.getSellerId\(\)/);
  assert.match(controller, /markNoticeRead\(sellerId, noticeId\)/);
});

test('admin credit policy UI explains acceptance-only enforcement and preserves explicit evidence', () => {
  const ui = read('../src/components/Admin/AdminSellerCreditPolicyControls.tsx');
  assert.match(ui, /already accepted order continues|already accepted orders continue/i);
  assert.match(ui, /WARN_ONLY/);
  assert.match(ui, /ENFORCE/);
  assert.match(ui, /POSTPAID/);
  assert.match(ui, /Mandatory evidence reference/);
});
