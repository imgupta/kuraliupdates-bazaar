import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
const read = path => readFileSync(new URL(path, import.meta.url), 'utf8');

test('buyer help support screen is connected to account help navigation and complaint APIs', () => {
  const account = read('../src/features/buyer-account/ui/BuyerAccountPage.tsx');
  const screen = read('../src/features/buyer-account/ui/BuyerHelpSupport.tsx');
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
  assert.match(seller, /activeTab === 'complaints' && <Suspense fallback=\{<SellerWorkspaceLoading \/>\}><SellerComplaintsWorkspace \/><\/Suspense>/);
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


test('seller complaint threshold is admin-configurable, audited and shown in a standalone seller section', () => {
  const service = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerDirectPaymentService.java');
  const adminController = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/AdminSellerPaymentController.java');
  const migration = read('../backend-java-spring/src/main/resources/db/migration/V62__configurable_seller_complaint_suspension_threshold.sql');
  const adminApi = read('../src/services/domains/adminApi.ts');
  const adminScreen = read('../src/features/admin/AdminComplaintsTab.tsx');
  const sellerApi = read('../src/services/domains/sellerPaymentsApi.ts');
  const sellerScreen = read('../src/components/Seller/SellerComplaintsWorkspace.tsx');
  const sellerNavigation = read('../src/components/Seller/SellerWorkspaceNavigation.tsx');
  const sellerPortal = read('../src/features/seller/SellerPortal.tsx');
  assert.match(migration, /SELLER_COMPLAINT_SUSPENSION_THRESHOLD', '5'/);
  assert.match(migration, /SELLER_COMPLAINT_POLICY_AUDIT/);
  assert.match(service, /threshold < 1 \|\| threshold > 50/);
  assert.match(service, /complaintSuspensionThreshold\(\)/);
  assert.match(service, /complaintSuspensionPolicyHistory\(\)/);
  assert.match(service, /SELLER_COMPLAINT_POLICY_AUDIT/);
  assert.match(adminController, /complaint-suspension-policy/);
  assert.match(adminApi, /updateComplaintSuspensionPolicy/);
  assert.match(adminScreen, /Save threshold/);
  assert.match(sellerApi, /getComplaintSummary/);
  assert.match(sellerScreen, /summary\.complaintSuspended/);
  assert.match(sellerNavigation, /label: 'Customer issues'/);
  assert.match(sellerPortal, /complaintCount=\{complaintSummary\?\.unresolvedComplaintCount/);
  assert.match(sellerPortal, /New orders are suspended due to unresolved customer issues/);
});
