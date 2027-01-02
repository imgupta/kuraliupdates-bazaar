import { expect, test } from '@playwright/test';

for (const balance of [null, 0, 123.45]) {
  test('route cards never manufacture payout, earnings=' + balance, async ({page}) => {
    await page.setViewportSize({width:390,height:844});
    await page.route('**/src/context/AppContext.tsx*', route => route.fulfill({
      contentType:'application/javascript',
      body:`export const useApp = () => ({orders:[{id:'STALE',deliveryAgentId:'R',status:'picked_up'}],
        showToast:()=>{}, syncWithBackend:async()=>{}});`,
    }));
    let claims = 0;
    const combined = ['A','B'].map(orderId=>({orderId,checkoutGroupId:'GROUP',sellerName:'Store '+orderId,distanceKm:null}));
    await page.route('**/api/**', route => {
      const path = new URL(route.request().url()).pathname;
      if (route.request().method() === 'POST' && path.endsWith('/jobs/checkout/GROUP/claim')) {
        claims++;
        return route.fulfill({json:{success:true}});
      }
      if (route.request().method() !== 'GET') return route.abort();
      if (path.endsWith('/delivery/me')) return route.fulfill({json:{agentId:'R',fullName:'Fixture',status:'ACTIVE',
        availableForJobs:true,todayEarnings:balance,totalEarnings:balance}});
      if (path.endsWith('/delivery/route')) return route.fulfill({json:{active:true,route:{routeId:'route',totalDistanceKm:7},orders:[],stops:[]}});
      if (path.endsWith('/jobs/mine')) return route.fulfill({json:claims ? combined.map(job=>({
        ...job, buyerName:'Fixture',items:[],deliveryAgentId:'R',status:'ASSIGNED_TO_DELIVERY',
      })) : ['ACTIVE','CANCELLED'].map(orderId=>({
        orderId,status:orderId==='ACTIVE'?'PICKED_UP':'CANCELLED',buyerName:'Fixture',deliveryAgentId:'R',items:[],sellerName:'Store',
      }))});
      if (path.endsWith('/jobs/available')) return route.fulfill({json:claims ? [] : combined.map(job=>({
        ...job,status:'READY_FOR_PICKUP',
      }))});
      return route.fulfill({json:[]});
    });
    await page.goto('/e2e/local/fixtures/rider-dispatch.html');
    const claim = page.getByRole('button',{name:/Add to active route/});
    await expect(claim).toBeVisible();
    console.log('Displayed amounts', (await page.locator('body').innerText()).match(/₹[\d.,]+/g));
    await expect(claim).toHaveText('Add to active route · 2 pickups');
    await expect(page.getByText('Payout estimate unavailable',{exact:false})).toHaveCount(2);
    await expect(page.getByText('7 km',{exact:true})).toBeVisible();
    await expect(page.getByRole('button',{name:'Verify OTP'})).toHaveCount(1);
    await expect(page.getByText(/#STALE|#CANCELLED/)).toHaveCount(0);
    const amounts = (await page.locator('body').innerText()).match(/₹[\d.,]+/g) || [];
    expect(amounts).toEqual(balance === null ? [] : ['₹'+balance, '₹'+balance]);
    await claim.click();
    await expect(page.getByRole('button',{name:'Mark collected'})).toHaveCount(2);
    await expect(page.getByRole('button',{name:'Verify OTP'})).toBeDisabled();
    expect(claims).toBe(1);
  });
}
