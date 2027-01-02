import { test,expect,type Page } from '@playwright/test';

async function start(page:Page,width:number,roles=['buyer'],mode='normal'){
  await page.setViewportSize({width,height:844});
  await page.emulateMedia({reducedMotion:'reduce'});
  await page.route('**/*',r=>new URL(r.request().url()).hostname==='127.0.0.1'?r.continue():r.abort());
  await page.route('**/src/context/AppContext.tsx*',r=>r.fulfill({contentType:'application/javascript',
    body:`export const useApp=()=>({role:'buyer',registeredRoles:${JSON.stringify(roles)},
      user:{name:'Fixture',email:'buyer@example.test',isSignedIn:true,role:'buyer'},products:[],sellers:[],cart:[],orders:[]})`}));
  await page.route('https://tiles.openfreemap.org/**', r=>mode==='error'?r.abort():r.fulfill({json:{
    version:8,sources:{},layers:[{id:'base',type:'background',paint:{'background-color':'#ddeee8'}}]
  }}));
  await page.route('**/auth/onboarding-status**',r=>{
    const role=new URL(r.request().url()).searchParams.get('role');
    if(mode==='failed')return r.fulfill({status:503,json:{}});
    return r.fulfill({json:{success:true,role:mode==='foreign'?'OTHER':role,
      status:mode==='pending'?'PENDING':role==='DELIVERY'?'ACTIVE':'APPROVED'}});
  });
  if(mode==='configured')await page.route('**/src/components/shared/LiveOrderMap.tsx*',async r=>{
    const response=await r.fetch();
    const body=(await response.text()).replaceAll('import.meta.env.VITE_GOOGLE_MAPS_API_KEY','"synthetic"');
    await r.fulfill({response,body});
  });
  await page.goto('/e2e/local/fixtures/mobile-tracking.html');
  await expect(page.getByRole('button',{name:'Next sample'})).toBeVisible();
}

for(const width of [320,390,768,1280]) test('buyer shell '+width,async({page},info)=>{
  await start(page,width);
  await page.screenshot({path:info.outputPath('buyer.png')});
  await expect(page.getByRole('button',{name:'Buyer',exact:true})).toHaveCount(0,{timeout:500});
  const home=await page.getByRole('button',{name:'KuraliUpdates home'}).boundingBox();
  const address=await page.getByRole('button',{name:'Switch delivery address'}).boundingBox();
  expect(home!.x+home!.width).toBeLessThanOrEqual(address!.x);
  expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBe(width);
});

for (const mode of ['pending','failed','foreign','normal']) test('registered profiles '+mode, async({page})=>{
  await start(page,390,['buyer','delivery','seller','professional','admin'],mode);
  const nav=page.getByRole('navigation',{name:'Switch profile'});
  await page.getByRole('button',{name:'Account menu'}).click();
  await expect(page.getByRole('link',{name:'My Account'})).toBeVisible();
  await expect(page.getByRole('button',{name:/Root Admin/})).toHaveCount(0);
  if(mode==='normal'){
    await expect(nav.getByRole('button')).toHaveCount(4);
    await expect(nav.getByRole('button',{name:'Delivery Agent'})).toBeVisible();
    await expect(nav.getByRole('button',{name:'Seller Portal'})).toBeVisible();
    await expect(nav.getByRole('button',{name:'Daily Help'})).toBeVisible();
  }else{
    await expect(nav).toHaveCount(0);
    await expect(page.getByRole('button',{name:'Check Seller application'})).toBeVisible();
  }
});

