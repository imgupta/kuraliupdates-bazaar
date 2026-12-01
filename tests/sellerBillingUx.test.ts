import assert from 'node:assert/strict';
import test from 'node:test';
import {
  createSellerBillingActions,
  formatSellerBillingMoney,
  sellerBillingStatusTone,
  type SellerBillingData,
  type SellerTopupPayload,
} from '../src/features/seller/sellerBillingActions';

const okJson = (value: unknown) => new Response(JSON.stringify(value), { status: 200, headers: { 'Content-Type': 'application/json' } });
const failedJson = (value: unknown, status = 400) => new Response(JSON.stringify(value), { status, headers: { 'Content-Type': 'application/json' } });

test('seller billing read action uses the existing seller billing endpoint and no-store cache', async () => {
  const calls: Array<{ input: string; init?: RequestInit }> = [];
  const payload = { outstandingAmount: 125, availableCredit: 50 } as SellerBillingData;
  const actions = createSellerBillingActions(async (input, init) => {
    calls.push({ input, init });
    return okJson(payload);
  }, 'https://api.example.test/api/v1', () => ({ Authorization: 'Bearer fake-token' }));
  assert.deepEqual(await actions.loadBilling(), payload);
  assert.equal(calls.length, 1);
  assert.equal(calls[0].input, 'https://api.example.test/api/v1/sellers/me/billing');
  assert.equal(calls[0].init?.cache, 'no-store');
  assert.equal((calls[0].init?.headers as Record<string, string>).Authorization, 'Bearer fake-token');
});

test('seller top-up action sends the unchanged amount, method, reference and note to the existing endpoint', async () => {
  const calls: Array<{ input: string; init?: RequestInit }> = [];
  const payload: SellerTopupPayload = { amount: 250, method: 'UPI', reference: 'UTR123456', note: 'May top-up' };
  const actions = createSellerBillingActions(async (input, init) => {
    calls.push({ input, init });
    return okJson({ message: 'Submitted' });
  }, 'https://api.example.test/api/v1', () => ({ Authorization: 'Bearer fake-token' }));
  assert.deepEqual(await actions.submitTopup(payload), { message: 'Submitted' });
  assert.equal(calls[0].input, 'https://api.example.test/api/v1/sellers/me/prepaid-topups');
  assert.equal(calls[0].init?.method, 'POST');
  assert.deepEqual(JSON.parse(String(calls[0].init?.body)), payload);
});

test('seller billing read action propagates an API failure for the UI retry state', async () => {
  const actions = createSellerBillingActions(async () => failedJson({ message: 'Billing unavailable' }, 503),
    'https://api.example.test/api/v1', () => ({ Authorization: 'Bearer fake-token' }));
  await assert.rejects(actions.loadBilling(), /Billing unavailable/);
});

test('seller top-up action propagates a rejected submission and does not report success', async () => {
  const actions = createSellerBillingActions(async () => failedJson({ detail: 'Reference already used' }, 409),
    'https://api.example.test/api/v1', () => ({ Authorization: 'Bearer fake-token' }));
  await assert.rejects(actions.submitTopup({ amount: 100, method: 'UPI', reference: 'DUPLICATE', note: '' }), /Reference already used/);
});

test('invoice download action returns a PDF blob and reports a failed download', async () => {
  const pdf = new Blob(['synthetic-pdf'], { type: 'application/pdf' });
  const actions = createSellerBillingActions(async input => {
    assert.equal(input, 'https://api.example.test/api/v1/sellers/me/billing/invoices/invoice%2F1/pdf');
    return new Response(pdf, { status: 200 });
  }, 'https://api.example.test/api/v1', () => ({ Authorization: 'Bearer fake-token' }));
  const result = await actions.downloadInvoice('invoice/1');
  assert.equal(result.type, 'application/pdf');

  const failing = createSellerBillingActions(async () => failedJson({ message: 'PDF not available' }, 404),
    'https://api.example.test/api/v1', () => ({ Authorization: 'Bearer fake-token' }));
  await assert.rejects(failing.downloadInvoice('missing'), /PDF not available/);
});

test('billing money and status labels are presentation-only helpers', () => {
  assert.equal(formatSellerBillingMoney(1250), '₹1,250.00');
  assert.match(sellerBillingStatusTone('VERIFIED'), /emerald/);
  assert.match(sellerBillingStatusTone('PENDING'), /amber/);
  assert.match(sellerBillingStatusTone('OVERDUE'), /rose/);
});

test('seller billing workspace prioritizes payable and credit while retaining the existing data sections', async () => {
  const { readFileSync } = await import('node:fs');
  const component = readFileSync(new URL('../src/components/Seller/SellerBillingWorkspace.tsx', import.meta.url), 'utf8');
  assert.match(component, /Amount due to KuraliUpdates/);
  assert.match(component, /Available prepaid credit/);
  assert.match(component, /Account summary/);
  assert.match(component, /Charges by order/);
  assert.match(component, /Prepaid top-up history/);
  assert.match(component, /Monthly KuraliUpdates commercial statements/);
  assert.match(component, /Commercial statement · Not a GST\\/tax invoice/);
  assert.match(component, /Credit notes/);
  assert.match(component, /Debit notes/);
  assert.match(component, /downloadRetryInvoiceId \? 'Retry PDF download' : 'Refresh data'/);
  assert.match(component, /if \(retryInvoice\) void downloadInvoice\(retryInvoice\)/);
  assert.match(component, /createSellerBillingActions/);
  assert.doesNotMatch(component, /\bany\b/);
});
