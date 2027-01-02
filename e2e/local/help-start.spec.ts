import {test, expect} from '@playwright/test';

test.use({hasTouch:true});

for (const [width, scenario] of [
  [320,'invalid'], [390,'lag'], [390,'stale timestamp'], [1280,'keyboard'], [390,'lost'], [390,'wrong owner'], [390,'missing timestamp'],
] as const) test('start service '+scenario, async ({page}, info) => {
  await page.setViewportSize({width,height:844});
  const ready = {id:'demo-job', professionalId:'demo', status:'READY_TO_START', serviceName:'Cleaning',
    scheduledStart:'2031-01-10T12:00:00', requestedHours:1, estimatedTotal:120, buyerName:'Sample', address:'Example'};
  const started = {...ready,status:'IN_PROGRESS',serviceStartedAt:new Date(Date.now()-65000).toISOString()};
  let release!:()=>void;
  const gate = new Promise<void>(resolve=>{release=resolve;});
  let writes=0, reads=0;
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
      expect(path).toMatch(/\/bookings\/demo-job\/start$/);
      expect(req.method()).toBe('POST');
      expect(req.headers()['x-ku-csrf']).toBe('fixture');
      expect(req.postDataJSON()).toEqual({otp:'0000',professionalId:'demo'});
      await gate;
      if(scenario==='lost') return route.abort();
      if(scenario==='invalid') return route.fulfill({status:400,json:{}});
      if(scenario==='wrong owner') return route.fulfill({json:{...started,professionalId:'other'}});
      if(scenario==='missing timestamp') return route.fulfill({json:{...started,serviceStartedAt:null}});
      return route.fulfill({json:started});
    }
    if(path.includes('/by-phone/')) return route.fulfill({json:{professionalId:'demo',fullName:'Provider',status:'AVAILABLE',verified:true}});
    if(path.endsWith('/earnings')) return route.fulfill({json:{today:0,lifetime:0,completedBookings:0}});
    if(path.endsWith('/jobs')){
      reads++;
      if(writes && scenario==='stale timestamp') return route.fulfill({json:[{...started,serviceStartedAt:null}]});
      return route.fulfill({json:[writes && ['lost','keyboard'].includes(scenario)?started:ready]});
    }
    return route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/help-profile.html');
  const button=page.getByRole('button',{name:'Start Timer'});
  const input=page.getByPlaceholder('4-digit OTP');
  const timer=page.getByText('Service Timer',{exact:true});
  await input.fill('0000');
  try {
    if(scenario==='invalid') await button.dblclick();
    else if(scenario==='lag') await button.tap();
    else await button.press('Enter');
    await expect.poll(()=>writes).toBeGreaterThan(0);
    await page.screenshot({path:info.outputPath('pending.png'),fullPage:true});
    console.log(scenario,'pending writes',writes);
    expect(writes).toBe(1);
    await expect(input).toBeDisabled();
    await expect(button).toBeDisabled();
    await expect(page.getByText('Checking service start…')).toBeVisible();
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  } finally { release(); }
  if(['lag','keyboard','lost','stale timestamp'].includes(scenario)){
    await expect(timer).toBeVisible({timeout:2000});
    await expect(input).toHaveCount(0);
    await expect(page.getByRole('button',{name:/Verify OTP & Complete/})).toBeEnabled();
    await expect(page.getByText(/^01:[0-5][0-9]$/)).toBeVisible();
  } else {
    await expect(input).toBeEnabled();
    await expect(timer).toHaveCount(0);
  }
  await expect.poll(()=>reads,{timeout:2000}).toBeGreaterThan(1);
  await expect.poll(()=>page.evaluate(()=>Reflect.get(window,'lastToast'))).toBe(['keyboard','lag','stale timestamp'].includes(scenario)?'success':'error');
  expect(writes).toBe(1);
  await page.screenshot({path:info.outputPath('result.png'),fullPage:true});
});

