import { expect, test } from '@playwright/test';

const fixture = '/e2e/local/fixtures/buyer-search.html';

for (const width of [320, 390, 768, 1280]) {
  test(`catalogue search at ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: width === 320 ? 568 : 844 });
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await page.goto(fixture);
    const input = page.getByRole('combobox', { name: 'Search products' });
    await expect(input).toBeVisible();
    const initial = (await input.boundingBox())!.width;
    await input.fill('doodh');
    await expect(input.locator('..')).toHaveCSS('transition-property', 'none');
    expect((await input.boundingBox())!.width).toBe(initial + (width < 640 ? 16 : 0));
    const results = page.getByRole('option');
    await expect(results).toHaveCount(6);
    await expect(results.first()).toContainText('Milk 1');
    await input.press('ArrowUp');
    await expect(results.last()).toBeInViewport({ ratio: 0.95 });
    await expect(results.last()).toHaveAttribute('aria-selected', 'true');
    await expect(input).toHaveAttribute('aria-activedescendant', (await results.last().getAttribute('id'))!);
    await input.press('Escape');
    await expect(input).toHaveValue('doodh');
    await expect(input).toHaveAttribute('aria-expanded', 'false');
    await input.press('ArrowDown');
    await input.press('Enter');
    await expect(input).toHaveValue('Milk 1');
    await expect(input).toBeFocused();
    await expect(results).toHaveCount(0);
    await input.press('Tab');
    const clear = page.getByRole('button', { name: 'Clear search' });
    await expect(clear).toBeFocused();
    expect((await clear.boundingBox())!.width).toBeGreaterThanOrEqual(44);
    await clear.press('Enter');
    await expect(input).toBeFocused();
    await expect(input).toHaveValue('');
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(width);
  });
}

test.describe('touch', () => {
  test.use({ hasTouch: true, viewport: { width: 390, height: 844 } });
  test('tap a suggestion and keep Daily Help independent', async ({ page }) => {
    await page.goto(fixture);
    const input = page.getByRole('combobox');
    await input.tap();
    await input.fill('Milk');
    await page.getByRole('option').nth(1).tap();
    await expect(input).toHaveValue('Milk 2');
    await page.goto(fixture + '?daily');
    await page.getByLabel('Search Daily Help services').fill('Milk');
    await expect(page.getByRole('listbox')).toHaveCount(0);
  });
});

test('editing discards a stale selection and tabbing dismisses without committing', async ({ page }) => {
  await page.goto(fixture);
  const input = page.getByRole('combobox');
  await input.fill('Milk');
  await input.press('ArrowDown');
  await input.fill('Milk 3');
  await expect(input).not.toHaveAttribute('aria-activedescendant');
  await expect(page.getByRole('option')).toHaveCount(1);
  await input.press('Tab');
  await expect(page.getByRole('listbox')).toHaveCount(0);
  await expect(input).toHaveValue('Milk 3');
  await input.fill('unknown');
  await expect(input).toHaveAttribute('aria-expanded', 'false');
  await expect(input).not.toHaveAttribute('aria-controls');
});

for (const width of [320, 390, 768, 1280]) {
  test(`marketplace selection preserves layout at ${width}px`, async ({ page }) => {
    await page.setViewportSize({ width, height: width === 320 ? 568 : 844 });
    const reduced = width === 320 || width === 768;
    await page.emulateMedia({ reducedMotion: reduced ? 'reduce' : 'no-preference' });
    await page.goto(fixture);
    const group = page.getByRole('group', { name: 'Marketplace' });
    const shop = group.getByRole('button', { name: 'Online Shop' });
    const help = group.getByRole('button', { name: 'Daily Help' });
    const indicator = group.locator(':scope > span[aria-hidden]');
    const input = page.getByRole('combobox');
    await expect(shop).toHaveAttribute('aria-pressed', 'true');
    await expect(indicator).toHaveCSS('transition-property', reduced ? 'none' : 'transform');
    expect(await indicator.boundingBox()).toEqual(await shop.boundingBox());
    const before = await input.boundingBox();
    expect(before!.y).toBeGreaterThanOrEqual((await group.boundingBox())!.y + (await group.boundingBox())!.height);
    await input.fill('Milk');
    await shop.click();
    await expect(input).toHaveValue('Milk');
    await shop.press('Tab');
    await expect(help).toBeFocused();
    await help.press('Space');
    await expect(help).toBeFocused();
    await expect(help).toHaveAttribute('aria-pressed', 'true');
    await expect(shop).toHaveAttribute('aria-pressed', 'false');
    await expect(input).toHaveAccessibleName('Search Daily Help services');
    await expect(input).toHaveValue('');
    await expect.poll(() => indicator.boundingBox()).toEqual(await help.boundingBox());
    expect(await input.boundingBox()).toEqual(before);
    await shop.click();
    await expect.poll(() => indicator.boundingBox()).toEqual(await shop.boundingBox());
    await expect(input).toHaveAccessibleName('Search products');
  });
}
