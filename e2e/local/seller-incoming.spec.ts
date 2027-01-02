import {test,expect} from '@playwright/test';

test.use({hasTouch:true});
for(const [width,scenario] of [
  [320,'accepted'],[390,'other seller'],[1280,'wrong status'],[320,'lost'],[390,'denied'],
  [390,'read failure'],[320,'foreign feed'],[390,'stale poll'],[1280,'credit conflict'],
] as const) test('incoming order '+scenario,async({page},info)=>{
  await page.setViewportSize({width,height:844});
  await page.emulateMedia({reducedMotion:'reduce'});
  const placed={sellerId:'s',orderId:'demo',status:'PLACED',buyerName:'Sample',items:[],totalAmount:150,paymentStatus:'UNPAID',paymentMethod:'COD',fulfilmentMode:'DELIVERY',placedAt:'2026-01-01T12:00:00'};
  const accepted={...placed,status:'ACCEPTED_BY_SELLER'};
  let writes=0,reads=0,done=false,recovered=false;
  let release!:()=>void,finishPoll!:()=>void;
  const gate=new Promise<void>(resolve=>{release=resolve;});
  const slow=new Promise<void>(resolve=>{finishPoll=resolve;});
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
      expect(req.method()).toBe('POST');
      expect(path.endsWith('/sellers/me/orders/demo/status')).toBe(true);
      expect(url.searchParams.get('status')).toBe(accepted.status);
      expect(req.headers()['x-ku-csrf']).toBe('fixture');
      expect(req.headers().authorization).toBeUndefined();
      await gate;
      done=true;
      if(scenario==='lost'||scenario==='read failure') return r.abort();
      if(scenario==='denied'||scenario==='credit conflict') return r.fulfill({status:scenario==='denied'?403:409,json:{message:'Denied'}});
      if(scenario==='other seller') return r.fulfill({json:{...accepted,sellerId:'other',buyerName:'Foreign'}});
      return r.fulfill({json:scenario==='wrong status'?placed:accepted});
    }
    if(path.endsWith('/sellers/me')) return r.fulfill({json:{sellerId:'s',status:'APPROVED',storeName:'Synthetic market'}});
    if(path.endsWith('/sellers/me/orders')){
      reads++;
      if(scenario==='stale poll'&&reads===2){await slow;return r.fulfill({json:[placed]});}
      if(scenario==='foreign feed'&&!recovered) return r.fulfill({json:[{...placed,sellerId:'other',buyerName:'Foreign'}]});
      if(done&&!recovered&&(scenario==='read failure'||scenario==='denied'))return r.fulfill({status:scenario==='denied'?403:503,json:{}});
      return r.fulfill({json:[done&&['lost','read failure'].includes(scenario)?accepted:placed]});
    }
    return r.fulfill({json:[]});
  });
  if(scenario==='stale poll') await page.clock.install();
  await page.goto('/e2e/local/fixtures/seller-inventory.html');
  const button=(name:RegExp)=>page.getByRole('button',{name}).first();
  await button(/^Orders/).click();
  const accept=button(/Accept Order/i),ready=button(/Mark Ready for Pickup/i);
  if(scenario!=='foreign feed'){
    await expect(accept).toBeVisible({timeout:3000});
    if(scenario==='stale poll'){await page.clock.fastForward(15100);await expect.poll(()=>reads).toBe(2);}
    try{
      if(width===1280) await accept.press('Enter');
      else if(scenario==='accepted') await accept.dblclick();
      else await accept.tap();
      await expect.poll(()=>writes).toBe(1);
      await page.screenshot({path:info.outputPath('pending.png'),fullPage:true});
    } finally {release();}
    await expect.poll(()=>done).toBe(true);
  }
  const toast=()=>page.evaluate(()=>Reflect.get(window,'lastToast'));
  if(['foreign feed','read failure','denied'].includes(scenario)){
    await expect(page.getByRole('alert').filter({hasText:'Order status unavailable'})).toBeVisible({timeout:2000});
    await expect(accept).toHaveCount(0);
    await expect(page.getByText(/No pending orders/)).toHaveCount(0);
    if(done) expect((await toast()).m).not.toContain('Orders were refreshed');
    await page.screenshot({path:info.outputPath('unavailable.png'),fullPage:true});
    recovered=true;
    await button(/Retry orders/).click();
    await expect(scenario==='read failure'?ready:accept).toBeVisible();
  } else if(scenario==='accepted'||scenario==='stale poll'){
    await expect(ready).toBeVisible();
    if(scenario==='stale poll'){
      const response=page.waitForResponse(r=>r.url().endsWith('/sellers/me/orders'));
      finishPoll();
      await (await response).finished();
      await page.clock.runFor(50);
      await expect(ready).toBeVisible();
    }
  } else {
    await expect.poll(async()=>(await toast())?.t,{timeout:1800}).toBe('error');
    await expect.poll(()=>reads).toBeGreaterThan(1);
    await expect(scenario==='lost'?ready:accept).toBeVisible();
  }
  expect(await page.locator('body').innerText()).not.toContain('Foreign');
  expect(writes).toBe(scenario==='foreign feed'?0:1);
  await page.screenshot({path:info.outputPath('result.png'),fullPage:true});
});

