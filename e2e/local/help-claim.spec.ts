import {test,expect} from '@playwright/test';

test.use({hasTouch:true});
for(const [width,action,outcome] of [
  [320,'claim','double'],[390,'claim','lag'],[1280,'claim','wrong'],
  [390,'claim','lost'],[320,'claim','conflict'],[320,'depart','double'],
  [390,'depart','lag'],[1280,'depart','wrong'],[390,'ready','lost'],
  [320,'ready','lag'],[1280,'ready','denied'],[390,'ready','cancelled'],
] as const) test(action+' '+outcome,async({page},info)=>{
  await page.setViewportSize({width,height:844});
  const claim=action==='claim';
  const status=claim?'PROFESSIONAL_ASSIGNED':action==='depart'?'ARRIVING':'READY_TO_START';
  const assigned={id:'demo-job',professionalId:'demo',status,serviceName:'Cleaning',locality:'Market',
    buyerName:'Example buyer',address:'Test lane',scheduledStart:'2031-01-10T12:00:00',requestedHours:1,estimatedTotal:120};
  const previous={...assigned,status:action==='depart'?'PROFESSIONAL_ASSIGNED':'ARRIVING'};
  const preview={...assigned,status:'SEARCHING',professionalId:null};
  let release!:()=>void;
  const gate=new Promise<void>(resolve=>{release=resolve;});
  let writes=0,reads=0,done=false;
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
      expect(req.method()).toBe('POST');
      expect(req.headers()['x-ku-csrf']).toBe('fixture');
      expect(path.endsWith(claim?'/professionals/demo/jobs/demo-job/accept':'/bookings/demo-job/status')).toBe(true);
      if(!claim) expect(req.postDataJSON()).toEqual({professionalId:'demo',status});
      await gate;
      done=true;
      if(outcome==='cancelled') return route.fulfill({status:409,json:{}});
      if(outcome==='lost') return route.abort();
      if(outcome==='wrong') return route.fulfill({json:{...assigned,professionalId:'other'}});
      if(outcome==='conflict'||outcome==='denied') return route.fulfill({status:claim?409:403,json:{}});
      return route.fulfill({json:assigned});
    }
    if(path.includes('/by-phone/')) return route.fulfill({json:{professionalId:'demo',fullName:'Provider',status:'AVAILABLE',verified:true}});
    if(path.endsWith('/earnings')) return route.fulfill({json:{today:0,lifetime:0,completedBookings:0}});
    if(path.endsWith('/jobs/available')) return route.fulfill({json:claim&&(!done||outcome!=='conflict')?[preview]:[]});
    if(path.endsWith('/jobs')){
      reads++;
      if(done && outcome==='cancelled' && reads===2) return route.fulfill({json:[{...previous,status:'CANCELLED_BY_BUYER'}]});
      const updated=done&&(['lost','double'].includes(outcome)||(claim&&outcome==='lag'&&reads>=3));
      return route.fulfill({json:updated?[assigned]:claim?[]:[previous]});
    }
    return route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/help-profile.html');
  const button=(name:string)=>page.getByRole('button',{name,exact:true});
  const control=button(claim?'Accept Job':action==='depart'?"I'm on the way":"I've arrived");
  const pending=button(claim?'Accepting…':'Saving…');
  try{
    if(outcome==='double') await control.dblclick();
    else if(width===1280) await control.press('Enter');
    else await control.tap();
    await expect.poll(()=>writes).toBeGreaterThan(0);
    expect(writes).toBe(1);
    await expect(pending).toBeDisabled();
    await expect(pending).toHaveAttribute('aria-busy','true');
    expect((await pending.boundingBox())!.height).toBeGreaterThanOrEqual(44);
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  } finally {release();}
  const success=['double','lag'].includes(outcome);
  await expect.poll(()=>page.evaluate(()=>Reflect.get(window,'lastToast')),{timeout:1500}).toBe(success?'success':'error');
  await expect.poll(()=>reads,{timeout:1500}).toBeGreaterThan(1);
  await expect(pending).toHaveCount(0);
  if(outcome==='cancelled'){
    await expect(page.getByText('Cancelled by buyer',{exact:true})).toBeVisible();
    await button('Refresh').click();
    await expect.poll(()=>reads).toBeGreaterThan(2);
    await expect(button('Refresh')).toBeEnabled();
    await expect(page.getByText('Cancelled by buyer',{exact:true})).toBeVisible();
    await expect(page.getByPlaceholder('4-digit OTP')).toHaveCount(0);
  }
  if(success||outcome==='lost'||outcome==='conflict'||outcome==='cancelled') await expect(control).toHaveCount(0,{timeout:1500});
  else await expect(control).toBeEnabled();
  if(claim&&outcome==='lag'){
    await expect(page.getByText('Test lane')).toHaveCount(0);
    await button('Refresh').click();
    await expect.poll(()=>reads).toBeGreaterThan(2);
  }
  if(success||outcome==='lost'){
    if(action==='ready') await expect(page.getByPlaceholder('4-digit OTP')).toBeEnabled();
    else await expect(button(claim?"I'm on the way":"I've arrived")).toBeEnabled();
  } else if(claim) await expect(page.getByText('Test lane')).toHaveCount(0);
  if(claim && (success||outcome==='lost')) await expect(control).toHaveCount(0);
  expect(writes).toBe(1);
  await page.screenshot({path:info.outputPath('result.png'),fullPage:true});
});

