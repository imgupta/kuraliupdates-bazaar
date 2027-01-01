import { test, expect, type Page } from '@playwright/test';

const registration = 'Become a Daily Help professional';
const profile = {professionalId:'demo', fullName:'Sample provider', verified:false, currentLocality:'Demo'};
async function setup(page:Page,width:number,status:number,json:unknown, slots?: Parameters<Page['route']>[1]) {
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
  if (slots) await page.route('**/slots**',slots);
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

const windowRow = (date:string) => ({
  professionalId:'demo', slotId:'window1', slotDate:date, startTime:'09:00:00', endTime:'11:00:00', status:'AVAILABLE',
});
for (const width of [320,390,1280]) test('availability unavailable and retry '+width,async({page},info)=>{
  let reads=0;
  await setup(page,width,200,{...profile,verified:true},route=>{
    reads++;
    return route.fulfill(reads===1?{status:503,json:{}}:reads===2?{json:[windowRow('1999-01-01')]}:{json:[]});
  });
  const add=page.getByRole('button',{name:'Add Availability Window'});
  await add.scrollIntoViewIfNeeded();
  await expect.poll(()=>reads).toBe(1);
  await page.screenshot({path:info.outputPath('availability.png')});
  const retry=page.getByRole('button',{name:'Retry availability'});
  await expect(retry).toBeVisible({timeout:2000});
  await expect(add).toBeDisabled();
  await expect(page.getByText('No slots added for this date.')).toHaveCount(0);
  expect((await retry.boundingBox())!.height).toBeGreaterThanOrEqual(44);
  await retry.press('Enter');
  await expect.poll(()=>reads).toBe(2);
  await expect(retry).toBeVisible();
  await expect(page.getByRole('button',{name:'Remove'})).toHaveCount(0);
  await retry.click();
  await expect(page.getByText('No slots added for this date.')).toBeVisible();
  await expect(add).toBeEnabled();
  expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBe(width);
});

test('availability date change hides stale removal immediately',async({page})=>{
  let release!:()=>void;
  const gate=new Promise<void>(resolve=>{release=resolve;});
  await setup(page,390,200,{...profile,verified:true},async route=>{
    const date=new URL(route.request().url()).searchParams.get('date')!;
    if(date==='2099-01-01') await gate;
    await route.fulfill({json:date==='2099-01-01'?[]:[windowRow(date)]});
  });
  const remove=page.getByRole('button',{name:'Remove'});
  await expect(remove).toBeVisible();
  await page.locator('input[type=date]').fill('2099-01-01');
  try {
    await expect(remove).toHaveCount(0,{timeout:1500});
    await expect(page.getByRole('button',{name:'Add Availability Window'})).toBeDisabled();
  } finally { release(); }
  await expect(page.getByText('No slots added for this date.')).toBeVisible();
});

for (const method of ['POST','DELETE']) test('availability single '+method+' and read-back after lost response',async({page})=>{
  let writes=0,reads=0;
  let release!:()=>void;
  const gate=new Promise<void>(resolve=>{release=resolve;});
  await setup(page,390,200,{...profile,verified:true},async route=>{
    const req=route.request();
    expect(req.headers().authorization).toBeUndefined();
    if(req.method()==='GET'){
      reads++;
      const date=new URL(req.url()).searchParams.get('date')!;
      const exists=method==='POST'?writes>0:writes===0;
      return route.fulfill({json:exists?[windowRow(date)]:[]});
    }
    writes++;
    expect(req.method()).toBe(method);
    expect(req.headers()['x-ku-csrf']).toBe('fixture');
    await gate;
    await route.abort();
  });
  await page.route('**/auth/csrf',route=>route.fulfill({status:204,headers:{
    'Set-Cookie':'__Host-ku_csrf=fixture; Path=/; Secure; SameSite=Lax',
  }}));
  const add=page.getByRole('button',{name:'Add Availability Window'});
  const remove=page.getByRole('button',{name:'Remove'});
  const action=method==='POST'?add:remove;
  await expect(action).toBeEnabled();
  expect((await action.boundingBox())!.height).toBeGreaterThanOrEqual(44);
  await action.evaluate((el:HTMLButtonElement)=>{el.click();el.click();});
  try {
    await expect.poll(()=>writes).toBe(1);
    await expect(page.locator('input[type=date]')).toBeDisabled();
    await expect(add).toBeDisabled();
  } finally { release(); }
  await expect(add).toBeEnabled();
  await expect(remove).toHaveCount(method==='POST'?1:0);
  expect(reads).toBe(2);
  expect(writes).toBe(1);
});
