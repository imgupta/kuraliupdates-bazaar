import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { spawnSync } from 'node:child_process';
import { test } from 'node:test';

const result = spawnSync(process.execPath, ['scripts/cleanup-inventory-audit.mjs'], {
  cwd: process.cwd(),
  encoding: 'utf8',
});

test('cleanup inventory parser matches the reviewed controller and route baseline', () => {
  assert.equal(result.status, 0, result.stderr || result.stdout);
  assert.ok(result.stdout.includes('PASS — 41 controllers, 290 mapping declarations, 292 expanded method/path operations,'));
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
  assert.ok(result.stdout.includes('Route rows linked to controller crosswalk: **292/292**'));
  assert.ok(result.stdout.includes('C2 operation-level contract matrix rows reconciled: **292/292**'));
  assert.ok(result.stdout.includes('Frontend domain API modules inventoried: **18/18**'));
});

test('persisted route manifest is complete and unique', () => {
  const rows = result.stdout.split('\n').filter(line => {
    const methodRow = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'].some(method => line.startsWith('| ' + method + ' |'));
    return methodRow && line.split('|').length === 5;
  });
  assert.equal(rows.length, 292);
  const routeKeys = rows.map(line => {
    const columns = line.split('|').map(value => value.trim());
    return columns[1] + ' ' + columns[2].replaceAll('`', '');
  });
  assert.equal(new Set(routeKeys).size, 292);
  assert.ok(routeKeys.includes('GET /buyers/me/checkout-confirmation'));
});

test('C2 operation matrix has no unresolved ownership, DTO, validation or backend-test evidence markers', () => {
  const matrix = readFileSync('docs/C2-OPERATION-CONTRACT-MATRIX.md', 'utf8');
  const lines = matrix.split(String.fromCharCode(10));
  const header = lines.find(line => line.startsWith('| Method |'));
  assert.ok(header, 'C2 operation matrix header must exist');
  const columns = header.split('|').map(value => value.trim());
  const isRouteRow = (line) => ['GET', 'POST', 'PUT', 'PATCH', 'DELETE']
    .some(method => line.startsWith('| ' + method + ' |'));
  const rows = lines.filter(isRouteRow);
  assert.equal(rows.length, 292);
  for (const name of ['Resource ownership', 'Request/response contract', 'Validation evidence', 'Backend test evidence']) {
    const index = columns.indexOf(name);
    assert.notEqual(index, -1, 'missing evidence column ' + name);
    const unresolved = rows.filter(row => /^PENDING:/i.test(row.split('|')[index]?.trim() || ''));
    assert.deepEqual(unresolved, [], name + ' must not contain unresolved PENDING markers');
  }
});

test('all ten admin order operations have isolated local browser evidence', () => {
  const matrix = readFileSync('docs/C2-OPERATION-CONTRACT-MATRIX.md', 'utf8');
  const browserTest = 'e2e/local/admin-orders.spec.ts';
  assert.ok(existsSync(browserTest), 'local admin order browser suite must exist');
  const isRouteRow = (line) => ['GET', 'POST', 'PUT', 'PATCH', 'DELETE']
    .some(method => line.startsWith('| ' + method + ' |'));
  const rows = matrix.split(String.fromCharCode(10)).filter(line => isRouteRow(line)
    && line.includes('AdminOrderController.'));
  assert.equal(rows.length, 10);
  for (const row of rows) {
    const cells = row.split('|').map(value => value.trim());
    assert.ok(cells[10].includes(browserTest), 'admin order operation missing browser evidence: ' + cells[3]);
    assert.doesNotMatch(cells[10], /^PENDING:/i, 'admin order browser evidence still pending: ' + cells[3]);
  }
});
