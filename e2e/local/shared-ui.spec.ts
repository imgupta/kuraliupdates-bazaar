import { expect, test } from '@playwright/test';

const fixture = '/e2e/local/fixtures/shared-ui.html';

test('modal contains focus, skips ineligible controls and restores nested openers', async ({ page }) => {
  await page.goto(fixture);
  const opener = page.getByRole('button', { name: 'Open modal', exact: true });
  await opener.click();
  const modal = page.getByRole('dialog', { name: 'Sample modal' });
  const close = modal.getByRole('button', { name: 'Close', exact: true });
  const nested = modal.getByRole('button', { name: 'Open nested sheet' });
  await expect(close).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(modal.getByRole('button', { name: 'Visible action' })).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(modal.getByRole('radio', { name: 'Option two' })).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(nested).toBeFocused();
  await page.keyboard.press('Tab');
  await expect(close).toBeFocused();
  await page.keyboard.press('Shift+Tab');
  await expect(nested).toBeFocused();
  await opener.focus();
  await expect(close).toBeFocused();
  await nested.click();
  const sheet = page.getByRole('dialog', { name: 'Sample sheet' });
  await expect(sheet.getByRole('button', { name: 'Close', exact: true })).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(sheet).toHaveCount(0);
  await expect(nested).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(modal).toHaveCount(0);
  await expect(opener).toBeFocused();
});

test('tabs use a single tab stop, skip disabled tabs and link the selected panel', async ({ page }) => {
  await page.goto(fixture);
  const first = page.getByRole('tab', { name: 'First' });
  const last = page.getByRole('tab', { name: 'Last' });
  await expect(first).toHaveAttribute('tabindex', '0');
  await expect(last).toHaveAttribute('tabindex', '-1');
  await expect(first).toHaveAttribute('aria-controls', 'panel-first');
  await first.focus();
  await page.keyboard.press('ArrowRight');
  await expect(last).toBeFocused();
  await expect(last).toHaveAttribute('aria-selected', 'true');
  await expect(page.getByRole('tabpanel', { name: 'Last' })).toBeVisible();
  await expect(first).toHaveAttribute('tabindex', '-1');
  await page.keyboard.press('Home');
  await expect(first).toBeFocused();
  await page.keyboard.press('End');
  await expect(last).toBeFocused();
  await page.keyboard.press('ArrowRight');
  await expect(first).toBeFocused();
});

test('field descriptions and invalid state preserve existing references; buttons still submit forms', async ({ page }) => {
  await page.goto(fixture);
  const input = page.getByRole('textbox', { name: 'Name' });
  await expect(input).toHaveAccessibleDescription('Existing help Field help');
  await page.getByRole('button', { name: 'Toggle error' }).click();
  await expect(input).toHaveAttribute('aria-invalid', 'true');
  await expect(input).toHaveAccessibleDescription('Existing help Name is required');
  await expect(page.getByRole('alert')).toHaveText('Name is required');
  await page.getByRole('button', { name: 'Toggle error' }).click();
  await expect(input).not.toHaveAttribute('aria-invalid', 'true');
  await expect(input).toHaveAccessibleDescription('Existing help Field help');
  await page.getByRole('button', { name: 'Submit form' }).click();
  await expect(page.getByText('Form submitted')).toBeVisible();
});

test('shared control tokens, narrow layout, caller override and reduced motion work in the browser', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 568 });
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await page.goto(fixture);
  const icon = page.getByRole('button', { name: 'Icon action' });
  const box = await icon.boundingBox();
  expect(box?.width ?? 0).toBeGreaterThanOrEqual(44);
  expect(box?.height ?? 0).toBeGreaterThanOrEqual(44);
  const primary = page.getByRole('button', { name: 'Open modal', exact: true });
  await expect(primary).toHaveCSS('background-color', 'rgb(2, 6, 23)');
  await primary.focus();
  await expect(primary).toHaveCSS('outline-color', 'rgb(180, 83, 9)');
  await expect(primary).toHaveCSS('outline-width', '2px');
  await expect(page.getByRole('button', { name: 'Caller style override' })).toHaveCSS('background-color', 'rgb(255, 255, 255)');
  expect(await primary.evaluate(element => parseFloat(getComputedStyle(element).transitionDuration))).toBeLessThanOrEqual(0.001);
  expect(await page.getByTestId('skeleton').locator('div').evaluate(element => getComputedStyle(element).animationName)).toBe('none');
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(320);
  await page.getByRole('button', { name: 'Open sheet', exact: true }).click();
  const sheet = page.getByRole('dialog', { name: 'Sample sheet' });
  const sheetBox = await sheet.boundingBox();
  expect(sheetBox?.width ?? 999).toBeLessThanOrEqual(320);
  expect(sheetBox?.height ?? 999).toBeLessThanOrEqual(568);
  await expect(sheet.getByRole('button', { name: 'Close' })).toBeFocused();
  for (const width of [390, 768, 1280]) {
    await page.setViewportSize({ width, height: 800 });
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
    const resized = await sheet.boundingBox();
    expect(resized?.width ?? 9999).toBeLessThanOrEqual(width);
    if (width >= 768) expect(resized?.x ?? 0).toBeGreaterThan(0);
  }
});

test('toast uses appropriate live semantics and an older timer cannot dismiss its replacement', async ({ page }) => {
  await page.clock.install();
  await page.goto(fixture);
  await page.getByRole('button', { name: 'First toast' }).click();
  await expect(page.getByRole('status')).toHaveText('First message');
  await expect(page.getByRole('status')).toHaveAttribute('aria-live', 'polite');
  await page.clock.fastForward(3000);
  await page.getByRole('button', { name: 'Second toast' }).click();
  await expect(page.getByRole('alert')).toHaveText('Second message');
  await expect(page.getByRole('alert')).toHaveAttribute('aria-live', 'assertive');
  await page.clock.fastForward(1100);
  await expect(page.getByRole('alert')).toHaveText('Second message');
  await page.clock.fastForward(3000);
  await expect(page.getByRole('alert')).toHaveCount(0);
});
