import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mapBackendOrder, type BackendOrder } from '../src/entities/orderMapping.ts';

const baseOrder = (overrides: Partial<BackendOrder> = {}): BackendOrder => ({
  orderId: 'ORD-CURRENT',
  buyerEmail: 'buyer@example.test',
  buyerName: 'Synthetic Buyer',
  buyerPhone: '0000000000',
  deliveryAddress: 'Synthetic address',
  deliveryLocality: 'Kurali',
  totalAmount: 125,
  deliveryFee: 10,
  paymentMethod: 'COD',
  items: [],
  ...overrides,
});

test('maps legacy order id and totalAmount when newer fields are absent', () => {
  const mapped = mapBackendOrder(baseOrder({
    orderId: undefined,
    id: 'ORD-LEGACY',
    totalAmount: 125,
    status: 'OUT_FOR_DELIVERY',
  }));
  assert.equal(mapped.id, 'ORD-LEGACY');
  assert.equal(mapped.totalAmount, 125);
  assert.equal(mapped.status, 'out_for_delivery');
  assert.equal(mapped.paymentStatus, 'pending');
});

test('prefers final payable and preserves checkout and delivery metadata', () => {
  const mapped = mapBackendOrder(baseOrder({
    orderId: 'ORD-NEW',
    totalAmount: 150,
    finalPayable: 132,
    discountAmount: 8,
    deliveryAgentId: 'AGENT-1',
    combinedDeliveryBatchId: 'BATCH-1',
    checkoutGroupId: 'CHECKOUT-1',
    fulfilmentMode: 'STORE_PICKUP',
    distanceKm: 2.5,
  }));
  assert.equal(mapped.id, 'ORD-NEW');
  assert.equal(mapped.totalAmount, 132);
  assert.equal(mapped.billDiscountAmount, 8);
  assert.equal(mapped.deliveryAgentId, 'AGENT-1');
  assert.equal(mapped.combinedDeliveryBatchId, 'BATCH-1');
  assert.equal(mapped.checkoutGroupId, 'CHECKOUT-1');
  assert.equal(mapped.fulfilmentMode, 'STORE_PICKUP');
  assert.equal(mapped.distanceKm, 2.5);
});

test('applies documented locality and fulfilment defaults for legacy payloads', () => {
  const mapped = mapBackendOrder(baseOrder({
    deliveryLocality: '',
    sellerLocality: '',
    fulfilmentMode: undefined,
    status: undefined,
  }));
  assert.equal(mapped.deliveryLocality, 'Kurali');
  assert.equal(mapped.sellerLocality, 'Kurali');
  assert.equal(mapped.fulfilmentMode, 'DELIVERY');
  assert.equal(mapped.status, 'ready_for_pickup');
});

test('order history keeps bill and coupon discounts distinct, including an explicit zero', () => {
  const order = mapBackendOrder(baseOrder({ billDiscountAmount: 0, couponDiscountAmount: 12, discountAmount: 9 }));
  assert.equal(order.billDiscountAmount, 0);
  assert.equal(order.couponDiscountAmount, 12);
});
