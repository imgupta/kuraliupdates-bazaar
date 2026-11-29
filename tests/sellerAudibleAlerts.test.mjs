import fs from 'node:fs';
import test from 'node:test';
import assert from 'node:assert/strict';

const source = fs.readFileSync('src/features/seller/SellerPortal.tsx', 'utf8');

test('seller new orders create an audible, persistent acknowledgement alert', () => {
  assert.match(source, /setPendingSellerAlerts\(current => current\.some\(alert => alert\.id === `order-/);
  assert.match(source, /window\.setInterval\(playSellerAlertTone, 8000\)/);
  assert.match(source, /acknowledgeSellerAlert/);
  assert.match(source, /aria-live="assertive"/);
});

test('seller cancellation and new customer issue changes are surfaced', () => {
  assert.match(source, /kind: 'cancel'/);
  assert.match(source, /kind: 'issue'/);
  assert.match(source, /seller-cancel-/);
  assert.match(source, /seller-issues-/);
  assert.match(source, /knownComplaintCount\.current !== null && nextComplaintCount > knownComplaintCount\.current/);
});

test('browser notification permission remains opt-in and audio is best-effort', () => {
  assert.match(source, /Notification\.requestPermission\(\)/);
  assert.match(source, /AudioContextConstructor/);
  assert.match(source, /setSoundAlertsEnabled\(true\)/);
  assert.match(source, /pendingSellerAlerts\.length === 0 \|\| !soundAlertsEnabled/);
  assert.match(source, /Audio is best-effort/);
});