for (const first of ['start','complete'] as const) test('overlapping bookings resolve '+first+' first', async ({page},info) => {
  await page.setViewportSize({width:390,height:844});
  const a = {id:'job-a',professionalId:'demo',status:'READY_TO_START',serviceName:'Cleaning',
    scheduledStart:'2031-01-10T12:00:00',requestedHours:1,estimatedTotal:120,buyerName:'Sample',address:'Example'};
  const running = {...a,status:'IN_PROGRESS',serviceStartedAt:new Date(Date.now()-65000).toISOString()};
  const b = {...running,id:'job-b',serviceName:'Cooking'};
  let started=false, finished=false;
  const calls = {start:0,complete:0};
  const release = {} as Record<keyof typeof calls,()=>void>;
  const gates = {
    start:new Promise<void>(resolve=>{release.start=resolve;}),
    complete:new Promise<void>(resolve=>{release.complete=resolve;}),
  };
  await page.route('**/src/context/AppContext.tsx*',route=>route.fulfill({
    contentType:'application/javascript',body:"export const useApp=()=>({user:{phone:'0000000000'},showToast:()=>{}})",
  }));
  await page.route('**/api/**',async route=>{
    const req=route.request();
    const path=new URL(req.url()).pathname;
    if(path.endsWith('/auth/csrf')) return route.fulfill({status:204,headers:{
      'Set-Cookie':'__Host-ku_csrf=fixture; Path=/; Secure; SameSite=Lax',
    }});
    if(req.method()!=='GET'){
      expect(req.method()).toBe('POST');
      expect(req.headers()['x-ku-csrf']).toBe('fixture');
      if(path.endsWith('/job-a/start')){
        calls.start++;
        await gates.start;
        started=true;
        return route.fulfill({json:running});
      }
      expect(path).toMatch(/\/job-b\/complete$/);
      if(++calls.complete===1){
        await gates.complete;
        return route.fulfill({status:400,json:{}});
      }
      finished=true;
      return route.fulfill({json:{...b,status:'COMPLETED'}});
    }
    if(path.includes('/by-phone/')) return route.fulfill({json:{professionalId:'demo',fullName:'Provider',status:'AVAILABLE',verified:true}});
    if(path.endsWith('/earnings')) return route.fulfill({json:{today:0,lifetime:0,completedBookings:0}});
    if(path.endsWith('/jobs')) return route.fulfill({json:[started?running:a,finished?{...b,status:'COMPLETED'}:b]});
    return route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/help-profile.html');
  const card=(id:string)=>page.locator('article').filter({hasText:id});
  const verify=(id:string)=>card(id).getByRole('button',{name:/Verify OTP & Complete/});
  const start=card(a.id).getByRole('button',{name:'Start Timer'});
  await card(a.id).getByPlaceholder('4-digit OTP').fill('0000');
  await card(b.id).getByPlaceholder('4-digit end OTP').fill('0000');
  await start.tap();
  await verify(b.id).press('Enter');
  await expect.poll(()=>({...calls})).toEqual({start:1,complete:1});
  await expect(start).toBeDisabled();
  await expect(verify(b.id)).toBeDisabled();
  release[first]();
  if(first==='start'){
    await expect(card(a.id).getByText('Service Timer')).toBeVisible();
    await expect(verify(b.id)).toBeDisabled();
  } else {
    await expect(verify(b.id)).toBeEnabled();
    await expect(start).toBeDisabled();
  }
  release[first==='start'?'complete':'start']();
  await expect(page.getByText('Service Timer',{exact:true})).toHaveCount(2);
  await expect(verify(a.id)).toBeEnabled({timeout:2000});
  await expect(verify(b.id)).toBeEnabled({timeout:2000});
  expect(calls).toEqual({start:1,complete:1});
  await page.screenshot({path:info.outputPath('recovered.png'),fullPage:true});
  await card(b.id).getByPlaceholder('4-digit end OTP').fill('1111');
  await verify(b.id).tap();
  await expect(card(b.id)).toHaveCount(0);
  await expect(verify(a.id)).toBeEnabled();
  expect(calls).toEqual({start:1,complete:2});
});