for(const scenario of ['saved','uncertain','queue denied','refresh'] as const)
test('adjustment recovery '+scenario,async({page},info)=>{
  await page.setViewportSize({width:390,height:844});
  const keys:string[]=[];
  const order={orderId:'demo',sellerId:'s',buyerName:'Sample',status:'ACCEPTED_BY_SELLER',totalAmount:150,
    paymentMethod:'COD',items:[{itemId:'a',title:'Sample product',quantity:3,price:50}]};
  const batch={orderId:'demo',batchId:'test',status:'NO_REFUND_REQUIRED',items:[],
    adjustedTotalAmount:100,itemValueRemoved:50,deliveryFeeRefund:0,refundAmount:0};
  let recovered=false,loading=false,release!:()=>void;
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
      expect(path.endsWith('/sellers/me/orders/demo/unavailable-items')).toBeTruthy();
      keys.push(req.headers()['idempotency-key']);
      await gate;
      if(scenario==='uncertain'&&keys.length===1)return r.abort();
      return r.fulfill({json:batch});
    }
    if(path.endsWith('/sellers/me')){
      if(loading)await gate;
      return r.fulfill({json:{sellerId:'s',status:'APPROVED',storeName:'Synthetic market'}});
    }
    const saved=keys.length>(scenario==='uncertain'?1:0);
    if(path.endsWith('/sellers/me/orders')){
      if(keys.length&&!recovered&&scenario!=='queue denied')return r.fulfill({status:503,json:{}});
      return r.fulfill({json:[saved?{...order,items:[{...order.items[0],quantity:2}],totalAmount:100}:order]});
    }
    if(path.endsWith('/order-adjustments')){
      if(keys.length&&!recovered&&scenario==='queue denied')return r.fulfill({status:403,json:{}});
      return r.fulfill({json:saved?[batch]:[]});
    }
    return r.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/seller-inventory.html');
  const button=(name:RegExp)=>page.getByRole('button',{name}).first();
  await button(/^Orders/).click();
  const submit=button(/Confirm unavailable items/);
  const fill=async()=>{
    await page.getByLabel(/Unavailable quantity for/).fill('1',{timeout:3500});
    await page.getByPlaceholder('e.g. Stock not available').fill('Damaged');
  };
  await fill();
  if(scenario==='refresh'){
    loading=true;
    try{
      await button(/^Refresh$/).click();
      await expect(button(/Refreshing/)).toBeVisible();
      await submit.click();
      await expect.poll(()=>page.evaluate(()=>Reflect.get(window,'lastToast')?.m),{timeout:1200}).toMatch(/refresh/i);
      expect(keys).toHaveLength(0);
    }finally{release();}
    return;
  }
  try{
    await submit.dblclick();
    await expect.poll(()=>keys.length).toBe(1);
  }finally{release();}
  await expect(page.getByRole('alert').filter({hasText:/unavailable/i})).toBeVisible({timeout:2200});
  await page.screenshot({path:info.outputPath('adjustment.png'),fullPage:true});
  if(scenario!=='queue denied')await expect(submit).toHaveCount(0);
  else {
    await expect(page.getByLabel(/Unavailable quantity for/)).toHaveAttribute('max','2');
    await fill();
    await submit.click();
    expect(keys).toHaveLength(1);
  }
  expect((await page.evaluate(()=>Reflect.get(window,'lastToast')?.m))||'').not.toContain('were refreshed');
  recovered=true;
  await button(/Retry orders/).click();
  await expect(submit).toBeVisible();
  expect(keys).toHaveLength(1);
  if(scenario==='uncertain'){
    await fill();
    await submit.click();
    await expect.poll(()=>keys.length).toBe(2);
    expect(keys[0]).toBeTruthy();
    expect(keys[1]).toBe(keys[0]);
  }
  await expect(page.getByLabel('Unavailable item refund status')).toHaveCount(1);
});
