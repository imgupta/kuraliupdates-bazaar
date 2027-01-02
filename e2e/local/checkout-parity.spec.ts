import {test,expect} from '@playwright/test';

for (const mode of ['buy','basket','drawer','free']) test('reviewed checkout amounts '+mode, async ({page}) => {
  await page.setViewportSize({width:390,height:844});
  await page.route('**/src/context/AppContext.tsx*', r=>r.fulfill({contentType:'application/javascript',body:'export const useApp=()=>window.fixture'}));
  const quote={subtotal:20,deliveryFee:25,buyerPlatformFee:0,totalAmount:45,itemTotals:{p:20},sellerTotals:{s:45}};
  if (mode==='free') Object.assign(quote,{deliveryFee:0,totalAmount:20,sellerTotals:{s:20}});
  await page.route('**/api/**',r=>{
    const path = new URL(r.request().url()).pathname;
    if(path.endsWith('/payment-options')) return r.fulfill({json:{codEnabled:true}});
    if(path.endsWith('/delivery-estimate')) return r.fulfill({json:{estimatedDeliveryMins:20}});
    if(path.endsWith('/quote')) return r.fulfill({json:quote});
    return r.abort();
  });
  await page.goto('/e2e/local/fixtures/checkout-parity.html?'+mode);
  if(mode==='drawer'){
    await expect(page.getByText(/Final Payable/)).toContainText(/checkout/);
    return;
  }
  const payable = quote.totalAmount.toFixed(2);
  await page.getByText('Continue to Payment').filter({hasText:payable}).click({timeout:5000});
  const placed=page.waitForRequest(r=>r.url().endsWith('/buyers/orders'));
  await page.getByText('Place COD Order').filter({hasText:payable}).click();
  const body=(await placed).postDataJSON();
  expect(body.expectedQuote).toEqual(quote);
  expect([body.deliveryFee,body.finalPayable,body.totalAmount]).toEqual([quote.deliveryFee,quote.totalAmount,quote.totalAmount]);
});

for (const width of [320,390,1280]) test('unsupported savings stay out of the cart estimate '+width, async ({page}) => {
  await page.setViewportSize({width,height:844});
  await page.addInitScript(negotiated=>{
    localStorage.setItem('kurali_cart',JSON.stringify([{product:{id:'p',sellerId:'s',sellerName:'Shop',name:'Synthetic',mrp:30,sellerPrice:25,additionalDiscountPercent:negotiated ? 0 : 20,stock:10},quantity:1,...(negotiated ? {negotiatedPrice:20,acceptedOfferId:"offer"} : {})}]));
    localStorage.setItem('kurali_applied_coupon',JSON.stringify({code:'SAVED',flatDiscount:6}));
  },width===1280);
  await page.route('**/src/context/AppContext.tsx*', r=>r.fulfill({contentType:'application/javascript',body:'export const useApp=()=>window.fixture'}));
  await page.route('**/api/**',r=>{
    const path=new URL(r.request().url()).pathname;
    if(path.endsWith('/payment-options')) return r.fulfill({json:{codEnabled:true}});
    if(path.endsWith('/delivery-estimate')) return r.fulfill({json:{estimatedDeliveryMins:20}});
    if(path.endsWith('/quote')) return r.fulfill({json:{subtotal:20,deliveryFee:35,buyerPlatformFee:0,totalAmount:55,itemTotals:{p:20},sellerTotals:{s:55}}});
    return r.abort();
  });
  await page.goto('/e2e/local/fixtures/checkout-parity.html?discounts');
  const estimate = await page.getByText(/Final Payable/).locator('..').innerText();
  const summary = await page.locator('body').innerText();
  const disabled = await page.getByRole('button',{name:/Apply a coupon/,disabled:true}).count();
  if (width === 390) {
    await page.getByRole('button',{name:'Remove saved coupon'}).click();
    await expect(page.getByRole('button',{name:'Remove saved coupon'})).toHaveCount(0);
    await expect(page.getByText(/Final Payable/).locator('..')).toContainText('55.00');
    await expect.poll(()=>page.evaluate(()=>localStorage.getItem('kurali_applied_coupon'))).toBeNull();
  }
  await page.getByRole('button',{name:'Proceed to Checkout'}).click();
  await expect(page.getByText('Continue to Payment')).toContainText('55.00');
  expect(estimate).toContain('55.00');
  expect(summary).toContain('10.00');
  expect(summary).toMatch(/Product savings/);
  expect(summary).toContain('Unavailable');
  expect(summary).not.toMatch(/Discount Applied|Total savings|SAVED/);
  expect(disabled).toBe(1);
});
