import {test,expect} from '@playwright/test';

const fixture='/e2e/local/fixtures/seller-inventory.html';
const products=['Flour','Rice','Milk'].map((title,index)=>({
  title,productId:'p'+index,sellerId:'s',stock:[0,3,20][index],category:'Grocery',unit:'1 kg',
  mrp:50,sellerPrice:45,additionalDiscountPercent:0,imageUrl:'data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg"/>',tags:[],
}));

test.beforeEach(async({page})=>{
  await page.route('https://images.unsplash.com/**',r=>r.abort());
  await page.emulateMedia({reducedMotion:'reduce'});
  await page.route('**/src/context/AppContext.tsx*',r=>r.fulfill({contentType:'application/javascript',
    body:"export const useApp=()=>({user:{sellerId:'s'},chats:[],showToast:m=>window.lastToast=m})"}));
  await page.route('**/api/**',r=>{
    const path=new URL(r.request().url()).pathname;
    if(r.request().method()!=='GET') return r.abort();
    if(path.endsWith('/sellers/me')) return r.fulfill({json:{sellerId:'s',status:'APPROVED',storeName:'Synthetic market'}});
    return r.fulfill({json:path.endsWith('/products')?products:[]});
  });
});

for (const width of [320,390,1280]) test('inventory at '+width,async({page},info)=>{
  await page.setViewportSize({width,height:844});
  await page.goto(fixture);
  const search=page.getByRole('searchbox');
  await search.fill('milk',{timeout:6000});
  const edit=page.getByRole('button',{name:'Edit Milk'});
  const clear=page.getByRole('button',{name:'Clear filters'}).first();
  await search.evaluate(el=>el.scrollIntoView({block:'center'}));
  console.log({width,edit:await edit.boundingBox(),clear:await clear.boundingBox()});
  await page.screenshot({path:info.outputPath('stock-'+width+'.png')});
  await page.getByRole('button',{name:/Low stock/}).first().press('Enter');
  await expect(page.getByRole('button',{name:'Edit Rice'})).toBeVisible({timeout:1200});
  await expect(search).toHaveValue('');
  await expect(page.getByRole('combobox',{name:'Stock level'})).toHaveValue('LOW');
  await search.fill('none');
  await expect(page.getByRole('button',{name:'Clear filters'})).toHaveCount(1);
  await clear.press('Enter');
  await expect(search).toBeFocused();
  for(const button of [edit,page.getByRole('button',{name:'Remove Milk'})]){
    const rect=(await button.boundingBox())!;
    expect(Math.min(rect.height,rect.width)).toBeGreaterThanOrEqual(44);
  }
  expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBe(width);
  await edit.press('Enter');
  await expect(page.locator('#seller-product-stock')).toHaveValue('20');
});

test('failed inventory is distinct from a verified empty response',async({page})=>{
  await page.route('**/sellers/me/products',r=>r.fulfill({status:503,json:{}}));
  await page.goto(fixture);
  await expect(page.getByRole('alert').filter({hasText:'Inventory unavailable'})).toBeVisible();
  await expect(page.getByText('No products in your catalogue yet.')).toHaveCount(0,{timeout:1000});
  await page.route('**/sellers/me/products',r=>r.fulfill({json:[]}));
  await page.getByRole('button',{name:'Retry inventory'}).click();
  await expect(page.getByText('No products in your catalogue yet.')).toBeVisible();
});

test('overview opens only out-of-stock products and hides stale stock on malformed refresh',async({page})=>{
  await page.goto(fixture+'?home');
  await page.getByRole('button',{name:/Out of stock/}).press('Enter');
  await expect(page.getByRole('button',{name:'Edit Flour'})).toBeVisible();
  await expect(page.getByRole('article')).toHaveCount(1);
  await page.route('**/sellers/me/products',r=>r.fulfill({json:{}}));
  await page.getByRole('button',{name:'Refresh',exact:true}).click();
  await expect(page.getByRole('button',{name:'Retry inventory'})).toBeVisible();
  await expect(page.getByRole('button',{name:'Edit Flour'})).toHaveCount(0);
  await page.getByRole('button',{name:/^Home/}).first().click();
  await expect(page.getByText('Refresh inventory to check stock.')).toBeVisible();
  await expect(page.getByText('No low-stock products detected.')).toHaveCount(0);
});

