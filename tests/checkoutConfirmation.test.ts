import { test } from 'node:test';
import assert from 'node:assert/strict';
import { useOrderDeliveryOperations } from '../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations';

for (const grouped of [false, true]) {
  test('prior checkout recovery requires explicit separate purchase, grouped=' + grouped, async t => {
    const storage = new Map<string,string>();
    const messages: string[] = [];
    let consent = false;
    const globals = {
      sessionStorage: {
        getItem: (k: string) => storage.get(k) ?? null,
        setItem: (k: string,v: string) => storage.set(k,v),
        removeItem: (k: string) => storage.delete(k),
      },
      window: { confirm: (message: string) => { messages.push(message); return consent; } },
    };
    for (const [name,value] of Object.entries(globals)) {
      const old = Object.getOwnPropertyDescriptor(globalThis,name);
      Object.defineProperty(globalThis,name,{configurable:true,value});
      t.after(() => { if (old) Object.defineProperty(globalThis,name,old); else Reflect.deleteProperty(globalThis,name); });
    }
    const keys: string[] = [];
    const lookups: string[] = [];
    const reference = grouped ? {checkoutGroupId:'prior-group'} : {orderId:'prior-order'};
    const results = [new Response(null,{status:404}), Response.json({orderId:'o',checkoutGroupId:'g'}),
      Response.json(reference),Response.json(reference)];
    t.mock.method(globalThis,'fetch',async (url: string,init: RequestInit) => {
      const key = new Headers(init.headers).get('Idempotency-Key')!;
      if (init.method === 'POST') {
        keys.push(key);
        if (keys.length === 1 || keys.length === 6) throw new Error('lost response');
        return Response.json({message:'This idempotency key was already used for a different checkout request'},{status:409});
      }
      lookups.push(url);
      assert.equal(init.cache,'no-store');
      assert.equal(key,keys[0]);
      return results.shift()!;
    });
    const cartCalculations = {itemSubtotal:20, finalTotal:20, deliveryFee:0};
    const operations = useOrderDeliveryOperations({
      user:{email:'a@example.test'}, cart:[{product:{id:'p',sellerId:'s',sellerPrice:20},quantity:1}],
      cartCalculations, showToast:()=>{}, clearCart:()=>assert.fail('must retain cart'),
    } as unknown as Parameters<typeof useOrderDeliveryOperations>[0]);
    const submit = () => operations.createOrder({fulfilmentMode:grouped?'STORE_PICKUP':'DELIVERY',
      deliveryAddress:'Synthetic', paymentMethod:'COD'} as Parameters<typeof operations.createOrder>[0]);
    assert.equal(await submit(),null);
    cartCalculations.finalTotal = 22;
    for (let i=0;i<3;i++) {
      assert.equal(await submit(),null);
      assert.equal(storage.size,1);
    }
    assert.equal(messages.length,1);
    assert.match(messages[0],grouped ? /prior-group/ : /prior-order/);
    consent = true;
    assert.equal(await submit(),null);
    assert.equal(storage.size,0);
    assert.equal(keys.length,5);
    assert.equal(new Set(keys).size,1);
    assert.deepEqual(lookups,Array(4).fill('/api/v1/buyers/me/checkout-confirmation?grouped='+grouped));
    assert.equal(await submit(),null);
    assert.notEqual(keys[5],keys[0]);
  });
}
