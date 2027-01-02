import { test, expect } from '@playwright/test';

const origin = 'http://127.0.0.1:4173';
const app = '/api/v1/seller-applications/fixture-app';
const client = '/src/services/domains/sellerOnboardingApi.ts';
const details = {
  leadId: 'fixture-lead', ownerName: 'Synthetic owner', email: 'fixture@example.invalid',
  phone: '0000000000', shopName: 'Test shop', locality: 'Demo', latitude: 30, longitude: 76,
  agreementAccepted: false, gstNumber: 'test-gst', fssaiNumber: 'test-food',
};

function allowStaticRead(url: URL, method: string) {
  return method === 'GET' && url.origin === origin && !url.username && !url.password
    && [client, '/src/services/http/apiConfig.ts'].includes(url.pathname);
}

test('only the two local module reads may reach the network', () => {
  expect(allowStaticRead(new URL(client,origin),'GET')).toBe(true);
  expect(allowStaticRead(new URL(client,'https://example.invalid'),'GET')).toBe(false);
  expect(allowStaticRead(new URL(client,'http://127.0.0.1:4174'),'GET')).toBe(false);
  expect(allowStaticRead(new URL(client,origin),'POST')).toBe(false);
  expect(allowStaticRead(new URL(app,origin),'GET')).toBe(false);
  expect(allowStaticRead(new URL(app+'/documents',origin),'POST')).toBe(false);
});

test.use({ serviceWorkers: 'block' });

test('seller application requests stay local and preserve the first upload and correction contract', async ({page, baseURL}) => {
  expect(baseURL).toBe(origin);
  const calls: string[] = [];
  const denied: string[] = [];
  let uploads = 0;
  // Never forward API traffic to Vite (its proxy may target a real service).
  await page.context().route('**/*', async route => {
    const request = route.request();
    const url = new URL(request.url());
    const path = url.pathname;
    const deny = () => { denied.push(request.method()); return route.abort(); };
    if (url.origin !== origin) return deny();
    if (request.method() === 'GET' && path === '/fixture')
      return route.fulfill({contentType:'text/html', body:'<!doctype html><title>Local test</title>'});
    if (allowStaticRead(url,request.method()))
      return route.continue();
    if (request.method() !== 'POST' || url.search) return deny();
    calls.push(path);
    if (path === '/api/v1/seller-applications/self') {
      expect(request.postDataJSON()).toEqual(details);
      return route.fulfill({json:{applicationId:'fixture-app', status:'IN_PROGRESS', sellerAccessToken:'fixture-only'}});
    }
    if (request.headers()['x-seller-application-token'] !== 'fixture-only') return deny();
    if (path === app + '/documents') {
      const form = await new Response(new Uint8Array(request.postDataBuffer()!), {
        headers:{'Content-Type':request.headers()['content-type']},
      }).formData();
      const type = ['SHOP_FRONT_PHOTO','GST_CERTIFICATE','FSSAI_CERTIFICATE','SHOP_FRONT_PHOTO'][uploads++];
      expect(form.get('documentType')).toBe(type);
      const file = form.get('file') as File;
      expect(file.type).toBe('image/png');
      expect([...new Uint8Array(await file.arrayBuffer())]).toEqual([137,80,78,71,13,10,26,10,uploads]);
      return route.fulfill({json:{documentId:'fixture-'+uploads,scanStatus:'CLEAN',verificationStatus:'PENDING'}});
    }
    if (path === app + '/submit') {
      expect(request.postDataJSON()).toEqual({agreementAccepted:true});
      return route.fulfill({json:{applicationId:'fixture-app',status:'SUBMITTED'}});
    }
    return deny();
  });
  await page.goto(origin+'/fixture');
  const result = await page.evaluate(async ({client,details})=>{
    const {sellerOnboardingApi: api} = await import(client) as typeof import('../../src/services/domains/sellerOnboardingApi');
    const {applicationId, sellerAccessToken} = await api.createOrResumeSharedApplication(details);
    const upload = (type:string, index:number) => api.uploadSharedDocument(applicationId, sellerAccessToken, type,
      new File([new Uint8Array([137,80,78,71,13,10,26,10,index])], 'synthetic.png', {type:'image/png'}));
    const original = await upload('SHOP_FRONT_PHOTO',1);
    await upload('GST_CERTIFICATE',2);
    await upload('FSSAI_CERTIFICATE',3);
    const submitted = await api.submitSharedApplication(applicationId,sellerAccessToken);
    // The service test covers the intervening admin review and reopening.
    const replacement = await upload('SHOP_FRONT_PHOTO',4);
    return {original, submitted, replacement};
  },{client,details});
  expect(result.submitted.status).toBe('SUBMITTED');
  expect(result.replacement.documentId).not.toBe(result.original.documentId);
  expect(result.replacement.verificationStatus).toBe('PENDING');
  expect(calls).toEqual(['/api/v1/seller-applications/self', ...Array(3).fill(app+'/documents'),app+'/submit',app+'/documents']);
  expect(denied).toEqual([]);
});
