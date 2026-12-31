import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = p => fs.readFileSync(new URL(p, import.meta.url), 'utf8');
const portal = read('../src/features/seller/SellerPortal.tsx');
const overview = read('../src/components/Seller/SellerOverviewWorkspace.tsx');
const orders = read('../src/components/Seller/SellerOrdersWorkspace.tsx');
const returnsUi = read('../src/components/Seller/SellerReturnsWorkspace.tsx');
const returnsApi = read('../src/services/domains/sellerReturnsApi.ts');
const buyerReturnsUi = read('../src/features/buyer-orders/ui/BuyerReturnPanel.tsx');
const deliveryReturnsUi = read('../src/components/Delivery/DeliveryReturnsWorkspace.tsx');
const tracking = read('../src/features/buyer-orders/ui/OrderTrackingPage.tsx');
const deliveryPortal = read('../src/features/delivery/DeliveryPortal.tsx');
const service = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerReturnService.java');
const controller = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/SellerReturnController.java');
const migration = read('../backend-java-spring/src/main/resources/db/migration/V51__seller_item_returns_and_agent_pickup.sql');
const initialPolicy = read('../backend-java-spring/src/main/resources/db/migration/V52__configurable_item_return_policies.sql');
const policies = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/ReturnPolicyService.java');
const policyMigration = read('../backend-java-spring/src/main/resources/db/migration/V53__non_returnable_default_and_product_overrides.sql');
const admin = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/AdminController.java');
const adminUi = read('../src/features/admin/AdminReturnPolicies.tsx');
const orderEntity = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/entity/OrderEntity.java');

