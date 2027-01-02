import { test, expect, type Page } from '@playwright/test';

async function start(page: Page, width: number, enabled: boolean) {
  await page.setViewportSize({ width, height: 844 });
  await page.emulateMedia({ reducedMotion: 'reduce' });
  let lastQuery: URLSearchParams | null = null;
  await page.route('**/api/v1/admin/diagnostics*', route => {
    if (route.request().method() !== 'GET') return route.abort();
    const url = new URL(route.request().url());
    const preset = url.searchParams.get('preset');
    if (!preset) return route.fulfill({ json: {
      checkedAt: '2027-01-02T00:00:00Z', database: { status: 'UP', schema: 'ADMIN' },
      identityCheck: { currentAdminAccountPresent: true }, tableCounts: {}, tableCountErrors: [],
      migrations: { historyStatus: 'OK', v13Status: 'NOT_FOUND', latest: [] },
      readOnly: true, databaseWorkspaceEnabled: enabled,
    } });
    lastQuery = url.searchParams;
    if (!enabled || !['FIXTURE_PROFILES', 'SCHEMA_SUMMARY', 'TABLE_INVENTORY', 'TABLE_COLUMNS'].includes(preset))
      return route.fulfill({ status: 403, json: {message: 'Database query unavailable'} });
    if (preset === 'TABLE_INVENTORY')
      return route.fulfill({ status: 503, json: {message: 'Database diagnostic query did not complete'} });
    const result = preset === 'TABLE_COLUMNS'
      ? { columns: ['Column', 'Type'], rows: [['USER_ID', 'VARCHAR2']] }
      : { columns: ['Profile', 'Total'], rows: [['BUYER', 1], ['SELLER', 1], ['RIDER', 1], ['DAILY_HELP', 1]] };
    return route.fulfill({ json: { queryResult: {
      preset, ...result, truncated: false, limit: 100, readOnly: true, checkedAt: '2027-01-02T00:00:00Z',
    } } });
  });
  await page.goto('/e2e/local/fixtures/database-workspace.html');
  await expect(page.getByRole('heading', { name: 'Database Diagnostics' })).toBeVisible();
  return () => lastQuery;
}

for (const width of [320, 390, 1280]) test('bounded database presets at ' + width, async ({ page }) => {
  const getQuery = await start(page, width, true);
  const workspace = page.getByRole('region', { name: 'Database workspace' });
  await expect(workspace).toBeVisible();
  const run = workspace.getByRole('button', { name: 'Run query' });
  expect((await run.boundingBox())!.height).toBeGreaterThanOrEqual(44);
  await run.click();
  await expect(workspace.getByText('4 results')).toBeVisible();
  expect(getQuery()?.get('preset')).toBe('FIXTURE_PROFILES');
  await workspace.getByLabel('Diagnostic query').selectOption('TABLE_COLUMNS');
  await workspace.getByLabel('Table name').fill('USERS; DELETE');
  await expect(run).toBeDisabled();
  await workspace.getByLabel('Table name').fill('USERS');
  await run.click();
  await expect(workspace.getByText('USER_ID')).toBeVisible();
  expect(getQuery()?.get('preset')).toBe('TABLE_COLUMNS');
  expect(getQuery()?.get('table')).toBe('USERS');
  await workspace.getByLabel('Diagnostic query').selectOption('TABLE_INVENTORY');
  await run.click();
  await expect(workspace.getByRole('alert')).toHaveText('Database diagnostic query did not complete');
  await expect(workspace.getByText('USER_ID')).toHaveCount(0);
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(width);
});

test('disabled workspace is not exposed and does not query', async ({ page }) => {
  const getQuery = await start(page, 390, false);
  await expect(page.getByText('Database: UP')).toBeVisible();
  await expect(page.getByRole('region', { name: 'Database workspace' })).toHaveCount(0);
  expect(getQuery()).toBeNull();
});
