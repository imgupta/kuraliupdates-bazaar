import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const register = JSON.parse(fs.readFileSync(new URL('../docs/oracle-historical-table-register.json', import.meta.url), 'utf8'));
test('historical Oracle register accounts for every observed table exactly once', () => {
  assert.equal(register.expectedCount, 102);
  assert.equal(register.rows.length, register.expectedCount);
  assert.equal(new Set(register.rows.map(row => row.name)).size, register.expectedCount);
  for (const row of register.rows) {
    assert.ok(row.name);
    assert.ok(row.evidence);
    assert.ok(['retained_application', 'retained_pending_external_dependency_verification', 'oracle_tooling', 'flyway_metadata'].includes(row.classification));
  }
});
test('unverified billing candidates are never silently classified as obsolete', () => {
  const pending = register.rows.filter(row => row.classification === 'retained_pending_external_dependency_verification').map(row => row.name).sort();
  assert.deepEqual(pending, ['SELLER_AI_USAGE_LEDGER', 'SELLER_BILLING_CAMPAIGNS']);
});
