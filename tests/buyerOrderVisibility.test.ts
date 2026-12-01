import test from 'node:test';
import assert from 'node:assert/strict';
import { matchesBuyerOrderIdentity, isActiveBuyerOrder, mergeBuyerOrderSnapshots, retainActiveBuyerCheckoutSiblings } from '../src/entities/buyerOrderVisibility';
import type { Order } from '../src/types';
import { readFileSync } from 'node:fs';
const read = (path: string) => readFileSync(new URL(path, import.meta.url), 'utf8');

const order = (overrides: Partial<Order> = {}): Order => ({
  id: 'ORD-1', buyerName: 'Buyer', buyerEmail: 'buyer@example.com', buyerPhone: '+91 98765 43210',
  deliveryAddress: 'Kurali', deliveryLocality: 'Kurali', items: [], sellerId: 'seller-1',
  sellerName: 'Store', sellerLocality: 'Kurali', subtotal: 100, billDiscountAmount: 0,
  couponDiscountAmount: 0, deliveryFee: 0, isFreeDelivery: true, totalAmount: 100,
  paymentMethod: 'COD', paymentStatus: 'pending_cod', status: 'placed',
  placedAt: new Date(1_000_000).toISOString(), deliveryOtp: '', distanceKm: 1, statusUpdates: [],
  ...overrides,
});

test('buyer order ownership matches normalized email or verified phone without matching everyone', () => {
  const current = order();
  assert.equal(matchesBuyerOrderIdentity(current, { email: ' BUYER@EXAMPLE.COM ' }), true);
  assert.equal(matchesBuyerOrderIdentity(current, { phone: '09876543210' }), true);
  assert.equal(matchesBuyerOrderIdentity(current, { email: 'other@example.com', phone: '9000000000' }), false);
  assert.equal(matchesBuyerOrderIdentity(current, {}), false);
});

test('active order classification excludes every terminal lifecycle state', () => {
  for (const status of ['delivered', 'completed', 'cancelled', 'canceled', 'rejected', 'failed', 'refunded', 'returned', 'closed']) {
    assert.equal(isActiveBuyerOrder(order({ status: status as Order['status'] })), false, status);
  }
  assert.equal(isActiveBuyerOrder(order({ status: 'out_for_delivery' })), true);
});

test('current orders retain cancelled delivery siblings while a checkout remains active but keep pickup independent',()=>{
 const cancelledDelivery=order({id:'DELIVERY-CANCELLED',checkoutGroupId:'CHK-ACTIVE',status:'cancelled'});
 const activeDelivery=order({id:'DELIVERY-ACTIVE',checkoutGroupId:'CHK-ACTIVE',status:'accepted_by_seller'});
 const cancelledPickup=order({id:'PICKUP-CANCELLED',checkoutGroupId:'CHK-PICKUP-ACTIVE',fulfilmentMode:'STORE_PICKUP',status:'cancelled'});
 const activePickup=order({id:'PICKUP-ACTIVE',checkoutGroupId:'CHK-PICKUP-ACTIVE',fulfilmentMode:'STORE_PICKUP',status:'ready_for_pickup'});
 const visible=retainActiveBuyerCheckoutSiblings([cancelledDelivery,activeDelivery,cancelledPickup,activePickup]);
 assert.deepEqual(visible.map(item=>item.id),['DELIVERY-CANCELLED','DELIVERY-ACTIVE','PICKUP-ACTIVE']);
});

test('stale list sync preserves only this buyer recent confirmed active local orders', () => {
  const now = 2_000_000;
  const recent = order({ id: 'ORD-RECENT', placedAt: new Date(now - 30_000).toISOString() });
  const old = order({ id: 'ORD-OLD', placedAt: new Date(now - 20 * 60_000).toISOString() });
  const otherBuyer = order({ id: 'ORD-OTHER', buyerEmail: 'other@example.com', placedAt: new Date(now - 30_000).toISOString() });
  const terminal = order({ id: 'ORD-DONE', status: 'delivered', placedAt: new Date(now - 30_000).toISOString() });
  const remote = order({ id: 'ORD-SERVER', placedAt: new Date(now - 60_000).toISOString() });
  const merged = mergeBuyerOrderSnapshots([remote], [recent, old, otherBuyer, terminal], { email: 'buyer@example.com' }, now);
  assert.deepEqual(merged.map(item => item.id), ['ORD-RECENT', 'ORD-SERVER']);
});

test('remote checkout group replaces an optimistic local checkout group', () => {
  const now = 2_000_000;
  const local = order({ id: 'GROUP-1', checkoutGroupId: 'GROUP-1', placedAt: new Date(now - 1000).toISOString() });
  const remote = order({ id: 'SELLER-ORDER-1', checkoutGroupId: 'GROUP-1', placedAt: local.placedAt });
  const merged = mergeBuyerOrderSnapshots([remote], [local], { email: 'buyer@example.com' }, now);
  assert.equal(merged.length, 1);
  assert.equal(merged[0].id, 'SELLER-ORDER-1');
});


test('buyer order list refresh is automatic and stale sync preserves confirmed checkout', () => {
  const account = read('../src/features/buyer-account/ui/BuyerAccountPage.tsx');
  const sync = read('../src/context/useBackendSync.ts');
  const placement = read('../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts');
  assert.match(account, /if \(section === 'orders' \|\| section === 'current'\) void refreshBuyerOrders\(\)/);
  assert.match(account, /matchesBuyerOrderIdentity\(order, user\)/);
  assert.match(sync, /mergeBuyerOrderSnapshots\(remoteBuyerOrders, prev, user\)/);
  assert.match(placement, /setOrders\(prev => \[\.\.\.ordersForContext, \.\.\.prev\.filter/);
  assert.match(placement, /independentPickupCheckout = isStorePickupCheckout && confirmedOrders\.length > 1/);
  assert.match(placement, /ordersForContext = independentPickupCheckout \? groupedBuyerOrders : \[buyerOrder\]/);
});

test('stale order-list sync preserves each store-pickup seller order sharing a checkout reference',()=>{
 const now=2_000_000;
 const first=order({id:'PICKUP-1',checkoutGroupId:'CHK-PICKUP',fulfilmentMode:'STORE_PICKUP',placedAt:new Date(now-30_000).toISOString()});
 const second=order({id:'PICKUP-2',checkoutGroupId:'CHK-PICKUP',fulfilmentMode:'STORE_PICKUP',placedAt:new Date(now-20_000).toISOString()});
 const merged=mergeBuyerOrderSnapshots([first],[second],{email:'buyer@example.com'},now);
 assert.deepEqual(merged.map(item=>item.id),['PICKUP-2','PICKUP-1']);
});
