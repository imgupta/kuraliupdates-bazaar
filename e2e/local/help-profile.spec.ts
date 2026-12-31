import { test, expect, type Page } from '@playwright/test';

const registration = 'Become a Daily Help professional';
const profile = {professionalId:'demo', fullName:'Sample provider', verified:false, currentLocality:'Demo'};
async function setup(page:Page,width:number,status:number,json:unknown) {
  await page.setViewportSize({width,height:844});
  await page.emulateMedia({reducedMotion:'reduce'});
  await page.route('**/src/context/AppContext.tsx*',route=>route.fulfill({
    contentType:'application/javascript',
    body:"export const useApp = () => ({user:{phone:'0000000000'},showToast:()=>{}});",
  }));
  await page.route('**/api/**',route=>{
    if (route.request().method() !== 'GET') return route.abort();
    return route.request().url().includes('/by-phone/') ? route.fulfill({status,json}) : route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/help-profile.html');
}
for (const width of [320,390,1280]) {
  test('profile failure at '+width,async ({page})=>{
    await setup(page,width,503,{});
    await expect(page.getByRole('alert')).toContainText('Could not verify');
    await expect(page.getByText(registration)).toHaveCount(0);
    const retry = page.getByRole('button',{name:'Try again'});
    expect((await retry.boundingBox())!.height).toBeGreaterThanOrEqual(44);
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBe(width);
    await page.route('**/by-phone/*',route=>route.fulfill({json:profile}));
    await retry.press('Enter');
    await expect(page.getByText('Application submitted')).toBeVisible();
    await expect(page.getByRole('alert')).toHaveCount(0);
  });
}

test('confirmed missing profile permits registration',async ({page})=>{
  await setup(page,390,404,{code:'NOT_FOUND',message:'Daily Help professional profile not found'});
  await expect(page.getByText(registration)).toBeVisible();
});

for (const status of [401,403,404,200]) {
  test('unknown profile response '+status+' cannot open registration',async ({page})=>{
    await setup(page,320,status,{});
    await expect(page.getByRole('alert')).toBeVisible();
    await expect(page.getByText(registration)).toHaveCount(0);
  });
}

test('provider polling failure recovers without registration',async ({page})=>{
  await page.clock.install();
  await setup(page,390,200,profile);
  await expect(page.getByText('Application submitted')).toBeVisible();
  await page.route('**/by-phone/*',route=>route.abort(),{times:1});
  await page.clock.fastForward(10100);
  await expect(page.getByRole('alert')).toBeVisible();
  await expect(page.getByText(registration)).toHaveCount(0);
  await page.clock.fastForward(10100);
  await expect(page.getByText('Application submitted')).toBeVisible();
});
