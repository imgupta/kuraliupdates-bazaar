import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buyerOrdersApi } from '../src/services/domains/buyerOrdersApi';

test('checkout quotes the store count and submits the reviewed fee on both routes', async t => {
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
    if (url.includes('fee-quote')) return Response.json({ buyerPlatformFee: 4, storePickupEnabled: true });
    const entry = { order: { orderId: 'synthetic' }, deliveryOtp: null };
    return Response.json(url.endsWith('/checkout') ? { checkoutGroupId: 'group', orders: [entry] } : entry);
  });
  assert.deepEqual(await buyerOrdersApi.quoteBuyerPlatformFee(2), { fee: 4, storePickupEnabled: true });
  assert.equal(requests[0].url, '/api/v1/buyers/platform-fee-quote?sellerCount=2');
  const items = ['a','b'].map(sellerId => ({ product: { sellerId, id: sellerId }, quantity: 1 })) as any;
  await buyerOrdersApi.placeOrder({ items: items.slice(0,1), fulfilmentMode: 'STORE_PICKUP' }, 2);
  await buyerOrdersApi.placeOrder({ items, fulfilmentMode: 'DELIVERY' }, 4);
  await buyerOrdersApi.placeOrder({ items: items.slice(0,1), fulfilmentMode: 'DELIVERY' }, 0);
  await buyerOrdersApi.placeOrder({ items, fulfilmentMode: 'DELIVERY' }, 6);
  assert.equal(keys[1], keys[3], 'a refreshed fee must not select a new pending checkout key');
  assert.equal(requests[1].payload.fulfilmentMode, 'STORE_PICKUP');
  assert.deepEqual(requests.slice(1).map(r => [r.url,r.payload.expectedBuyerPlatformFee]), [
    ['/api/v1/buyers/orders/checkout',2], ['/api/v1/buyers/orders/checkout',4], ['/api/v1/buyers/orders',0], ['/api/v1/buyers/orders/checkout',6],
  ]);
});

test('missing fee is never shown as zero', async t => {
  t.mock.method(globalThis, 'fetch', async () => Response.json({}));
  await assert.rejects(buyerOrdersApi.quoteBuyerPlatformFee(1), /Unable to verify/);
});
