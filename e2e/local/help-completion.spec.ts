import {test,expect} from '@playwright/test';

for(const [width,outcome] of [
  [320,'success'],[390,'success'],[1280,'success'],[390,'lost'],[390,'denied'],[390,'mismatch'],[390,'override'],
] as const) test('provider completion '+outcome+' '+width,async({page},info)=>{
  await page.setViewportSize({width,height:844});
  await page.emulateMedia({reducedMotion:'reduce'});
  const job={id:'test-job',professionalId:'demo',status:'IN_PROGRESS',serviceName:'Cleaning',buyerName:'Sample',
    address:'Test lane',scheduledStart:'2031-01-10T12:00:00',serviceStartedAt:new Date(Date.now()-30000).toISOString(),
    requestedHours:1,estimatedTotal:120};
  const completed={...job,status:'COMPLETED'};
  let release!:()=>void;
  const gate=new Promise<void>(resolve=>{release=resolve;});
  let writes=0,reads=0;
  await page.route('**/src/context/AppContext.tsx*',route=>route.fulfill({
    contentType:'application/javascript',body:"export const useApp=()=>({user:{phone:'0000000000'},showToast:(m,t)=>window.lastToast=t})",
  }));
  await page.route('**/api/**',async route=>{
    const req=route.request();
    const path=new URL(req.url()).pathname;
    expect(req.headers().authorization).toBeUndefined();
    if(path.endsWith('/auth/csrf')) return route.fulfill({status:204,headers:{
      'Set-Cookie':'__Host-ku_csrf=fixture; Path=/; Secure; SameSite=Lax',
    }});
    if(req.method()!=='GET'){
      writes++;
      expect(path).toMatch(/\/bookings\/test-job\/complete$/);
      expect(req.method()).toBe('POST');
      expect(req.headers()['x-ku-csrf']).toBe('fixture');
      expect(Object.keys(req.postDataJSON()).sort()).toEqual(outcome==='override'?['overrideReason','professionalId']:['otp','professionalId']);
      await gate;
      if(outcome==='lost') return route.abort();
      if(outcome==='denied') return route.fulfill({status:403,json:{}});
      if(outcome==='mismatch') return route.fulfill({json:{...completed,id:'other'}});
      return route.fulfill({json:completed});
    }
    if(path.includes('/by-phone/')) return route.fulfill({json:{professionalId:'demo',fullName:'Provider',status:'AVAILABLE',verified:true}});
    if(path.endsWith('/earnings')) return route.fulfill({json:{today:0,lifetime:0,completedBookings:0}});
    if(path.endsWith('/jobs')){
      reads++;
      // The immediate read can lag behind a successful completion response.
      return route.fulfill({json:[writes && outcome==='lost'?completed:job]});
    }
    return route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/help-profile.html');
  const timer=page.getByText('Service Timer',{exact:true});
  const button=page.getByRole('button',{name:/Verify OTP & Complete/});
  const override=page.getByRole('button',{name:/Complete with reasoned override/});
  await expect(timer).toBeVisible();
  await page.getByPlaceholder('4-digit end OTP').fill('0000');
  await page.locator('summary').click();
  await page.getByRole('textbox',{name:/reason for override/i}).fill('Synthetic test reason');
  const action=outcome==='override'?override:button;
  await action.scrollIntoViewIfNeeded();
  console.log(width,outcome,'target', (await action.boundingBox())!.height);
  try {
    if(outcome==='success' && width===320) await action.press('Enter');
    else await action.evaluate((element:HTMLButtonElement)=>{element.click();element.click();});
    await expect.poll(()=>writes).toBeGreaterThan(0);
    await page.screenshot({path:info.outputPath('pending.png'),fullPage:true});
    await expect(button).toBeDisabled();
    await expect(override).toBeDisabled();
    await expect(page.getByText('Checking completion…')).toBeVisible();
    expect((await action.boundingBox())!.height).toBeGreaterThanOrEqual(44);
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  } finally { release(); }
  if(outcome==='denied'||outcome==='mismatch'){
    await expect.poll(()=>reads,{timeout:2000}).toBeGreaterThan(1);
    await expect(timer).toBeVisible();
    await expect(button).toBeEnabled();
    expect(await page.evaluate(()=>Reflect.get(window,'lastToast'))).toBe('error');
  }else{
    await expect(timer).toHaveCount(0,{timeout:2000});
    await expect.poll(()=>reads).toBeGreaterThan(1);
    await expect(page.getByRole('button',{name:'Refresh',exact:true})).toBeEnabled();
    await page.getByRole('button',{name:'Refresh',exact:true}).click();
    await expect.poll(()=>reads).toBeGreaterThan(2);
    await expect(page.getByRole('button',{name:'Refresh',exact:true})).toBeEnabled();
    await expect(timer).toHaveCount(0);
    await expect(page.getByText('Completed',{exact:true})).toHaveCount(2);
  }
  expect(writes).toBe(1);
  await page.screenshot({path:info.outputPath('result.png'),fullPage:true});
});