test('unconfirmed removal locks editing until inventory recovery',async({page})=>{
  let release!:()=>void;
  const pending=new Promise<void>(done=>{release=done;});
  let deletes=0;
  await page.route('**/sellers/me/products/p2',async r=>{
    expect(r.request().method()).toBe('DELETE');
    deletes++;
    await pending;
    await r.abort();
  });
  await page.goto(fixture);
  const remove=page.getByRole('button',{name:'Remove Milk'});
  await expect(remove).toBeVisible();
  await page.route('**/sellers/me/products',r=>r.fulfill({status:503,json:{}}));
  page.once('dialog',dialog=>dialog.accept());
  await remove.click();
  await expect(remove).toHaveAttribute('aria-busy','true');
  await expect(page.getByRole('button',{name:'Edit Milk'})).toBeDisabled();
  release();
  const retry=page.getByRole('button',{name:'Retry inventory'});
  await expect(retry).toBeVisible();
  await expect(page.getByText('No products in your catalogue yet.')).toHaveCount(0);
  expect(await page.evaluate(()=>Reflect.get(window,'lastToast'))).toContain('could not be refreshed');
  await page.route('**/sellers/me/products',r=>r.fulfill({json:products}));
  await retry.press('Enter');
  await expect(remove).toBeEnabled();
  expect(deletes).toBe(1);
});

test('stock edit updates the card only after the seller API responds',async({page})=>{
  let release!:()=>void;
  const pending=new Promise<void>(done=>{release=done;});
  let updates=0;
  await page.route('**/sellers/me/products/p2',async r=>{
    expect(r.request().method()).toBe('PUT');
    expect(r.request().postDataJSON()).toMatchObject({stock:2,mrp:50,sellerPrice:45});
    updates++;
    await pending;
    return r.fulfill({json:{...products[2],stock:2}});
  });
  await page.goto(fixture);
  await page.getByRole('button',{name:'Edit Milk'}).click();
  await page.locator('#seller-product-stock').fill('2');
  await page.getByRole('button',{name:'Save product changes'}).click();
  await expect(page.getByRole('button',{name:/Saving product/})).toBeDisabled();
  await expect(page.getByRole('article')).toHaveCount(0);
  release();
  await expect(page.getByRole('article').filter({hasText:'Milk'})).toContainText('Low stock · Qty 2');
  expect(updates).toBe(1);
});

for (const status of ['PENDING',null]) test('approval gate for seller status '+status,async({page})=>{
  await page.route('**/sellers/me',r=>r.fulfill({json:{sellerId:'s',status}}));
  await page.goto(fixture);
  for(const name of ['Add product','Edit Milk','Remove Milk']){
    await expect(page.getByRole('region',{name:'Products & inventory'}).getByRole('button',{name,exact:true})).toBeDisabled();
  }
  await page.getByRole('navigation',{name:'Seller sections'}).getByRole('button',{name:'Add product'}).click();
  await expect(page.getByRole('button',{name:'Publish product'})).toBeDisabled();
});

for (const failure of ['http','rejected','malformed']) test('profile recovery '+failure,async({page})=>{
  let status='APPROVED';
  let reads=0;
  await page.route('**/sellers/me',route=>{
    reads++;
    if(status==='failed') return failure==='malformed'
      ? route.fulfill({json:{status:'APPROVED'}})
      : route.fulfill({status:503,json:{}});
    return route.fulfill({json:{sellerId:'s',status,storeName:'Synthetic market'}});
  });
  await page.goto(fixture);
  await page.getByRole('button',{name:'Edit Milk'}).click();
  const stock=page.locator('#seller-product-stock');
  await stock.fill('8');
  if(failure==='rejected'){
    await page.evaluate(async()=>{
      const url=performance.getEntriesByType('resource').find(e=>e.name.includes('/domains/sellerApi.ts'))!.name;
      const {sellerApi}=await import(url);
      const original=sellerApi.getCurrentSeller;
      sellerApi.getCurrentSeller=async()=>{
        sellerApi.getCurrentSeller=original;
        throw new Error('Synthetic profile rejection');
      };
    });
  }
  status='failed';
  const refresh=page.getByRole('button',{name:'Refresh',exact:true});
  const save=page.getByRole('button',{name:'Save product changes'});
  await refresh.click();
  const retry=page.getByRole('button',{name:'Retry inventory'});
  await expect(retry).toBeVisible({timeout:1800});
  await expect(save).toBeDisabled();
  const prior=reads;
  status='PENDING';
  await retry.click();
  await expect(retry).toHaveCount(0);
  expect(reads).toBe(prior+1);
  await expect(save).toBeDisabled();
  await expect(stock).toHaveValue('8');
  status='APPROVED';
  await refresh.click();
  await expect(save).toBeEnabled();
  await expect(stock).toHaveValue('8');
});