test('seller portal starts on an actionable operations overview', () => {
  assert.match(portal, /useState<SellerWorkspaceTab>\(getInitialSellerWorkspaceTab\)/);
  assert.match(portal, /const getInitialSellerWorkspaceTab = .*?: 'overview';\s*} catch {\s*return 'overview';/s);
  assert.match(portal, /activeTab === 'overview' && \(\s*<SellerWorkspaceLoader>\s*<SellerOverviewWorkspace/);
  assert.match(overview, /label="Needs acceptance" count={awaitingAcceptance.length}.*onFilterOrders\('PLACED'\)/);
  assert.match(overview, /label="Ready for pickup" count={awaitingPickup.length}.*onFilterOrders\(/);
  assert.match(overview, /label="Low stock" count={lowStockProducts.length}.*onNavigate\('inventory'\)/);
  assert.match(overview, /label="Out of stock" count={outOfStockProducts.length}.*onNavigate\('inventory'\)/);
});

test('seller orders support search and status filtering', () => {
  assert.match(portal, /filterSellerOrders\(orders, orderSearch, orderStatusFilter\)/);
  assert.match(portal, /<SellerOrdersWorkspace\s+[^>]*filteredOrders={filteredOrders}[^>]*onSearchChange={setOrderSearch}[^>]*onStatusChange={setOrderStatusFilter}/);
  assert.match(orders, /Search order ID, buyer or address/);
  assert.match(orders, /<select value={orderStatusFilter} onChange={event => onStatusChange\(event.target.value\)}/);
  assert.match(orders, /filteredOrders\.filter\(/);
});

test('seller returns workspace is connected to physical return cases', () => {
  assert.match(portal, /activeTab === 'returns'.*SellerReturnsWorkspace/s);
  assert.match(returnsUi, /sellerReturnsApi\.decide/);
  assert.match(returnsUi, /sellerReturnsApi\.refund/);
  assert.match(returnsUi, /originalPaymentMethod/);
  assert.match(returnsApi, /\/sellers\/me\/returns/);
});

test('return service enforces buyer ownership, delivered state and quantity limits', () => {
  assert.match(service, /BUYER_USER_ID/);
  assert.match(service, /DELIVERED/);
  assert.match(service, /remainingQuantity = Math\.max\(0, orderedQuantity - alreadyReturned - unavailable\)/);
  assert.match(service, /if \(quantity > remainingQuantity\)\s*throw new ApiException\(HttpStatus.CONFLICT/);
  assert.match(service, /findByUserId/);
});

test('return pickup is assigned-agent-only and seller refund must use original mode', () => {
  assert.match(service, /assignedTo\(c,a\)/);
  assert.match(service, /RECEIVED_BY_SELLER/);
  assert.match(service, /original\.equals\(supplied\)/);
  assert.match(service, /SELLER_RETURN_EVENTS/);
  assert.match(controller, /ROLE_BUYER/);
  assert.match(controller, /ROLE_DELIVERY/);
});

test('Oracle migration creates case and append-only event records', () => {
  assert.match(migration, /CREATE TABLE SELLER_RETURN_CASES/);
  assert.match(migration, /CREATE TABLE SELLER_RETURN_EVENTS/);
  assert.match(migration, /FK_RETURN_AGENT/);
});

test('buyer can request item returns from delivered order tracking', () => {
  assert.match(tracking, /BuyerReturnPanel/);
  assert.match(tracking, /isDelivered &&/);
  assert.match(buyerReturnsUi, /buyerReturnsApi\.create/);
  assert.match(buyerReturnsUi, /item\.itemId/);
});

test('delivery dashboard supports return collection and seller handover', () => {
  assert.match(deliveryPortal, /DeliveryReturnsWorkspace/);
  assert.match(deliveryReturnsUi, /deliveryReturnsApi\.pickup/);
  assert.match(deliveryReturnsUi, /deliveryReturnsApi\.handover/);
});

test('return eligibility uses category-specific admin policy and delivery timestamp', () => {
  assert.match(service, /KU_RETURN_POLICIES/);
  assert.match(service, /RETURN_WINDOW_DAYS/);
  assert.match(service, /deliveredAt\.plusDays\(windowDays\)/);
  assert.match(service, /IS_RETURNABLE/);
  assert.match(orderEntity, /DELIVERED_AT/);
  assert.match(initialPolicy, /CREATE TABLE KU_RETURN_POLICIES/);
  assert.match(initialPolicy, /INSERT INTO KU_RETURN_POLICIES.*VALUES \('\*',1,7,CURRENT_TIMESTAMP\)/s);
});

test('root admin can configure and audit category return policies', () => {
  assert.match(admin, /\/returns\/policies/);
  assert.match(admin, /requireRootAdmin\(\)/);
  assert.match(admin, /actor = requireRootAdmin\(\);\s*return ResponseEntity.ok\(returnPolicyService.update\(payload, actor.getUserId\(\)\)\)/);
  assert.match(policies, /INSERT INTO KU_RETURN_POLICY_EVENTS/);
  assert.match(adminUi, /adminApi\.updateReturnPolicy/);
  assert.match(adminUi, /category-specific rule overrides the global/);
});

test('delivery return assignment uses the same ACTIVE profile rule as normal delivery jobs', () => {
  assert.match(service, /!"ACTIVE".equalsIgnoreCase\(agent.getStatus\(\)\)/);
});

test('seller confirms physical receipt, condition and accepted quantity before refund', () => {
  assert.match(controller, /\/returns\/\{returnId\}\/receipt/);
  assert.match(service, /sellerConfirmReceipt/);
  assert.match(service, /HANDED_TO_SELLER/);
  assert.match(service, /RECEIPT_DISPUTED/);
  assert.match(service, /ACCEPTED_QUANTITY/);
  assert.match(returnsUi, /sellerReturnsApi\.confirmReceipt/);
  assert.match(returnsUi, /accepted quantity/i);
});

test('return eligibility defaults to disabled and supports product overrides', () => { assert.match(service, /PRODUCT:/); assert.match(service, /productRule/); assert.match(policies, /PRODUCT:\[A-Z0-9_-\]/); assert.match(policyMigration, /UPDATE KU_RETURN_POLICIES SET IS_RETURNABLE=0/); });

test('buyer order tracking displays backend-authoritative item return eligibility and deadline', () => { assert.match(buyerReturnsUi, /buyerReturnsApi\.eligibility/); assert.match(buyerReturnsUi, /Non-returnable/); assert.match(buyerReturnsUi, /returnDeadline/); assert.match(buyerReturnsUi, /returnWindowDays/); assert.match(controller, /return-eligibility/); });
