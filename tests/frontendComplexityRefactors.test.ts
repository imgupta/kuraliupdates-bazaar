import { test } from 'node:test';
import assert from 'node:assert/strict';
import type { CartItem, DailyHelpSlot, Order } from '../src/types/index.ts';
import type { UserProfile } from '../src/entities/userProfile.ts';
import {
  buyNowDeliveryFee, checkoutItemSubtotal, checkoutPickupTotal,
  checkoutReferenceSavings, checkoutSellerIds, checkoutUnitPrice,
} from '../src/entities/checkoutPricing.ts';
import { buildCheckoutOrderDraft } from '../src/entities/checkoutOrderDraft.ts';
import {
  filterSellerOrders, filterSellerProducts, sellerOrderBuckets, sellerStockBuckets,
} from '../src/entities/sellerDashboardSelectors.ts';
import { bookableStartTimes, formatDuration, indiaDateString } from '../src/entities/dailyHelpScheduling.ts';

const cartItem = (overrides: Record<string, unknown> = {}): CartItem => ({
  product: {
    id: 'p-1', sellerId: 'seller-1', sellerName: 'Kurali Store', sellerLocality: 'Main Bazaar',
    title: 'Milk', category: 'Dairy', unit: '1 litre', mrp: 60, sellerPrice: 50,
    additionalDiscountPercent: 10, stock: 8, baseDeliveryFee: 30, minOrderForFreeDelivery: 499,
  },
  quantity: 2,
  ...overrides,
} as unknown as CartItem);

test('checkout pricing preserves negotiated prices, discounts, seller IDs and pickup totals', () => {
  const items = [cartItem(), cartItem({
    product: { ...cartItem().product, id: 'p-2', sellerId: 'seller-2', mrp: 100, sellerPrice: 80 },
    negotiatedPrice: 70,
    quantity: 1,
  })];
  assert.equal(checkoutUnitPrice(items[0]), 45);
  assert.equal(checkoutUnitPrice(items[1]), 70);
  assert.equal(checkoutItemSubtotal(items), 160);
  assert.equal(checkoutReferenceSavings(items), 40);
  assert.deepEqual(checkoutSellerIds(items), ['seller-1', 'seller-2']);
  assert.equal(buyNowDeliveryFee([cartItem()], 500), 0);
  assert.equal(buyNowDeliveryFee([cartItem()], 200), 30);
  assert.equal(checkoutPickupTotal(true, 160, {
    subtotal: 200, billDiscount: 10, couponDiscount: 5, itemSubtotal: 200, deliveryFee: 30, finalTotal: 215,
  }), 160);
  assert.equal(checkoutPickupTotal(false, 160, {
    subtotal: 200, billDiscount: 10, couponDiscount: 5, itemSubtotal: 200, deliveryFee: 30, finalTotal: 215,
  }), 185);
});

test('order draft keeps isolated checkout totals separate from cart discounts and fees', () => {
  const item = cartItem();
  const order = buildCheckoutOrderDraft({
    orderData: { deliveryAddress: '12 Main Road', paymentMethod: 'COD', fulfilmentMode: 'DELIVERY' },
    checkoutItems: [item],
    user: { name: 'Buyer', email: 'buyer@example.test', phone: '9999999999', locality: 'Kurali' } as UserProfile,
    cartCalculations: {
      itemSubtotal: 100, totalBillDiscount: 10, couponDiscount: 5,
      deliveryFee: 30, isFreeDelivery: false, finalTotal: 115,
    },
    isolatedCheckout: true,
  });
  assert.equal(order.subtotal, 90);
  assert.equal(order.totalAmount, 90);
  assert.equal(order.deliveryFee, 0);
  assert.equal(order.billDiscountAmount, 0);
  assert.equal(order.couponDiscountAmount, 0);
  assert.equal(order.sellerId, 'seller-1');
  assert.equal(order.items.length, 1);
});

test('seller inventory and order selectors preserve query and status filters', () => {
  const products = [
    { id: '1', title: 'Milk', category: 'Dairy', unit: '1L', stock: 8 },
    { id: '2', title: 'Bread', category: 'Bakery', unit: '1 pc', stock: 3 },
    { id: '3', title: 'Rice', category: 'Grocery', unit: '5kg', stock: 0 },
  ];
  assert.deepEqual(filterSellerProducts(products, ' MILK ', 'IN_STOCK').map(product => product.id), ['1']);
  assert.deepEqual(filterSellerProducts(products, '', 'LOW').map(product => product.id), ['2']);
  assert.deepEqual(filterSellerProducts(products, '', 'OUT').map(product => product.id), ['3']);
  assert.deepEqual(sellerStockBuckets(products).lowStock.map(product => product.id), ['2']);
  assert.deepEqual(sellerStockBuckets(products).outOfStock.map(product => product.id), ['3']);

  const orders = [
    { orderId: 'A1', buyerName: 'Asha', deliveryAddress: 'Main Road', status: 'PLACED' },
    { orderId: 'A2', buyerName: 'Ravi', deliveryAddress: 'Clock Tower', status: 'ACCEPTED_BY_SELLER' },
    { orderId: 'A3', buyerName: 'Asha', deliveryAddress: 'Bazaar', status: 'DELIVERED' },
  ];
  assert.deepEqual(filterSellerOrders(orders, 'asha', 'ALL').map(order => order.orderId), ['A1', 'A3']);
  assert.deepEqual(filterSellerOrders(orders, '', 'PLACED').map(order => order.orderId), ['A1']);
  const buckets = sellerOrderBuckets(orders);
  assert.deepEqual(buckets.completed.map(order => order.orderId), ['A3']);
  assert.deepEqual(buckets.incoming.map(order => order.orderId), ['A1', 'A2']);
  assert.deepEqual(buckets.awaitingAcceptance.map(order => order.orderId), ['A1']);
  assert.deepEqual(buckets.awaitingPickup.map(order => order.orderId), ['A2']);
});

test('Daily Help time helpers retain India timezone, duration and 15-minute booking rules', () => {
  const now = new Date('2026-11-29T10:00:00+05:30');
  assert.equal(indiaDateString(now), '2026-11-29');
  assert.equal(formatDuration(3661), '01:01:01');
  assert.equal(formatDuration(65), '01:05');
  const slot = {
    slotId: 'slot-1', professionalName: 'Test Professional', slotDate: '2026-11-29',
    startTime: '11:00', endTime: '13:00',
  } as DailyHelpSlot;
  assert.deepEqual(bookableStartTimes(slot, 1, now), [
    '11:00', '11:15', '11:30', '11:45', '12:00',
  ]);
  assert.deepEqual(bookableStartTimes({ ...slot, slotDate: '2026-11-30' }, 2, now), [
    '11:00', '11:15',
  ]);
  assert.deepEqual(bookableStartTimes({ ...slot, endTime: '11:30' }, 1, now), []);
});