test('terminal jobs survive empty history and stale assigned and nearby feeds', async ({page},info)=>{
  await page.setViewportSize({width:390,height:844});
  const jobs=['CANCELLED_BY_BUYER','CANCELLED','COMPLETED'].map((status,index)=>({
    id:'closed-'+index,professionalId:'demo',status,serviceName:'Cleaning',locality:'Market',
    scheduledStart:'2031-01-10T12:00:00',requestedHours:1,estimatedTotal:120,
  }));
  let stage=0;
  const writes:string[]=[];
  await page.route('**/src/context/AppContext.tsx*',route=>route.fulfill({
    contentType:'application/javascript',body:"export const useApp=()=>({user:{phone:'0000000000'},showToast:()=>{}})",
  }));
  await page.route('**/api/**',route=>{
    const req=route.request();
    const path=new URL(req.url()).pathname;
    if(req.method()!=='GET'){writes.push(req.method());return route.abort();}
    if(path.includes('/by-phone/')) return route.fulfill({json:{professionalId:'demo',fullName:'Provider',status:'AVAILABLE',verified:true}});
    if(path.endsWith('/earnings')) return route.fulfill({json:{today:0,lifetime:120,completedBookings:1}});
    if(path.endsWith('/jobs/available')) return route.fulfill({json:stage>=2?jobs.map(job=>({...job,status:'SEARCHING',professionalId:null})):[]});
    if(path.endsWith('/jobs')) return route.fulfill({json:stage===0?jobs:stage===1?[]:stage===2?
      jobs.map((job,i)=>({...job,status:['ARRIVING','READY_TO_START','PROFESSIONAL_ASSIGNED'][i]})):[]});
    return route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/help-profile.html');
  const refresh=page.getByRole('button',{name:'Refresh',exact:true});
  const cancelled=page.getByText('Cancelled by buyer',{exact:true});
  await expect(cancelled).toBeVisible();
  stage=1;
  await refresh.tap();
  await expect(page.getByText('No bookings yet.')).toBeVisible();
  await expect(cancelled).toHaveCount(0);
  stage=2;
  await refresh.press('Enter');
  await expect(page.getByText('No bookings yet.')).toHaveCount(0);
  const actions=page.getByRole('button',{name:/Accept Job|on the way|arrived|Start Timer|Verify OTP/});
  await expect(actions).toHaveCount(0,{timeout:1500});
  await expect(cancelled).toBeVisible();
  await expect(page.getByText('Cancelled',{exact:true})).toBeVisible();
  await expect(page.getByText('Completed',{exact:true})).toHaveCount(2);
  await page.screenshot({path:info.outputPath('terminal.png'),fullPage:true});
  stage=3;
  await refresh.tap();
  await expect(page.getByText('No bookings yet.')).toBeVisible();
  await expect(actions).toHaveCount(0);
  expect(writes).toEqual([]);
});