test('same tick submit and refresh allow one inventory write',async({page})=>{
  let writes=0, reads=0;
  let release!:()=>void;
  const pending=new Promise<void>(done=>{release=done;});
  await page.route('**/sellers/me/products/p2',async r=>{
    writes++;
    await pending;
    await r.fulfill({json:{...products[2],stock:2}});
  });
  await page.goto(fixture);
  await page.getByRole('button',{name:'Edit Milk'}).click();
  await page.locator('#seller-product-stock').fill('2');
  await page.route('**/sellers/me/products',r=>{reads++;return r.fulfill({json:products});});
  await page.getByRole('button',{name:'Save product changes'}).evaluate(button=>{
    const form=button.closest('form')!;
    form.requestSubmit();
    form.requestSubmit();
    Array.from(document.querySelectorAll('button')).find(b=>b.textContent==='Refresh')!.click();
  });
  await expect(page.getByRole('button',{name:/Saving product/})).toBeDisabled();
  release();
  await expect(page.getByRole('article').filter({hasText:'Milk'})).toContainText('Qty 2');
  expect({writes,reads}).toEqual({writes:1,reads:0});
});

test('nullable stock stays compatible and invalid inventory numbers fail closed',async({page})=>{
  let row:Record<string,unknown>={stock:null};
  await page.route('**/sellers/me/products',r=>r.fulfill({json:[{...products[0],...row}]}));
  await page.goto(fixture);
  await expect(page.getByRole('article')).toContainText('Out of stock · Qty 0');
  for(const invalid of [{stock:-1},{stock:1.5},{sellerPrice:-1},{mrp:-1},{sellerPrice:51},{effectivePrice:-1}]){
    row=invalid;
    await page.getByRole('button',{name:'Refresh',exact:true}).click();
    await expect(page.getByRole('button',{name:'Retry inventory'})).toBeVisible({timeout:1500});
    await expect(page.getByRole('article')).toHaveCount(0);
    row={stock:0};
    await page.getByRole('button',{name:'Retry inventory'}).click();
    await expect(page.getByRole('article')).toBeVisible();
  }
});

test('invalid product response cannot confirm an edit or discard its draft',async({page})=>{
  await page.route('**/sellers/me/products/p2',r=>r.fulfill({json:{...products[2],sellerPrice:-1}}));
  await page.goto(fixture);
  await page.getByRole('button',{name:'Edit Milk'}).click();
  const stock=page.locator('#seller-product-stock');
  await stock.fill('8');
  await page.getByRole('button',{name:'Save product changes'}).click();
  await expect.poll(()=>page.evaluate(()=>Reflect.get(window,'lastToast'))).toContain('Check whether the product was saved');
  await expect(stock).toHaveValue('8');
});

for (const width of [320, 390]) test('100 products, edit and purchase bills at '+width, async ({page}, info) => {
  await page.setViewportSize({width, height: width === 320 ? 568 : 844});
  const title = 'Premium Basmati Rice Family Pack';
  const catalogue = Array.from({length: 100}, (_, i) => ({
    ...products[1], productId: 'sku-'+i, title: i === 97 ? title : 'Product '+i,
    stock: i === 97 ? 3 : 20,
  }));
  const writes: string[] = [];
  page.on('request', request => {
    if (request.url().includes('/api/') && request.method() !== 'GET') writes.push(request.method());
  });
  await page.route('**/sellers/me/products', route => route.fulfill({json: catalogue}));
  await page.goto(fixture);
  const search = page.getByRole('searchbox', {name:'Search products'});
  const level = page.getByRole('combobox', {name:'Stock level'});
  const edit = page.getByRole('button', {name:'Edit '+title});
  const checkWidth = async () => {
    expect(await page.evaluate(() => Math.max(document.documentElement.scrollWidth,
      document.querySelector('.seller-experience')!.scrollWidth))).toBeLessThanOrEqual(width);
  };
  await expect(page.getByRole('article')).toHaveCount(100);
  await checkWidth();
  await search.fill('basmati');
  await expect(page.getByRole('article')).toHaveCount(1);
  await level.selectOption('LOW');
  await edit.click();
  await expect(page.locator('#seller-product-stock')).toHaveValue('3');
  await checkWidth();
  await page.getByRole('button', {name:'Cancel',exact:true}).click();
  await expect(search).toHaveValue('basmati');
  await expect(level).toHaveValue('LOW');
  await expect(page.getByRole('article')).toHaveCount(1);
  await expect(edit).toBeVisible();
  await checkWidth();
  await edit.scrollIntoViewIfNeeded();
  await page.screenshot({path:info.outputPath('returned.png')});
  // This isolated page has no real session. All API requests are intercepted above.
  expect(await page.evaluate(() => localStorage.getItem('kurali_auth_token'))).toBeNull();
  await page.route('**/sellers/me/commercial-terms', route => route.fulfill({json:{status:'AWAITING_ADMIN_CONFIGURATION'}}));
  const bills = page.waitForResponse('**/sellers/me/purchase-invoices', {timeout: 4000});
  await page.getByRole('combobox',{name:'Products workspace'}).selectOption({label:'Purchase bills'});
  expect((await bills).ok()).toBe(true);
  await expect(page.getByText('Your commercial plan is awaiting admin setup.')).toBeVisible();
  await expect(page.getByText('No purchase bills uploaded yet.')).toBeVisible();
  await expect(page.getByRole('button',{name:'Upload and read bill'})).toBeDisabled();
  await expect(page.getByRole('alert')).toHaveCount(0);
  await expect(page.getByRole('heading',{name:'Purchase bill to stock'})).toBeVisible();
  await expect(page.getByText(/Check every item/).first()).toBeVisible();
  await checkWidth();
  await page.getByRole('heading',{name:'Purchase bill to stock'}).evaluate(el=>el.scrollIntoView());
  await page.screenshot({path:info.outputPath('bills.png')});
  expect(writes).toEqual([]);
});

