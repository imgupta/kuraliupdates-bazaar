import { test, expect, type Page } from '@playwright/test';

async function dashboard(page: Page, width: number, scenario = 'failure') {
  let requests = 0;
  await page.setViewportSize({width, height:844});
  await page.emulateMedia({reducedMotion:'reduce'});
  await page.route('**/src/context/AppContext.tsx*', route => route.fulfill({
    contentType: 'application/javascript',
    body: 'export const useApp = () => ({orders:[], showToast:()=>{}, syncWithBackend:async()=>{}});',
  }));
  await page.route('**/api/**', route => {
    const path = new URL(route.request().url()).pathname;
    if (route.request().method() !== 'GET') return route.abort();
    if (path.endsWith('/delivery/me')) return route.fulfill({json:{agentId:'TEST', fullName:'Demo rider', status:'ACTIVE', availableForJobs:scenario !== 'paused'}});
    if (path.endsWith('/delivery/route')) return route.fulfill({json:{active:false, orders:[], stops:[]}});
    if (path.endsWith('/jobs/mine') && scenario === 'partial') return route.fulfill({status:503,json:{}});
    if (path.endsWith('/jobs/available')) {
      requests++;
      if (scenario === 'failure' && requests === 1) return route.fulfill({status:503,json:{}});
      if (scenario === 'invalid') return route.fulfill({json:{}});
      if (scenario === 'partial') return route.fulfill({json:[{
        orderId:'DEMO', status:'READY_FOR_PICKUP', sellerName:'Demo Shop', sellerAddress:'Sample street',
        deliveryLocality:'Test area', distanceKm:2, placedAt:'2026-01-01T12:00:00',
      }]});
    }
    return route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/rider-dispatch.html');
  return () => requests;
}
for (const width of [320,390,1280]) {
  test('dispatch at '+width, async ({page}) => {
    const requests = await dashboard(page, width);
    const availability = page.getByRole('button',{name:'Go Offline'});
    await expect(availability).toBeVisible();
    const retry = page.getByRole('button',{name:'Retry dispatch'});
    await expect(retry).toBeEnabled();
    await expect(page.getByRole('status').filter({hasText:'Could not refresh available pickups'})).toBeVisible();
    const empty = page.getByText(/No new orders waiting/);
    await expect(empty).toHaveCount(0);
    for (const button of [availability,retry]) {
      expect((await button.boundingBox())!.height).toBeGreaterThanOrEqual(48);
    }
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(width);
    await retry.press('Enter');
    await expect(empty).toBeVisible();
    await expect(retry).toHaveCount(0);
    expect(requests()).toBe(2);
  });
}

test('malformed successful pickup response is not an empty queue', async ({page}) => {
  await dashboard(page,320,'invalid');
  await expect(page.getByText('Pickup availability is unconfirmed.')).toBeVisible();
});

test('rider availability is separate from a failed connection', async ({page}) => {
  await dashboard(page,390,'paused');
  await expect(page.getByText(/Pickups paused/)).toBeVisible();
  await expect(page.getByRole('button',{name:'Go Online'})).toBeEnabled();
  await expect(page.getByRole('button',{name:'Retry dispatch'})).toHaveCount(0);
});

test('an assigned jobs failure leaves verified pickup cards visible', async ({page}) => {
  await dashboard(page,320,'partial');
  await expect(page.getByText('Could not refresh assigned jobs.')).toBeVisible();
  const claim = page.getByRole('button',{name:/Claim ·/});
  await expect(claim).toBeEnabled();
  expect((await claim.boundingBox())!.height).toBeGreaterThanOrEqual(48);
});

test('going online and refreshing pickups have independent outcomes', async ({page}) => {
  await dashboard(page, 390, 'paused');
  const online = page.getByRole('button', {name:'Go Online'});
  await expect(online).toBeEnabled();
  let updates = 0;
  await page.route('**/delivery/me/availability', route => {
    expect(route.request().method()).toBe('PUT');
    expect(route.request().postDataJSON()).toEqual({available:true});
    updates++;
    return route.fulfill({json:{agentId:'TEST', status:'ACTIVE', availableForJobs:true}});
  });
  await page.route('**/delivery/jobs/available', route => route.fulfill({status:503, json:{}}));
  await online.click();
  await expect(page.getByRole('button', {name:'Go Offline'})).toBeVisible();
  await expect(page.getByText('Pickup availability is unconfirmed.')).toBeVisible();
  await expect(page.getByRole('button', {name:'Retry dispatch'})).toBeEnabled();
  expect(updates).toBe(1);
});
