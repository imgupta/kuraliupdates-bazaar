import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buyerOrdersApi } from '../src/services/domains/buyerOrdersApi';
import { buildCheckoutOrderDraft } from '../src/entities/checkoutOrderDraft';

for (const mode of ['delivery', 'basket', 'pickup', 'Buy Now']) {
  test(mode + ': lost confirmation, repricing, exact replay and deliberate reorder', async t => {
    const old = Object.getOwnPropertyDescriptor(globalThis, 'sessionStorage');
    const storage = new Map<string, string>();
    Object.defineProperty(globalThis, 'sessionStorage', { configurable: true, value: {
      getItem: (k: string) => storage.get(k) ?? null,
      setItem: (k: string, v: string) => storage.set(k, v),
      removeItem: (k: string) => storage.delete(k),
    }});
    t.after(() => {
      if (old) Object.defineProperty(globalThis, 'sessionStorage', old);
      else Reflect.deleteProperty(globalThis, 'sessionStorage');
    });
    const committed = new Map<string, string>();
    const keys: string[] = [];
    t.mock.method(globalThis, 'fetch', async (url: string, init: RequestInit) => {
      const key = new Headers(init.headers).get('Idempotency-Key')!;
      keys.push(key);
      const body = String(init.body);
      if (committed.has(key) && committed.get(key) !== body)
        return Response.json({message: 'This idempotency key was already used for a different checkout request'}, {status:409});
      committed.set(key, body);
      if (keys.length === 1 || keys.length === 5) throw new Error('connection lost after commit');
      const entry = {order:{orderId:key}, deliveryOtp:null};
      return Response.json(url.endsWith('/checkout') ? {checkoutGroupId:key, orders:[entry]} : entry);
    });
    const submit = (price: number, buyer = 'buyer', seller = 'a') => {
      const basket = mode === 'basket';
      const items = (basket ? [seller,'b'] : [seller]).map(sellerId => ({
        product:{sellerId, id:'p-'+sellerId, sellerPrice:price}, quantity:1,
      }));
      const subtotal = price * items.length;
      const fee = basket ? 0 : price === 20 ? 0 : 2;
      const totalAmount = subtotal + fee;
      const draft = buildCheckoutOrderDraft({
        checkoutItems: items, user:{email:buyer+'@example.test'}, isolatedCheckout:mode === 'Buy Now',
        orderData:{paymentMethod:'COD', fulfilmentMode:mode === 'pickup'?'STORE_PICKUP':'DELIVERY', deliveryAddress:'Synthetic'},
        cartCalculations:{itemSubtotal:subtotal,finalTotal:subtotal,deliveryFee:0},
      } as Parameters<typeof buildCheckoutOrderDraft>[0]);
      return buyerOrdersApi.placeOrder(draft, {subtotal,deliveryFee:0,buyerPlatformFee:fee,totalAmount,
        itemTotals:Object.fromEntries(items.map(i=>[i.product.id,price])),
        sellerTotals:Object.fromEntries(items.map(i=>[i.product.sellerId,price+fee]))});
    };
    await assert.rejects(submit(20), /Order History/);
    await assert.rejects(submit(21), /Order History/);
    assert.equal(committed.size, 1);
    await submit(20);
    assert.deepEqual(keys,[keys[0],keys[0],keys[0]]);
    await submit(20);
    assert.notEqual(keys[3],keys[0]);
    assert.equal(committed.size,2);
    await assert.rejects(submit(20), /Order History/);
    await submit(20, 'other');
    await submit(20, 'buyer', 'other-store');
    assert.equal(new Set(keys.slice(4)).size, 3);
    await submit(20);
    assert.equal(keys[7], keys[4]);
  });
}
