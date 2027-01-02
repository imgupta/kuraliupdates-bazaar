import { test, expect, type Page } from '@playwright/test';

const issue = {
  issueId: 'SAMPLE-001', orderId: 'DEMO-ORDER', status: 'OPEN', priority: 'HIGH',
  sellerId: 'DEMO-STORE', issueType: 'Delivery', description: 'Sample missing item',
  buyerEmail: 'synthetic.long.address.for.mobile.layout@example.test',
};
async function setup(page: Page, width: number) {
  await page.setViewportSize({width, height:844});
  await page.emulateMedia({reducedMotion:'reduce'});
  await page.route('**/api/**', route => {
    if (route.request().method() !== 'GET') return route.abort();
    const url = new URL(route.request().url());
    if (url.pathname.endsWith('order-issues')) {
      if (url.searchParams.get('status') === 'CLOSED') return route.fulfill({status:503,json:{}});
      return route.fulfill({json:[issue]});
    }
    return route.fulfill({json:url.pathname.endsWith('history') ? [] :
      {threshold:5, suspendedSellerCount:0, unresolvedComplaintCount:1}});
  });
  await page.goto('/e2e/local/fixtures/admin-complaints.html');
  await expect(page.getByText(/SAMPLE-001/)).toBeVisible();
}
for (const width of [320,390,1280]) {
  test('complaints at '+width,async ({page})=>{
    await setup(page,width);
    const refresh = page.getByRole('button',{name:'Refresh complaints'});
    const row = page.getByRole('article');
    const height = (await refresh.boundingBox())!.height;
    expect(height).toBeGreaterThanOrEqual(44);
    for (const action of await row.getByRole('button').all())
      expect((await action.boundingBox())!.height).toBeGreaterThanOrEqual(44);
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBe(width);
    await page.getByRole('combobox').selectOption('CLOSED');
    await expect(page.getByRole('alert')).toContainText('refresh');
    await expect(row).toHaveCount(0);
    await expect(page.getByRole('button',{name:'Resolve'})).toHaveCount(0);
    await expect(page.getByText('No complaints in this view.')).toHaveCount(0);
    await page.route(/order-issues.*status=CLOSED$/,route=>route.fulfill({json:[{...issue,status:'CLOSED'}]}));
    await refresh.press('Enter');
    await expect(row).toContainText('CLOSED');
    await expect(row.getByRole('button')).toHaveCount(0);
    await expect(page.getByRole('alert')).toHaveCount(0);
  });
}

test('local ID search restores keyboard focus without fetching',async ({page})=>{
  await setup(page,320);
  const requests:string[] = [];
  page.on('request', req=>{ if(req.url().includes('order-issues')) requests.push(req.url()); });
  const search = page.getByRole('searchbox');
  await search.fill('demo-store');
  await expect(page.getByRole('article')).toBeVisible();
  await search.fill('absent');
  await expect(page.getByRole('status')).toHaveText('No matching IDs.');
  await page.getByRole('button',{name:'Clear search'}).press('Enter');
  await expect(search).toBeFocused();
  await expect(page.getByRole('article')).toBeVisible();
  expect(requests).toEqual([]);
});

test('reject invalid or mismatched queues and distinguish empty results',async ({page})=>{
  await setup(page,390);
  for (const json of [{},[issue],[{...issue,status:'CLOSED',issueId:''}],[]]) {
    await page.route(/order-issues.*status=CLOSED$/,route=>route.fulfill({json}));
    if (!Array.isArray(json)) await page.getByRole('combobox').selectOption('CLOSED');
    else await page.getByRole('button',{name:'Refresh complaints'}).click();
    if (Array.isArray(json) && !json.length)
      await expect(page.getByRole('status')).toHaveText('No complaints in this view.');
    else await expect(page.getByRole('alert')).toBeVisible();
    await expect(page.getByRole('article')).toHaveCount(0);
  }
});

test('late open response cannot replace resolved complaints',async ({page})=>{
  await setup(page,390);
  let release!:()=>void;
  const gate = new Promise<void>(resolve=>{release=resolve;});
  const open = /order-issues.*status=OPEN$/;
  await page.route(open, async route=>{await gate; await route.fulfill({json:[issue]});});
  await page.route(/order-issues.*status=RESOLVED$/,route=>route.fulfill({json:[{...issue,status:'RESOLVED'}]}));
  const filter = page.getByRole('combobox');
  await Promise.all([page.waitForRequest(open),filter.selectOption('OPEN')]);
  await expect(page.getByRole('article')).toHaveCount(0);
  await filter.selectOption('RESOLVED');
  await expect(page.getByRole('article')).toContainText('RESOLVED');
  const done = page.waitForEvent('requestfinished',req=>open.test(req.url()));
  release();
  await done;
  await page.evaluate(()=>new Promise<void>(resolve=>requestAnimationFrame(()=>requestAnimationFrame(()=>resolve()))));
  await expect(page.getByRole('article')).toContainText('RESOLVED');
});

test('unconfirmed update locks actions until a fresh read',async ({page})=>{
  await setup(page,390);
  const resolve = page.getByRole('button',{name:'Resolve'});
  // The fixture aborts every non-GET request before it leaves Chromium.
  await resolve.click();
  await expect(page.getByRole('alert')).toContainText('Could not confirm');
  await expect(resolve).toBeDisabled();
  await expect(page.getByRole('button',{name:'Close',exact:true})).toBeDisabled();
  await page.getByRole('button',{name:'Refresh complaints'}).click();
  await expect(resolve).toBeEnabled();
  await expect(page.getByRole('alert')).toHaveCount(0);
});
