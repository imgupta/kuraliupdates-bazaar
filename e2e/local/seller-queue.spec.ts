import { test, expect } from '@playwright/test';

const fixture = '/e2e/local/fixtures/seller-queue.html';

test.beforeEach(async ({page}) => {
  await page.route('**/api/**', route => route.request().method() === 'GET'
    ? route.fulfill({json:{orderCharges:[]}}) : route.abort());
});

for (const width of [320, 390, 1280]) {
  test(`pickup and history filters at ${width}px`, async ({page}) => {
    await page.setViewportSize({width, height:844});
    await page.emulateMedia({reducedMotion:'reduce'});
    await page.goto(fixture);
    const pickup = page.getByRole('button',{name:/Ready for pickup/});
    const review = page.getByRole('button',{name:/Review order/}).first();
    await expect(pickup).toHaveAccessibleName(/Ready for pickup 1 /);
    await expect(page.getByRole('button',{name:/Preparing 2/})).toBeVisible();
    await expect(review).toHaveAccessibleName('Review order DEMO-1');
    expect((await review.boundingBox())!.height).toBeGreaterThanOrEqual(44);
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(width);
    await pickup.focus();
    await pickup.press('Enter');
    const filter = page.getByRole('combobox',{name:'Filter by status'});
    const search = page.getByRole('searchbox');
    await expect(filter).toHaveValue('READY_FOR_PICKUP');
    await expect(search).toHaveValue('');
    const results = page.getByRole('status').filter({hasText:/order/i}).first();
    await expect(results).toHaveText('1 order found');
    for (const status of ['DELIVERED','CANCELLED']) {
      await filter.selectOption(status);
      await expect(page.getByText('No orders match these filters.')).toHaveCount(0);
      await expect(page.getByText(status === 'DELIVERED' ? '#DEMO-3' : '#DEMO-4')).toBeVisible();
    }
    await search.fill('missing');
    await expect(results).toHaveText('No orders match these filters.');
    await page.getByRole('button',{name:'Clear filters'}).click();
    await expect(search).toBeFocused();
    await expect(filter).toHaveValue('ALL');
    await expect(results).toHaveText('6 orders total');
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(width);
  });
}

test.describe('seller touch shortcuts', () => {
  test.use({hasTouch:true,viewport:{width:390,height:844}});
  for (const [label,status,query] of [
    ['Needs acceptance','PLACED',''], ['Preparing','ACCEPTED_BY_SELLER',''],
    ['Review order DEMO-1','ALL','DEMO-1'], ['All orders','ALL',''],
  ]) {
    test(label, async ({page}) => {
      await page.goto(fixture);
      await page.getByRole('button',{name:new RegExp('^'+label)}).tap();
      await expect(page.getByRole('searchbox')).toHaveValue(query);
      await expect(page.getByRole('combobox',{name:'Filter by status'})).toHaveValue(status);
    });
  }
});
