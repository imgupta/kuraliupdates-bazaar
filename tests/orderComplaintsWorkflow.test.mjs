import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
const read = path => readFileSync(new URL(path, import.meta.url), 'utf8');

test('buyer help support screen is connected to account help navigation and complaint APIs', () => {
  const account = read('../src/components/Buyer/BuyerAccountPage.tsx');
  const screen = read('../src/components/Buyer/BuyerHelpSupport.tsx');
  const api = read('../src/services/domains/buyerPaymentsApi.ts');
  assert.match(account, /section === 'help' && <BuyerHelpSupport/);
  assert.match(account, /title="Help & Support" value="Report an order problem, submit a complaint and track store responses\." action="Open Help & Support"/);
  assert.doesNotMatch(account, /action="Coming soon" onClick=\{\(\) => onSection\('help'\)\}/);
  assert.match(screen, /buyerPaymentsApi\.getIssues\(\)/);
  assert.match(screen, /buyerPaymentsApi\.reportIssue\(/);
  assert.match(screen, /sellerResponse/);
  assert.match(api, /getIssues: \(\) => request\('\/buyers\/orders\/issues'\)/);
});

test('seller and Admin portals expose complaint workspaces', () => {
  const seller = read('../src/features/seller/SellerPortal.tsx');
  const sellerScreen = read('../src/components/Seller/SellerComplaintsWorkspace.tsx');
  const admin = read('../src/features/admin/AdminPortal.tsx');
  const adminScreen = read('../src/features/admin/AdminComplaintsTab.tsx');
  assert.match(seller, /activeTab === 'complaints' && <SellerComplaintsWorkspace/);
  assert.match(sellerScreen, /respondToComplaint/);
  assert.match(admin, /activeAdminTab === 'complaints' && <AdminComplaintsTab/);
  assert.match(adminScreen, /adminApi\.updateOrderIssue/);
});

test('complaint backend persists SLA deadlines, escalates idempotently and blocks suspended sellers at checkout', () => {
  const service = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerDirectPaymentService.java');
  const order = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/OrderService.java');
  const migration = read('../backend-java-spring/src/main/resources/db/migration/V58__production_order_complaint_workflow.sql');
  const suspension = read('../backend-java-spring/src/main/resources/db/migration/V59__complaint_seller_suspension.sql');
  const reminder = read('../backend-java-spring/src/main/resources/db/migration/V60__complaint_sla_reminder_idempotency.sql');
  assert.match(migration, /ESCALATION_DUE_AT/);
  assert.match(migration, /ORDER_ISSUE_AUDIT/);
  assert.match(service, /@Scheduled\(fixedDelayString/);
  assert.match(service, /SLA_ESCALATED/);
  assert.match(service, /FIRST_RESPONSE_REMINDER_AT/);
  assert.match(suspension, /COMPLAINT_SUSPENDED/);
  assert.match(reminder, /FIRST_RESPONSE_REMINDER_AT/);
  assert.match(order, /COMPLAINT_SUSPENDED FROM SELLERS WHERE SELLER_ID=\? FOR UPDATE/);
  assert.match(order, /temporarily unable to accept new orders/);
});
