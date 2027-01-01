import {test, expect} from '@playwright/test';

test('review distinguishes bounded results, concurrent evidence issues and unavailable data', async ({page}) => {
  const codes = ['TAX_REVIEW_REQUIRED','COMMISSION_BASIS_UNCONFIGURED','ORDER_TOTAL_MISMATCH','MISSING_FINANCIAL_SNAPSHOT'];
  let invalid = false;
  await page.route('**/api/**', r => {
    const path = new URL(r.request().url()).pathname;
    if (r.request().method() !== 'GET') return r.abort();
    if (path.endsWith('/sellers')) return r.fulfill({json:[{SELLER_ID:'S', STORE_NAME:'Fixture'}]});
    if (path.endsWith('/S/orders')) return r.fulfill({json:{items:[],total:0}});
    if (path.endsWith('/S/summary')) return r.fulfill({json:{MISSING_SNAPSHOT_COUNT:0}});
    if (path.endsWith('/S/issues')) return r.fulfill({json:invalid ? {} : Array.from({length:500},(_,i)=>({
      ORDER_ID:'O'+i, ISSUE_CODE:codes[i%4], ISSUE_DESCRIPTION:'Review evidence',
      TAX_STATUS:'UNCONFIGURED', COMMISSION_BASIS_STATUS:'UNCONFIGURED'
    }))});
    return r.abort();
  });
  await page.goto('/e2e/local/fixtures/fee-review.html');
  await page.getByText('Search sellers',{exact:true}).click();
  await page.getByLabel('Select seller').selectOption('S');
  const load = page.getByText('Load reconciliation',{exact:true});
  await load.click();
  await expect(page.getByText(/first 500 issues/)).toBeVisible();
  for (const [i,code] of codes.entries()) await expect(page.getByText(code+' · O'+i,{exact:true})).toBeVisible();
  await expect(page.getByText('Commission basis requires review').first()).toBeVisible();
  await expect(page.getByText('Tax review · UNCONFIGURED').first()).toBeVisible();
  invalid = true;
  await load.click();
  await expect(page.getByRole('alert')).toContainText('Review issues unavailable');
  await expect(page.getByText(/No issues returned/)).toHaveCount(0);
});

test('monthly preview cannot follow seller or filter changes or invalid amounts', async ({page}) => {
  let amount: unknown = 2;
  let seller = 'S';
  let writes = 0;
  let release!: () => void;
  const gate = new Promise<void>(resolve => { release = resolve; });
  await page.route('**/api/**', async r => {
    const url = new URL(r.request().url());
    if (r.request().method() !== 'GET') {
      writes++;
      expect(url.pathname).toContain('/sellers/T/invoices');
      expect(url.searchParams.get('previewRevision')).toBe('a'.repeat(64));
      return r.fulfill({status:409,json:{message:'Statement changed during issue.'}});
    }
    if (url.pathname.endsWith('/sellers')) return r.fulfill({json:['S','T'].map(SELLER_ID=>({SELLER_ID,STORE_NAME:SELLER_ID}))});
    const periodStart = url.searchParams.get('periodStart');
    if (!periodStart) return r.abort();
    await gate;
    const end = new Date(periodStart);
    end.setUTCMonth(end.getUTCMonth()+1,0);
    return r.fulfill({json:{sellerId:seller,previewRevision:'a'.repeat(64),periodStart,periodEnd:end.toISOString().slice(0,10),currency:'INR',
      lineCount:1,lines:[{SOURCE_TYPE:'COMMISSION',SOURCE_ID:'A',LINE_AMOUNT:amount}],subtotal:amount,
      totalAmount:amount,taxAmount:null,existingInvoice:null,canIssue:true}});
  });
  await page.goto('/e2e/local/fixtures/fee-review.html');
  await page.getByText('Search sellers',{exact:true}).click();
  const select = page.getByLabel('Select seller');
  await select.selectOption('S');
  const load = page.getByText('Preview monthly statement',{exact:true});
  const issue = page.getByText('Issue selected seller statement',{exact:true});
  await load.click();
  await expect(select).toBeDisabled();
  await expect(page.getByLabel('Payment status')).toBeDisabled();
  release();
  await expect(issue).toBeEnabled();
  await page.getByLabel('Payment status').selectOption('PAID');
  await expect(issue).toHaveCount(0,{timeout:1500});
  await select.selectOption('T');
  await load.click();
  await expect(page.getByRole('alert')).toContainText('Invalid statement');
  seller='T';
  for (amount of [' ',true,'NaN',null,'2.345']) {
    await load.click();
    await expect(page.getByRole('alert')).toContainText('Invalid statement');
    await expect(issue).toHaveCount(0);
  }
  amount=2;
  await load.click();
  await expect(issue).toBeEnabled();
  amount=3;
  page.on('dialog', dialog=>dialog.accept());
  await issue.click();
  await expect(page.getByRole('alert')).toContainText('changed');
  expect(writes).toBe(0);
  await load.click();
  await issue.click();
  await expect(page.getByRole('alert')).toContainText('changed during issue');
  await expect(issue).toHaveCount(0);
  expect(writes).toBe(1);
});
