import { test, expect } from '@playwright/test';

test.use({hasTouch:true});
for (const standalone of [false,true])
for (const scenario of ['confirm','reject','lost','denied','wrong response','foreign','invalid amount','unknown status','empty','stale','switch','malformed','resubmit','refund','unapproved-confirm','unapproved-refund','missing','invalid','replacement','amount','expired','conflict','failure'] as const)
if ((standalone || !['empty','switch','refund','unapproved-refund'].includes(scenario)) && !(standalone && scenario==='failure'))
test((standalone?'Payments ':'Orders ')+scenario, async ({page},info)=>{
  const reject=scenario==='reject'||scenario==='resubmit';
  const refundScenario=scenario==='refund'||scenario==='unapproved-refund';
  const unapproved=scenario==='unapproved-confirm'||scenario==='unapproved-refund';
  await page.setViewportSize({width:reject?320:scenario==='lost'&&!standalone?1280:390,height:844});
  const order={orderId:'demo',sellerId:'s',status:'PLACED',items:[],totalAmount:120,paymentMethod:'UPI',paymentStatus:'PENDING_UPI'};
  const pending={submissionRevision:'a'.repeat(64),paymentId:'pay',orderId:'demo',paymentStatus:'AWAITING_SELLER_CONFIRMATION',expectedAmount:120,utrReference:'SYNTHETIC123',buyerSubmittedAt:'2026-01-01T10:00:00'};
  const decided={...pending,submissionRevision:undefined,paymentStatus:reject?'PAYMENT_REJECTED':'PAYMENT_CONFIRMED'};
  let writes=0,done=false,recovered=false,release!:()=>void;
  const gate=new Promise<void>(resolve=>{release=resolve;});
  await page.route('https://images.unsplash.com/**',r=>r.abort());
  await page.route('**/src/context/AppContext.tsx*',r=>r.fulfill({contentType:'application/javascript',
    body:"export const useApp=()=>({user:{sellerId:'s'},chats:[],showToast:(m,t)=>window.lastToast={m,t}})"}));
  await page.route('**/api/**',async r=>{
    const req=r.request(),url=new URL(req.url()),path=url.pathname;
    if(path.endsWith('/auth/csrf')) return r.fulfill({status:204,headers:{
      'Set-Cookie':'__Host-ku_csrf=fixture; Path=/; Secure; SameSite=Lax',
    }});
    if(req.method()!=='GET'){
      writes++;
      if(refundScenario){
        expect(path.endsWith('/payments/pay/refund')).toBeTruthy();
        expect(req.postDataJSON().action).toBe('INITIATE');
        expect(req.headers()['x-ku-csrf']).toBe('fixture');
        done=true;
        return r.abort();
      }
      expect(path.endsWith('/payments/pay/decision')).toBeTruthy();
      expect(req.postDataJSON().submissionRevision).toBe(writes===1?pending.submissionRevision:'b'.repeat(64));
      expect(req.postDataJSON().confirm).toBe(!reject);
      expect(req.headers()['x-ku-csrf']).toBe('fixture');
      expect(req.headers().authorization).toBeUndefined();
      await gate;
      done=true;
      if(writes===1 && ['replacement','amount','conflict','expired'].includes(scenario))
        return r.fulfill({status:scenario==='expired'?410:409,json:{message:'Review again'}});
      if(scenario==='lost')return r.abort();
      if(scenario==='denied')return r.fulfill({status:403,json:{message:'Denied'}});
      if(scenario==='wrong response')return r.fulfill({json:{...decided,orderId:'other'}});
      if(scenario==='malformed')return r.fulfill({json:{}});
      return r.fulfill({json:decided});
    }
    if(path.endsWith('/sellers/me'))return r.fulfill({json:{sellerId:'s',status:unapproved?'REJECTED':'APPROVED',storeName:'Synthetic'}});
    if(path.endsWith('/sellers/me/orders'))return r.fulfill({json:scenario==='failure'?[order,{...order,orderId:'cash',paymentMethod:'COD'}]:[order]});
    if(path.endsWith('/payment-destination'))return r.fulfill({json:{configured:false}});
    if(path.endsWith('/sellers/me/payments')){
      if(refundScenario){
        if(done&&!recovered)return r.fulfill({status:503,json:{}});
        return r.fulfill({json:[{...decided,refundStatus:done?'INITIATED_BY_SELLER':'REQUESTED'}]});
      }
      if(scenario==='resubmit'&&recovered)return r.fulfill({json:[{...pending,submissionRevision:'b'.repeat(64),utrReference:'SECOND123',buyerSubmittedAt:'2026-01-01T11:00:00'}]});
      if(scenario==='failure'&&!recovered)return r.fulfill({status:503,json:{}});
      if(scenario==='missing'||scenario==='invalid')return r.fulfill({json:[{...pending,submissionRevision:scenario==='missing'?undefined:'A'.repeat(64)}]});
      if(done && scenario==='conflict')return r.fulfill({json:[pending]});
      if(done && scenario==='expired')return r.fulfill({json:[{...decided,paymentStatus:'PAYMENT_EXPIRED'}]});
      if(done && writes===1 && ['replacement','amount'].includes(scenario))
        return r.fulfill({json:[{...pending,submissionRevision:'b'.repeat(64),expectedAmount:scenario==='amount'?121:120}]});
      if(scenario==='empty')return r.fulfill({json:[]});
      if(!recovered){
        if(scenario==='foreign')return r.fulfill({json:[{...pending,orderId:'foreign',buyerEmail:'Wrong buyer'}]});
        if(scenario==='unknown status')return r.fulfill({json:[{...pending,paymentStatus:'UNVERIFIED'}]});
        if(scenario==='invalid amount')return r.fulfill({json:[{...pending,expectedAmount:null}]});
        if(scenario==='denied'&&done)return r.fulfill({status:503,json:{}});
        if(scenario==='stale'&&done)return r.fulfill({json:[pending]});
      }
      return r.fulfill({json:[done&&scenario!=='denied'?decided:pending]});
    }
    return r.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/seller-inventory.html');
  const button=(name:RegExp)=>page.getByRole('button',{name}).first();
  if(standalone){
    await button(/Store & support/).click();
    await page.getByRole("combobox",{name:/Store & support workspace/}).selectOption("payments");
  }else await button(/^Orders/).click();
  if(unapproved) {
    await expect(page.getByText(/Seller application · REJECTED/)).toBeVisible();
    if(!standalone) await expect(button(/^Accept Order$/i)).toBeDisabled();
  }
  const confirm=button(/Confirm (payment )?received/i);
  const toast=()=>page.evaluate(()=>Reflect.get(window,'lastToast'));
  if(scenario==='failure'){
    await expect(page.getByText(/Payment status unavailable/)).toBeVisible();
    await expect(page.getByText(/No seller payment confirmation/)).toHaveCount(0);
    await expect(page.getByText(/directly from the customer at handover/)).toBeVisible();
    recovered=true;
    await button(/Retry payments/).click();
    await expect(confirm).toBeVisible();
    expect(writes).toBe(0);
    return;
  }
  if(scenario==='missing'||scenario==='invalid'){
    await expect(page.getByText(/Payment review unavailable/)).toBeVisible();
    await expect(confirm).toHaveCount(0);
    await expect(button(/Reject UTR|Reject reference/)).toHaveCount(0);
    expect(writes).toBe(0);
    return;
  }
  if(scenario==='empty'){
    await expect(page.getByText(/No seller-direct UPI payment records/)).toBeVisible();
    expect(writes).toBe(0);
    return;
  }
  if(refundScenario){
    await button(/I will initiate seller-funded refund/).click();
    await expect(page.getByText(/Payment records unavailable/)).toBeVisible();
    await expect(button(/I will initiate seller-funded refund/)).toHaveCount(0);
    recovered=true;
    await button(/Retry payments/).click();
    await expect(button(/Record refund completed/)).toBeVisible();
    expect(writes).toBe(1);
    return;
  }
  const initial=['foreign','invalid amount','unknown status'].includes(scenario);
  if(!initial){
    await expect(confirm).toBeVisible({timeout:3500});
    try{
      if(reject)await button(/Reject reference|Reject UTR/).tap();
      else if(scenario==='lost')await confirm.press('Enter');
      else await confirm.dblclick();
      await expect.poll(()=>writes).toBe(1);
      if(scenario==='switch')await button(/^Orders/).click();
      await expect(button(/Reject UTR|Reject reference/)).toBeDisabled({timeout:1800});
    }finally{release();}
  }
  if(['replacement','amount','conflict','expired'].includes(scenario)){
    await expect.poll(async()=>(await toast())?.t).toBe('error');
    expect(writes).toBe(1);
    if(scenario==='conflict'||scenario==='expired'){
      await expect(confirm).toHaveCount(0);
      return;
    }
    await expect(confirm).toBeEnabled();
    if(scenario==='amount')await expect(page.getByText(/121/).first()).toBeVisible();
    await confirm.tap();
    await expect.poll(()=>writes).toBe(2);
    await expect(confirm).toHaveCount(0);
    await expect.poll(async()=>(await toast())?.t).toBe(scenario==='amount'?'error':'success');
    return;
  }
  if(initial||scenario==='denied'||scenario==='stale'){
    await expect(page.getByRole('alert').filter({hasText:/Payment records unavailable/i})).toBeVisible({timeout:2200});
    await expect(confirm).toHaveCount(0);
    expect(await page.locator('body').innerText()).not.toContain('Wrong buyer');
    expect((await toast())?.m||'').not.toContain('were refreshed');
    await page.screenshot({path:info.outputPath('unavailable.png'),fullPage:true});
    recovered=true;
    await button(/Retry payments/).click();
    if(scenario!=='stale')await expect(confirm).toBeVisible();
  }
  if(!initial&&scenario!=='denied'){
    await expect(page.getByText(reject?/^payment rejected$/i:/^payment confirmed$/i).first()).toBeVisible({timeout:3000});
    await expect.poll(async()=>(await toast())?.t,{timeout:1200}).toBe(['lost','malformed','wrong response','stale'].includes(scenario)?'error':'success');
  }
  if(scenario==='resubmit'){
    recovered=true;
    await button(/^Refresh$/).click();
    await expect(confirm).toBeVisible();
    await expect(page.getByText(/SECOND123/)).toBeVisible();
  }
  await page.screenshot({path:info.outputPath('verified.png'),fullPage:true});
  expect(writes).toBe(initial?0:1);
});
