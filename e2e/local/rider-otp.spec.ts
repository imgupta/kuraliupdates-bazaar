import { expect, test } from '@playwright/test';

for (const width of [320, 390, 1280]) test('one rider verification at a time and explicit completion only at ' + width, async ({page}) => {
  await page.setViewportSize({width,height:844});
  await page.route('**/src/context/AppContext.tsx*', route => route.fulfill({
    contentType:'application/javascript',
    body:`import {useOrderDeliveryOperations} from '/src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts';
      export const useApp = () => ({orders:[], ...useOrderDeliveryOperations({}),
        showToast:(message,type)=>document.body.dataset.feedback=type+':'+message, syncWithBackend:async()=>{}});`,
  }));
  let attempts = 0;
  let sent!: () => void;
  const resend = new Promise<void>(resolve => { sent = resolve; });
  let release!: () => void;
  const pending = new Promise<void>(resolve => { release = resolve; });
  await page.route('**/api/**', async route => {
    const path = new URL(route.request().url()).pathname;
    if (path.endsWith('/jobs/TEST/resend-otp')) {
      await resend;
      return route.fulfill({json:{success:true,message:'Code refreshed'}});
    }
    if (path.endsWith('/jobs/TEST/verify-otp')) {
      attempts++;
      if (attempts === 1) await pending;
      if (attempts === 1) return route.fulfill({status:400,json:{message:'Rejected'}});
      if (attempts === 2) return route.abort();
      if (attempts === 3) return route.fulfill({json:{}});
      return route.fulfill({json:{success:true,message:'Delivery completed. Payout pending.'}});
    }
    if (route.request().method() !== 'GET') return route.abort();
    if (path.endsWith('/delivery/me')) return route.fulfill({json:{agentId:'R',fullName:'Fixture',status:'ACTIVE',availableForJobs:true}});
    if (path.endsWith('/delivery/route')) return route.fulfill({json:{active:false,orders:[],stops:[]}});
    if (path.endsWith('/jobs/mine')) return route.fulfill({json:[{orderId:'TEST',buyerName:'Fixture',items:[],
      deliveryAgentId:'R',status:'PICKED_UP',sellerName:'Test shop',placedAt:'2026-01-01T12:00:00'}]});
    return route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/rider-dispatch.html');
  const field = page.locator('input[maxlength="4"]');
  const verify = page.getByRole('button',{name:/Verify|Verifying|Verified/});
  await field.fill('123');
  await verify.click();
  await expect(page.locator('body')).toHaveAttribute('data-feedback',/error:.*4-digit/);
  expect(attempts).toBe(0);
  await field.fill('0123');
  if (width === 390) {
    await page.getByRole('button',{name:'Generate new app OTP'}).click();
    await expect(verify).toBeDisabled();
    await verify.evaluate((el:HTMLButtonElement) => el.click());
    expect(attempts).toBe(0);
    sent();
    await expect(verify).toBeEnabled();
  }
  await verify.evaluate((el:HTMLButtonElement) => { el.click(); el.click(); });
  await expect.poll(()=>attempts).toBeGreaterThan(0);
  await verify.press('Enter');
  await page.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve))));
  console.log('Pending verification requests',attempts);
  expect(attempts).toBe(1);
  await expect(verify).toBeDisabled();
  await expect(field).toBeDisabled();
  await expect(verify).toHaveAttribute('aria-busy','true');
  if (width === 390) await expect(page.getByRole('button',{name:/New OTP in/})).toBeDisabled();
  else await expect(page.getByRole('button',{name:'Generate new app OTP'})).toBeDisabled();
  release();
  const feedback = page.locator('body');
  await expect(feedback).toHaveAttribute('data-feedback','error:Rejected');
  await expect(field).toHaveValue('0123');
  for (const count of [2,3]) {
    await verify.click();
    await expect.poll(()=>attempts).toBe(count);
    await expect(verify).toBeEnabled();
    await expect(feedback).toHaveAttribute('data-feedback',/error:.*check/i);
  }
  await verify.click();
  await expect(feedback).toHaveAttribute('data-feedback','success:Delivery completed. Payout pending.');
  expect(attempts).toBe(4);
  await expect(verify).toBeDisabled();
  await expect(field).toHaveValue('');
});
