import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buyerOrdersApi } from '../src/services/domains/buyerOrdersApi';

const items = ['a','b'].map(sellerId => ({
  product: { sellerId, id: 'product-' + sellerId, sellerPrice: 20 }, quantity: 1,
})) as any;
const location = { deliveryLatitude: 30.5, deliveryLongitude: 76.5 };
const quote = {
  subtotal: 40, deliveryFee: 10, buyerPlatformFee: 4, totalAmount: 54,
  sellerTotals: { a: 27, b: 27 }, itemTotals: { 'product-a': 20, 'product-b': 20 },
};

test('checkout requests a server quote and submits all reviewed amounts on both routes', async t => {
  const requests: { url: string; payload: any }[] = [];
  const keys: string[] = [];
  const oldStorage = Object.getOwnPropertyDescriptor(globalThis, 'sessionStorage');
  Object.defineProperty(globalThis, 'sessionStorage', { configurable: true, value: {
    getItem: (key: string) => { keys.push(key); return null; }, setItem: () => {}, removeItem: () => {},
  }});
  t.after(() => {
    if (oldStorage) Object.defineProperty(globalThis, 'sessionStorage', oldStorage);
    else Reflect.deleteProperty(globalThis, 'sessionStorage');
  });
  t.mock.method(globalThis, 'fetch', async (url: string, init: RequestInit) => {
    requests.push({ url, payload: init.body && JSON.parse(String(init.body)) });
    if (url.endsWith('/quote')) {
      assert.equal(init.method, 'POST');
      return Response.json(quote);
    }
    const entry = { order: { orderId: 'synthetic' }, deliveryOtp: null };
    return Response.json(url.endsWith('/checkout') ? { checkoutGroupId: 'group', orders: [entry] } : entry);
  });
  const reviewed = await buyerOrdersApi.quoteCheckout(items, 'DELIVERY', location);
  assert.deepEqual(reviewed, quote);
  assert.equal(requests[0].url, '/api/v1/buyers/orders/quote');
  assert.deepEqual(requests[0].payload, {
    items: [{ productId: 'product-a', quantity: 1 }, { productId: 'product-b', quantity: 1 }],
    fulfilmentMode: 'DELIVERY', ...location,
  });
  const pickup = { subtotal: 20, deliveryFee: 0, buyerPlatformFee: 2, totalAmount: 22,
    sellerTotals: { a: 22 }, itemTotals: { 'product-a': 20 } };
  const noFee = { ...pickup, deliveryFee: 10, buyerPlatformFee: 0, totalAmount: 30, sellerTotals: { a: 30 } };
  const refreshed = { ...quote, buyerPlatformFee: 6, totalAmount: 56, sellerTotals: { a: 28, b: 28 } };
  await buyerOrdersApi.placeOrder({ items: items.slice(0,1), fulfilmentMode: 'STORE_PICKUP' }, pickup);
  await buyerOrdersApi.placeOrder({ items, fulfilmentMode: 'DELIVERY', ...location }, reviewed);
  await buyerOrdersApi.placeOrder({ items: items.slice(0,1), fulfilmentMode: 'DELIVERY', ...location }, noFee);
  await buyerOrdersApi.placeOrder({ items, fulfilmentMode: 'DELIVERY', ...location }, refreshed);
  assert.deepEqual(requests.slice(1).map(r => r.payload.expectedQuote), [pickup, reviewed, noFee, refreshed]);
  assert.equal(keys[1], keys[3], 'a refreshed fee must not select a new pending checkout key');
  assert.equal(requests[1].payload.fulfilmentMode, 'STORE_PICKUP');
  assert.deepEqual(requests.slice(1).map(r => [r.url,r.payload.expectedBuyerPlatformFee]), [
    ['/api/v1/buyers/orders/checkout',2], ['/api/v1/buyers/orders/checkout',4], ['/api/v1/buyers/orders',0], ['/api/v1/buyers/orders/checkout',6],
  ]);
});

test('missing fee is never shown as zero', async t => {
  t.mock.method(globalThis, 'fetch', async () => Response.json({ ...quote, buyerPlatformFee: undefined }));
  await assert.rejects(buyerOrdersApi.quoteCheckout(items, 'DELIVERY', location));
});

test('unavailable quotes block checkout and preserve the server explanation', async t => {
  t.mock.method(globalThis, 'fetch', async () => Response.json({ message: 'Store or product unavailable' }, { status: 409 }));
  await assert.rejects(buyerOrdersApi.quoteCheckout(items, 'DELIVERY', location), /Store or product unavailable/);
});

test('checkout rejects incomplete or inconsistent seller, item and delivery amounts', async t => {
  const invalid = [
    { sellerTotals: { a: 54 } }, { itemTotals: { 'product-a': 40 } },
    { sellerTotals: { a: 28, b: 27 } }, { itemTotals: { 'product-a': 21, 'product-b': 20 } },
    { deliveryFee: 11 }, { deliveryFee: -1, buyerPlatformFee: 15 },
  ];
  t.mock.method(globalThis, 'fetch', async () => Response.json({ ...quote, ...invalid.shift() }));
  for (let count = invalid.length; count > 0; count--) {
    await assert.rejects(buyerOrdersApi.quoteCheckout(items, 'DELIVERY', location), /Unable to verify checkout prices/);
  }
});
