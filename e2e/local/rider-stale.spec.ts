import {test,expect} from '@playwright/test';

test('malformed reads keep assignments and route visible until confirmed empty', async ({page}) => {
  await page.clock.install();
  await page.setViewportSize({width:390,height:844});
  await page.route('**/src/context/AppContext.tsx*', r => r.fulfill({contentType:'application/javascript',
    body:'export const useApp=()=>({orders:[],showToast:()=>{},syncWithBackend:async()=>{}});'}));
  let state = 'initial';
  await page.route('**/api/**', route => {
    const path = new URL(route.request().url()).pathname;
    if (route.request().method() !== 'GET') return route.abort();
    if (path.endsWith('/delivery/me')) return route.fulfill({json:{agentId:'R',fullName:'Fixture',status:'ACTIVE',availableForJobs:true}});
    if (path.endsWith('/jobs/available')) return route.fulfill({json:[{orderId:'B',status:'READY_FOR_PICKUP',sellerName:'Store'}]});
    if (path.endsWith('/jobs/mine')) {
      if (state === 'bad') return route.fulfill({json:{}});
      if (state === 'offline') return route.fulfill({status:503,json:{}});
      return route.fulfill({json:state === 'empty' ? [] : [{orderId:'A',status:'PICKED_UP',buyerName:'Fixture',items:[],deliveryAgentId:'R'}]});
    }
    if (path.endsWith('/delivery/route')) {
      if (state === 'bad') return route.fulfill({body:'null',contentType:'application/json'});
      if (state === 'offline') return route.fulfill({status:503,json:{}});
      return route.fulfill({json:state === 'empty' ? {active:false,orders:[],stops:[]} :
        {active:true,route:{routeId:'ROUTE',totalDistanceKm:8},orders:[],stops:[]}});
    }
    return route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/rider-dispatch.html');
  const verify=page.getByRole('button',{name:'Verify OTP'});
  const claim=page.getByRole('button',{name:/Add to active route|Claim ·/});
  const retry=page.getByRole('button',{name:'Retry dispatch'});
  await expect(verify).toBeEnabled();
  await expect(claim).toBeEnabled();
  state='bad';
  await page.clock.fastForward(10001);
  for (const next of ['offline','recovered']) {
    await expect(page.getByText('Could not refresh assigned jobs, active route.')).toBeVisible();
    await expect(page.getByText('8 km',{exact:true})).toBeVisible();
    await expect(verify).toBeDisabled();
    await expect(claim).toBeDisabled();
    state=next;
    const response = page.waitForResponse(r => r.url().endsWith('/delivery/jobs/mine'));
    await retry.click();
    expect((await response).status()).toBe(next === 'offline' ? 503 : 200);
    if (next === 'offline') await expect(retry).toBeEnabled();
  }
  await expect(verify).toBeEnabled();
  await expect(claim).toBeEnabled();
  await expect(retry).toHaveCount(0);
  state='empty';
  await page.clock.fastForward(10001);
  await expect(verify).toHaveCount(0);
  await expect(claim).toHaveText(/Claim ·/);
  await expect(claim).toBeEnabled();
  await expect(retry).toHaveCount(0);
});

test('claim with unreadable assignment stays stale until confirmed by retry', async ({page}) => {
  await page.route('**/src/context/AppContext.tsx*', r => r.fulfill({contentType:'application/javascript',
    body:'export const useApp=()=>({orders:[],showToast:()=>{},claimDeliveryJob:async()=>{},syncWithBackend:async()=>{}});'}));
  let reads=0;
  await page.route('**/api/**', r => {
    const path=new URL(r.request().url()).pathname;
    if (r.request().method() !== 'GET') return r.abort();
    if (path.endsWith('/delivery/me')) return r.fulfill({json:{agentId:'R',status:'ACTIVE'}});
    if (path.endsWith('/jobs/available')) return r.fulfill({json:reads>1 ? [] : [{orderId:'B',status:'READY_FOR_PICKUP'}]});
    if (path.endsWith('/delivery/route')) return r.fulfill({json:{active:false,orders:[],stops:[]}});
    if (path.endsWith('/jobs/mine')) {
      reads++;
      if (reads===2) return r.fulfill({contentType:'application/json',body:'{'});
      return r.fulfill({json:reads===1 ? [] : [{orderId:'B',status:'ASSIGNED_TO_DELIVERY',buyerName:'Fixture',items:[],deliveryAgentId:'R'}]});
    }
    return r.abort();
  });
  await page.goto('/e2e/local/fixtures/rider-dispatch.html');
  await page.getByRole('button',{name:/Claim ·/}).click();
  const retry=page.getByRole('button',{name:'Retry dispatch'});
  await expect(retry).toBeVisible();
  await retry.click();
  await expect(retry).toHaveCount(0);
  await expect(page.getByRole('button',{name:'Mark collected'})).toBeEnabled();
});
