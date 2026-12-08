import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { test } from 'node:test';

const result = spawnSync(process.execPath, ['scripts/cleanup-inventory-audit.mjs'], {
  cwd: process.cwd(),
  encoding: 'utf8',
});

test('cleanup inventory parser matches the reviewed controller and route baseline', () => {
  assert.equal(result.status, 0, result.stderr || result.stdout);
  assert.ok(result.stdout.includes('PASS — 41 controllers, 287 mapping declarations, 289 expanded method/path operations,'));
});

test('route manifest expands class prefixes and multi-path mappings', () => {
  assert.ok(result.stdout.includes('| POST | `/auth/send-otp` | `AuthController.'));
  assert.ok(result.stdout.includes('| GET | `/health/ready` | `HealthController.'));
  assert.ok(result.stdout.includes('| GET | `/registration/otp-settings` | `SellerRegistrationOtpConfigController.'));
  assert.doesNotMatch(result.stdout, /method name unresolved/);
  assert.ok(!result.stdout.includes('| POST | `/sellers/register` | `SellerController.registerSeller` |'));
});

test('controller and route consumer/security/test crosswalk covers the full inventory', () => {
  assert.ok(result.stdout.includes('Controllers reconciled: **41/41**'));
  assert.ok(result.stdout.includes('Route rows linked to controller crosswalk: **289/289**'));
  assert.ok(result.stdout.includes('C2 operation-level contract matrix rows reconciled: **289/289**'));
  assert.ok(result.stdout.includes('Frontend domain API modules inventoried: **18/18**'));
});

test('persisted route manifest is complete and unique', () => {
  const rows = result.stdout.split('\n').filter(line => {
    const methodRow = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'].some(method => line.startsWith('| ' + method + ' |'));
    return methodRow && line.split('|').length === 5;
  });
  assert.equal(rows.length, 289);
  const routeKeys = rows.map(line => {
    const columns = line.split('|').map(value => value.trim());
    return columns[1] + ' ' + columns[2].replaceAll('`', '');
  });
  assert.equal(new Set(routeKeys).size, 289);
});
