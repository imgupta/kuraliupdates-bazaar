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
