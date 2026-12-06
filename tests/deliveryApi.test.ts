import test from 'node:test';
import assert from 'node:assert/strict';
import { deliveryApi, toDeliveryOrderViewModel } from '../src/services/domains/deliveryApi';

test('available delivery job maps only dispatch fields without the generic order mapper', () => {
  const order = toDeliveryOrderViewModel({
    orderId: 'ORD-AVAILABLE',
    deliveryLocality: 'Kurali',
    sellerName: 'Fresh Mart',
    sellerAddress: 'Main Bazaar',
    sellerLocality: 'Kurali',
    checkoutGroupId: 'CHECKOUT-1',
    fulfilmentStatus: 'READY_FOR_PICKUP',
    fulfilmentMode: 'DELIVERY',
    status: 'READY_FOR_PICKUP',
    distanceKm: 2.5,
    estimatedDeliveryMins: 18,
    placedAt: '2026-12-06T08:00:00',
  });
  assert.equal(order.id, 'ORD-AVAILABLE');
  assert.equal(order.status, 'ready_for_pickup');
  assert.equal(order.checkoutGroupId, 'CHECKOUT-1');
  assert.equal(order.sellerName, 'Fresh Mart');
  assert.equal(order.distanceKm, 2.5);
  assert.equal(order.estimatedDeliveryMins, 18);
  assert.equal(order.buyerName, '');
  assert.deepEqual(order.items, []);
});

test('assigned delivery job preserves buyer, seller, address and item identity fields', () => {
  const order = toDeliveryOrderViewModel({
    orderId: 'ORD-ASSIGNED',
    buyerName: 'Buyer',
    buyerPhone: '9876500000',
    deliveryAddress: '2 Test Road',
    deliveryLocality: 'Kurali',
    deliveryLatitude: 30.82,
    deliveryLongitude: 76.57,
    sellerName: 'Fresh Mart',
    sellerAddress: 'Main Bazaar',
    sellerLocality: 'Kurali',
    checkoutGroupId: 'CHECKOUT-2',
    fulfilmentStatus: 'PICKED_UP',
    fulfilmentMode: 'DELIVERY',
    status: 'PICKED_UP',
    deliveryAgentId: 'AGENT-1',
    distanceKm: 3,
    estimatedDeliveryMins: 12,
    placedAt: '2026-12-06T08:00:00',
    updatedAt: '2026-12-06T08:10:00',
    items: [{ productId: 'P-1', title: 'Milk', quantity: 2 }],
  });
  assert.equal(order.id, 'ORD-ASSIGNED');
  assert.equal(order.status, 'picked_up');
  assert.equal(order.deliveryAgentId, 'AGENT-1');
  assert.equal(order.buyerName, 'Buyer');
  assert.equal(order.deliveryLatitude, 30.82);
  assert.equal(order.deliveryLongitude, 76.57);
  assert.equal(order.items[0].productId, 'P-1');
  assert.equal(order.items[0].quantity, 2);
});

test('delivery claim success resolves void and HTTP conflict rejects with server reason', async () => {
  const originalFetch = globalThis.fetch;
  const originalStorage = globalThis.localStorage;
  Object.defineProperty(globalThis, 'localStorage', {
    configurable: true,
    value: { getItem: () => 'test-session-token' },
  });
  try {
    globalThis.fetch = async () => new Response('{}', { status: 200 });
    const success = await deliveryApi.claimDeliveryJob('ORD-1', 'AGENT-1');
    assert.equal(success, undefined);

    globalThis.fetch = async () => new Response(
      JSON.stringify({ message: 'This job has already been claimed.' }),
      { status: 409, headers: { 'Content-Type': 'application/json' } },
    );
    await assert.rejects(
      deliveryApi.claimDeliveryCheckoutGroup('CHECKOUT-1', 'AGENT-1'),
      /already been claimed/,
    );
  } finally {
    globalThis.fetch = originalFetch;
    Object.defineProperty(globalThis, 'localStorage', {
      configurable: true,
      value: originalStorage,
    });
  }
});
