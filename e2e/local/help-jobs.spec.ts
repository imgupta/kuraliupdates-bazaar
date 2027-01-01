import {test,expect} from '@playwright/test';

const job={id:'test-job',professionalId:'demo',status:'ARRIVING',serviceName:'Cleaning',
  buyerName:'Sample',address:'Test lane',scheduledStart:'2031-01-10T12:00:00',requestedHours:1,estimatedTotal:120};
const earnings={today:0,lifetime:150.75,completedBookings:2};

for(const width of [320,390,1280]) test('failed provider reads and recovery '+width,async({page},info)=>{
  await page.setViewportSize({width,height:844});
  await page.emulateMedia({reducedMotion:'reduce'});
  await page.route('**/src/context/AppContext.tsx*',route=>route.fulfill({
    contentType:'application/javascript',body:"export const useApp=()=>({user:{phone:'0000000000'},showToast:()=>{}})",
  }));
  let stage=0;
  const writes:string[]=[];
  await page.route('**/api/**',route=>{
    const req=route.request();
    const path=new URL(req.url()).pathname;
    if(req.method()!=='GET'){writes.push(req.method());return route.abort();}
    expect(req.headers().authorization).toBeUndefined();
    if(path.includes('/by-phone/')) return route.fulfill({json:{professionalId:'demo',fullName:'Provider',status:'AVAILABLE',verified:true}});
    if(path.endsWith('/earnings')){
      if(!stage) return route.fulfill({status:503,json:{}});
      return route.fulfill({json:stage===1?{...earnings,today:null}:earnings});
    }
    if(path.endsWith('/jobs/available')){
      if(stage===4) return route.fulfill({json:[{...job,professionalId:null,status:'SEARCHING'}]});
      if(!stage) return route.fulfill({status:403,json:{}});
      return route.fulfill({json:stage===1?[job]:[]});
    }
    if(path.endsWith('/jobs')){
      if(!stage) return route.abort();
      if(stage===4) return route.fulfill({json:[{...job,professionalId:'different',status:'READY_TO_START'}]});
      if(stage===2) return route.fulfill({status:401,json:{}});
      return route.fulfill({json:stage===1?[job]:[]});
    }
    return route.fulfill({json:[]});
  });
  await page.goto('/e2e/local/fixtures/help-profile.html');
  const refresh=page.getByRole('button',{name:'Refresh',exact:true});
  await expect(refresh).toBeVisible();
  console.log(width,'refresh height',(await refresh.boundingBox())!.height);
  await page.screenshot({path:info.outputPath('jobs.png'),fullPage:true});
  await expect(page.getByText('₹0',{exact:true})).toHaveCount(0,{timeout:1000});
  await expect(page.getByText('No bookings yet.')).toHaveCount(0);
  await expect(page.getByText('No nearby jobs right now')).toHaveCount(0);
  await expect(page.getByText(/access denied/i)).toBeVisible();
  expect((await refresh.boundingBox())!.height).toBeGreaterThanOrEqual(44);
  stage=1;
  await refresh.press('Enter');
  const arrive=page.getByRole('button',{name:"I've arrived"});
  await expect(arrive).toBeVisible();
  await expect(page.getByText('₹0',{exact:true})).toHaveCount(0);
  await expect(page.getByRole('button',{name:'Accept Job'})).toHaveCount(0);
  stage=2;
  await refresh.click();
  await expect(page.getByText(/sign in again/i)).toBeVisible();
  await expect(arrive).toHaveCount(0);
  await expect(page.getByText('₹150.75')).toBeVisible();
  await expect(page.getByText('₹0',{exact:true})).toHaveCount(1);
  stage=3;
  await refresh.click();
  await expect(page.getByText('No bookings yet.')).toBeVisible();
  await expect(page.getByText('No nearby jobs right now')).toBeVisible();
  await expect(page.getByRole('alert')).toHaveCount(0);
  expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBe(width);
  stage=4;
  await refresh.click();
  await expect(page.getByRole('button',{name:'Accept Job'})).toBeVisible();
  await expect(page.getByText('Booking history unavailable.')).toBeVisible();
  await expect(page.getByRole('button',{name:'Start Timer'})).toHaveCount(0);
  stage=3;
  await page.getByRole('button',{name:'Retry dashboard'}).press('Enter');
  await expect(page.getByText('No bookings yet.')).toBeVisible();
  expect(writes).toEqual([]);
});
