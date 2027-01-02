import { test, expect } from '@playwright/test';

for (const amounts of [[17], [-3], [0], [3, -3], []]) {
  test('issued month separates remaining sources ' + JSON.stringify(amounts), async ({ page }, info) => {
    await page.setViewportSize({width: 390, height: 844});
    const writes: string[] = [];
    const total = amounts.reduce((sum, amount) => sum + amount, 0);
    await page.route('**/api/**', route => {
      const request = route.request();
      const url = new URL(request.url());
      if (request.method() !== 'GET') {
        writes.push(request.method());
        return route.abort();
      }
      if (url.pathname.endsWith('/sellers')) return route.fulfill({json: ['S','T'].map(SELLER_ID => ({SELLER_ID, STORE_NAME: SELLER_ID}))});
      if (!url.pathname.endsWith('/invoices/preview')) return route.abort();
      // Keep returning the original context after the selection changes.
      return route.fulfill({json: {
        sellerId: 'S', storeName: 'Demo', periodStart: '2024-01-01', periodEnd: '2024-01-31',
        currency: 'INR', previewRevision: 'a'.repeat(64), taxAmount: null, canIssue: false,
        existingInvoice: {INVOICE_ID: 'issued-S', TOTAL_AMOUNT: 2, STATUS: 'PAID'},
        subtotal: total, totalAmount: total, lineCount: amounts.length,
        lines: amounts.map((LINE_AMOUNT, i) => ({LINE_AMOUNT, SOURCE_ID: 'source-'+i,
          SOURCE_TYPE: LINE_AMOUNT < 0 ? 'COMMISSION_REVERSAL' : 'DELIVERY_CHARGE', ORDER_ID: 'order-'+i})),
      }});
    });
    await page.goto('/e2e/local/fixtures/fee-review.html');
    await page.getByText('Search sellers',{exact:true}).click();
    const seller = page.getByLabel('Select seller');
    await seller.selectOption('S');
    const from = page.getByLabel('From',{exact:true});
    await from.fill('2024-01-01');
    const preview = page.getByText('Preview monthly statement',{exact:true});
    await preview.click();
    const issue = page.getByRole('button',{name:'Issue selected seller statement'});
    await expect(issue).toBeDisabled();
    await issue.scrollIntoViewIfNeeded();
    await page.screenshot({path:info.outputPath('issued.png'),fullPage:true});
    await expect(page.getByText('Issued statement issued-S · ₹2.00',{exact:true})).toBeVisible({timeout:1500});
    if (amounts.length) {
      await expect(page.getByText(/excluded from the issued statement/)).toBeVisible();
      await expect(page.getByText(/does not establish a balance due or payment/)).toBeVisible();
      const net = page.getByText('Unbilled net',{exact:true}).locator('..');
      await expect(net).toContainText((total < 0 ? '-' : '')+'₹'+Math.abs(total).toFixed(2));
      for (const i of amounts.keys()) await expect(page.getByText('source-'+i,{exact:true})).toBeVisible();
    } else {
      await expect(page.getByText(/No unbilled sources returned/)).toBeVisible();
      await expect(page.getByText('Unbilled net')).toHaveCount(0);
    }
    await from.fill('2024-02-01');
    await expect(issue).toHaveCount(0);
    await preview.click();
    await expect(page.getByRole('alert')).toContainText('Invalid statement');
    await from.fill('2024-01-01');
    await seller.selectOption('T');
    await preview.click();
    await expect(page.getByRole('alert')).toContainText('Invalid statement');
    await expect(page.getByText(/issued-S/)).toHaveCount(0);
    await expect(issue).toHaveCount(0);
    expect(writes).toEqual([]);
  });
}