for(const width of [320,390,768,1280]) test('persistent vector surface '+width,async({page},info)=>{
  page.on('pageerror',e=>console.log(e.message));
  page.on('console',m=>{if(m.type()==='error')console.log(m.text().slice(0,120))});
  let styles=0;
  page.on('request',r=>{if(r.url().includes('/styles/liberty'))styles++});
  await start(page,width);
  const canvas=page.locator('canvas.maplibregl-canvas');
  await expect(canvas).toBeVisible();
  await expect(page.getByText('Loading delivery map…')).toHaveCount(0);
  await expect(page.locator('.maplibregl-marker')).toHaveCount(3);
  const rider=page.getByRole('img',{name:'Rider'});
  const position=await rider.getAttribute('style');
  await expect(page.getByText(/GPS signal may be delayed/)).toBeVisible();
  await canvas.evaluate(el=>el.setAttribute('data-original','yes'));
  await page.getByText('Next sample').click();
  await expect.poll(()=>rider.getAttribute('style')).not.toBe(position);
  await expect.poll(()=>page.locator('.maplibregl-map').evaluate(el=>{
    const bounds=el.getBoundingClientRect();
    return bounds.height>=230 && [...el.querySelectorAll('.maplibregl-marker')].every(marker=>{
      const rect=marker.getBoundingClientRect();
      return rect.width>0 && rect.top>=bounds.top && rect.bottom<=bounds.bottom && rect.left>=bounds.left && rect.right<=bounds.right;
    });
  })).toBe(true);
  await page.screenshot({path:info.outputPath('markers.png'),fullPage:true});
  await page.getByText('Next sample').click();
  await expect(rider).toHaveCount(0);
  await expect(canvas).toHaveAttribute('data-original','yes');
  expect(styles).toBe(1);
});

for(const mode of ['error','unsupported']) test('map fallback '+mode,async({page})=>{
  if(mode==='unsupported')await page.addInitScript(()=>{HTMLCanvasElement.prototype.getContext=()=>null;});
  await start(page,320,['buyer'],mode);
  await expect(page.getByText(/Map unavailable/)).toBeVisible({timeout:15000});
  const retry=page.getByRole('button',{name:/Retry map|Use Google Maps/});
  await retry.focus();
  await expect(retry).toBeFocused();
  if(mode==='error' && await retry.innerText()==='Retry map'){
    await page.route('https://tiles.openfreemap.org/**',r=>r.fulfill({json:{version:8,sources:{},layers:[]}}));
    await retry.press('Enter');
    await expect(page.locator('.maplibregl-marker')).toHaveCount(3);
  }
  await expect(page.getByText(/straight-line estimate/)).toBeVisible();
  await expect(page.getByText(/GPS signal may be delayed/)).toBeVisible();
});

test('unrelated snapshots never draw positions and offsetless GPS has no inferred age',async({page})=>{
  await start(page,390);
  const next=page.getByRole('button',{name:'Next sample'});
  for(let i=0;i<3;i++)await next.click();
  await expect(page.getByRole('region',{name:'Delivery map'})).toHaveCount(0);
  await expect(page.getByText(/Last rider position/)).toHaveCount(0);
  await next.click();
  await expect(page.getByText(/GPS time zone unavailable/)).toBeVisible();
});

test('configured Google fallback requires explicit consent and reuses markers',async({page})=>{
  await page.addInitScript(()=>{
    HTMLCanvasElement.prototype.getContext=()=>null;
    (window as any).google={maps:{places:{},Map:class {
      constructor(el:HTMLElement){el.dataset.google='ready';}
      fitBounds(){}
    },Marker:class {
      constructor({title}:{title:string}){document.body.dataset[title.toLowerCase()]='placed';}
      setPosition(){document.body.dataset.updated='yes';}
      setMap(){}
    },LatLngBounds:class {extend(){}},event:{addListenerOnce(_:unknown,_name:string,cb:()=>void){setTimeout(cb,1);},clearInstanceListeners(){}}}};
  });
  // Supply a synthetic build setting in Vite's local module, never a paid API call.
  await start(page,320,['buyer'],'configured');
  await expect(page.locator('[data-google]')).toHaveCount(0);
  await page.getByRole('button',{name:'Use Google Maps'}).press('Enter');
  await expect(page.locator('body')).toHaveAttribute('data-rider','placed');
  await page.locator('body').evaluate(el=>delete el.dataset.updated);
  await page.getByText('Next sample').click();
  await expect(page.locator('body')).toHaveAttribute('data-updated','yes');
});
