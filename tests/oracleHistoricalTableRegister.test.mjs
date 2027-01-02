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
  const forward = JSON.parse(fs.readFileSync(new URL('../docs/oracle-forward-table-owners.json', import.meta.url), 'utf8'));
  assert.deepEqual(actual, [...expected, ...forward.map(row => row.name)].sort());
  assert.deepEqual(report.ownerErrors, []);
  assert.deepEqual(report.tablesWithMultipleCreateSites, []);
  assert.deepEqual(report.nonFlywaySqlResources, []);
  assert.equal(report.checks.historicalCreateSetMatches, true);
  assert.equal(report.checks.sqlInitializationDisabled, true);
});

test('source audit rejects CREATE drift and alternative runtime SQL initialization', () => {
  const { fixture, resources } = makeFixture();
  try {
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


function makeFixture() {
  const fixture = fs.mkdtempSync(path.join(os.tmpdir(), 'ku-schema-audit-'));
  try {
    for (const relative of ['scripts/audit-schema-ownership.mjs', 'docs/oracle-historical-table-register.json', 'docs/oracle-forward-table-owners.json',
      'backend-java-spring/pom.xml', 'backend-java-spring/src/main']) {
      const destination = path.join(fixture, relative);
      fs.mkdirSync(path.dirname(destination), { recursive: true });
      fs.cpSync(path.join(repositoryRoot, relative), destination, { recursive: true });
    }
    const resources = path.join(fixture, 'backend-java-spring/src/main/resources');
    return { fixture, resources };
  } catch (error) {
    fs.rmSync(fixture, { recursive: true, force: true });
    throw error;
  }
}

test('forward declarations bind each new table to one exact post-baseline migration', () => {
  const { fixture, resources } = makeFixture();
  try {
    const owner = { name: 'KU_TEST_EVENT', version: '901', migration: 'V901__test_event.sql', purpose: 'Synthetic audit fixture' };
    const registry = path.join(fixture, 'docs/oracle-forward-table-owners.json');
    const previous = JSON.parse(fs.readFileSync(registry, 'utf8'));
    const check = (...entries) => {
      fs.writeFileSync(registry, JSON.stringify([...previous, ...entries]));
      return runAudit(fixture, ['--check']);
    };
    const reject = (result, message) => {
      assert.notEqual(result.status, 0);
      assert.match(result.stderr, message);
    };
    const ddl = 'CREATE TABLE KU_TEST_EVENT (ID NUMBER);';
    fs.writeFileSync(path.join(resources, 'db/migration', owner.migration), ddl);
    reject(check(), /outside historical register: .*KU_TEST_EVENT/);
    const accepted = check(owner);
    assert.equal(accepted.status, 0, accepted.stderr);
    reject(check({ ...owner, version: '902' }), /Invalid forward table declaration/);
    reject(check({ ...owner, migration: 'V901__wrong.sql' }), /mismatched forward CREATE owner/);
    reject(check({ ...owner, name: 'KU_ABSENT' }), /mismatched forward CREATE owner: KU_ABSENT/);
    reject(check(owner, owner), /Duplicate or historical forward table/);
    reject(check(owner, { ...owner, name: 'ORDERS' }), /Duplicate or historical forward table: ORDERS/);
    reject(check({ ...owner, version: '78', migration: 'V78__old.sql' }), /Invalid forward table declaration/);
    fs.writeFileSync(path.join(resources, 'db/migration/V902__duplicate.sql'), ddl);
    reject(check(owner), /multiple migration CREATE owners: KU_TEST_EVENT/);
  } finally {
    fs.rmSync(fixture, { recursive: true, force: true });
  }
});

test('V14 must own both negotiation tables even when the table set and version coverage match', () => {
  const { fixture, resources } = makeFixture();
  try {
    const java = path.resolve(resources, '../java/db/migration');
    const owner = path.join(java, 'V14__NegotiationChatSchema.java');
    // Simulate misplaced CREATEs only in the disposable copy. V14 still exists.
    fs.renameSync(owner, path.join(java, 'V901__MovedNegotiation.java'));
    fs.writeFileSync(owner, 'package db.migration; class V14__NegotiationChatSchema {}\n');
    const result = runAudit(fixture, ['--check']);
    assert.equal(result.status, 1, result.stderr);
    assert.match(result.stderr, /V14__NegotiationChatSchema\.java.*NEGOTIATION_CHATS, CHAT_MESSAGES/);
  } finally {
    fs.rmSync(fixture, { recursive: true, force: true });
  }
});