for (const status of [401,403,500,409]) test('purchase bill cookie flow and HTTP '+status,async({page})=>{
  await page.setViewportSize({width:390,height:844});
  const writes:string[]=[];
  const reads=new Set<string>();
  let confirmed=false;
  let bootstrap=0;
  await page.route('**/auth/csrf',route=>{
    bootstrap++;
    return route.fulfill({status:204,headers:{'Set-Cookie':'__Host-ku_csrf=synthetic; Path=/; Secure; SameSite=Lax'}});
  });
  await page.route(/\/sellers\/me\/(purchase-invoices|commercial-terms|commission-ledger|subscription-invoices)/,route=>{
    const req=route.request();
    const path=new URL(req.url()).pathname.split('/sellers/me/')[1];
    const headers=req.headers();
    expect(headers.authorization).toBeUndefined();
    if(req.method()==='GET'){
      reads.add(path);
      if(path==='commercial-terms') return route.fulfill({json:{status:'AWAITING_ADMIN_CONFIGURATION'}});
      if(path==='purchase-invoices/b1') return route.fulfill({json:{INVOICE_ID:'b1',items:[
        {ITEM_ID:'i1',EXTRACTED_NAME:'Milk',EXTRACTED_QUANTITY:2,MRP:50,SELLER_PRICE:40,REVIEW_STATUS:confirmed?'CONFIRMED':'PENDING'},
      ]}});
      return route.fulfill({json:[]});
    }
    writes.push(req.method()+' '+path);
    expect(headers['x-ku-csrf']).toBe('synthetic');
    if(path==='purchase-invoices'){
      expect(headers['content-type']).toMatch(/^multipart\/form-data; boundary=/);
      expect(req.postDataBuffer()?.toString()).toContain('name="file"; filename="fixture.pdf"');
      if(status===401||status===403) return route.fulfill({status,body:''});
      return route.fulfill({json:{INVOICE_ID:'b1'}});
    }
    if(path==='purchase-invoices/b1/items/i1'){
      expect(req.postDataJSON()).toEqual({quantity:2,mrp:50,sellerPrice:40});
      if(status===500) return route.fulfill({status,body:''});
      confirmed=true;
      return route.fulfill({json:{}});
    }
    return route.fulfill({status:409,body:''});
  });
  await page.goto(fixture);
  expect(await page.evaluate(()=>localStorage.getItem('kurali_auth_token'))).toBeNull();
  await page.getByRole('combobox',{name:'Products workspace'}).selectOption({label:'Purchase bills'});
  await expect(page.getByText('Your commercial plan is awaiting admin setup.')).toBeVisible();
  expect(reads).toEqual(new Set(['purchase-invoices','commercial-terms','commission-ledger','subscription-invoices']));
  await page.locator('#seller-purchase-bill-file').setInputFiles({name:'fixture.pdf',mimeType:'application/pdf',buffer:Buffer.from('%PDF-1.4\n%%EOF')});
  await page.getByRole('button',{name:'Upload and read bill'}).click();
  const alert=page.getByRole('alert');
  const expected=['POST purchase-invoices'];
  if(status===401||status===403){
    await expect(alert).toContainText(status===401?'session has expired':'not allowed');
  }else{
    const post=page.getByRole('button',{name:'Add confirmed products to inventory'});
    await expect(post).toBeDisabled();
    expect(writes).toEqual(expected);
    await page.getByRole('button',{name:'Confirm item'}).click();
    expected.push('PUT purchase-invoices/b1/items/i1');
    if(status===500){
      await expect(alert).toContainText('changes may not have been saved');
      await expect(post).toBeDisabled();
    }else{
      await expect(post).toBeEnabled();
      expect(writes).toEqual(expected);
      await post.click();
      expected.push('POST purchase-invoices/b1/post-to-inventory');
      await expect(alert).toContainText('This bill has changed');
      await expect(alert).toContainText('Do not submit');
    }
  }
  expect(bootstrap).toBe(1);
  expect(writes).toEqual(expected);
  await expect(page.getByText(/added to inventory successfully/)).toHaveCount(0);
});
