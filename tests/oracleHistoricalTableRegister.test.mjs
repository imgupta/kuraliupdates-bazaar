import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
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

const repositoryRoot = fileURLToPath(new URL('../', import.meta.url));
const runAudit = (root, args = []) => spawnSync(process.execPath, [
  path.join(root, 'scripts/audit-schema-ownership.mjs'), ...args,
], { cwd: root, encoding: 'utf8', maxBuffer: 4 * 1024 * 1024 });

test('migration CREATE history matches every historical application table exactly', () => {
  const result = runAudit(repositoryRoot);
  assert.equal(result.status, 0, result.stderr);
  const report = JSON.parse(result.stdout);
  const expected = register.rows.filter(row =>
    !['oracle_tooling', 'flyway_metadata'].includes(row.classification)).map(row => row.name).sort();
  const actual = report.objects.filter(row => row.createFiles.length).map(row => row.name).sort();
  assert.deepEqual(actual, expected);
  assert.deepEqual(report.tablesWithMultipleCreateSites, []);
  assert.deepEqual(report.nonFlywaySqlResources, []);
  assert.equal(report.checks.historicalCreateSetMatches, true);
  assert.equal(report.checks.sqlInitializationDisabled, true);
});

test('source audit rejects CREATE drift and alternative runtime SQL initialization', () => {
  const fixture = fs.mkdtempSync(path.join(os.tmpdir(), 'ku-schema-audit-'));
  try {
    for (const relative of ['scripts/audit-schema-ownership.mjs', 'docs/oracle-historical-table-register.json',
      'backend-java-spring/pom.xml', 'backend-java-spring/src/main']) {
      const destination = path.join(fixture, relative);
      fs.mkdirSync(path.dirname(destination), { recursive: true });
      fs.cpSync(path.join(repositoryRoot, relative), destination, { recursive: true });
    }
    const resources = path.join(fixture, 'backend-java-spring/src/main/resources');
    fs.writeFileSync(path.join(resources, 'schema-legacy.sql'), 'DROP TABLE USERS;\n');
    fs.writeFileSync(path.join(resources, 'application-extra.properties'), 'spring.sql.init.mode=always\n');
    fs.writeFileSync(path.join(resources, 'application-region.stage.properties'), 'spring.sql.init.mode=always\n');
    fs.writeFileSync(path.join(resources, 'application-other.yml'), 'spring:\n  sql:\n    init:\n      # profile override\n      mode: embedded\n');
    fs.writeFileSync(path.join(resources, 'db/migration/V999__unexpected.sql'),
      'CREATE TABLE KU_UNREGISTERED_SENTINEL (ID NUMBER);\nCREATE TABLE ORDERS (ID NUMBER);\n');
    const registerPath = path.join(fixture, 'docs/oracle-historical-table-register.json');
    const changedRegister = JSON.parse(fs.readFileSync(registerPath, 'utf8'));
    changedRegister.rows.find(row => row.name === 'SELLER_AI_USAGE_LEDGER').name = 'KU_MISSING_SENTINEL';
    fs.writeFileSync(registerPath, JSON.stringify(changedRegister));

    const result = runAudit(fixture, ['--check']);
    assert.notEqual(result.status, 0);
    assert.match(result.stderr, /Non-Flyway SQL resources must not be packaged.*schema-legacy\.sql/);
    assert.match(result.stderr, /Spring SQL initialization must remain disabled/);
    assert.match(result.stderr, /Migration CREATE tables outside historical register: .*KU_UNREGISTERED_SENTINEL/);
    assert.match(result.stderr, /Historical application tables missing from migration CREATE sites: KU_MISSING_SENTINEL/);
    assert.match(result.stderr, /Tables with multiple migration CREATE owners: ORDERS/);
    const report = JSON.parse(runAudit(fixture).stdout);
    assert.ok(report.sqlInitModeOverrides.some(item => item.mode === 'always'));
    assert.ok(report.sqlInitModeOverrides.some(item => item.path.endsWith('/application-region.stage.properties') && item.mode === 'always'));
    assert.ok(report.sqlInitModeOverrides.some(item => item.mode === 'embedded'));
  } finally {
    fs.rmSync(fixture, { recursive: true, force: true });
  }
});
