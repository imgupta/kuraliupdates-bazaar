import assert from 'node:assert/strict';
import fs from 'node:fs';
import { spawnSync } from 'node:child_process';
import { test } from 'node:test';

const result = spawnSync(process.execPath, ['scripts/cleanup-static-inventory.mjs'], {
  cwd: process.cwd(),
  encoding: 'utf8',
  maxBuffer: 10 * 1024 * 1024,
});
const marker = 'C1 static inventory report';
const reportStart = result.stdout.indexOf('{', result.stdout.indexOf(marker));
const report = reportStart >= 0 ? JSON.parse(result.stdout.slice(reportStart)) : null;

test('C1 static inventory script emits a complete machine-readable report', () => {
  assert.equal(result.status, 0, result.stderr || result.stdout);
  assert.ok(report);
  assert.ok(report.scannedFiles > 0);
  assert.ok(report.typescriptFiles > 0);
  assert.ok(Number.isInteger(report.typescriptAnyKeywordCount));
  assert.ok(Number.isInteger(report.exportedDeclarationCount));
  assert.ok(Number.isInteger(report.sourceCommentsScanned));
});

test('C1 static inventory reports comment markers and configuration references', () => {
  assert.ok(report);
  for (const markerName of ['TODO', 'FIXME', 'HACK', 'XXX', 'PR-history marker', 'legacy', 'deprecated', 'fallback', 'compatibility']) {
    assert.ok(Number.isInteger(report.commentMarkerCounts[markerName]));
  }
  assert.ok(Array.isArray(report.configurationKeys));
  assert.ok(Array.isArray(report.featureFlagCandidates));
});

test('C1 dependency scan inventories direct packages without auto-deleting candidates', () => {
  assert.ok(report);
  assert.ok(report.directDependencies.length > 0);
  assert.ok(Array.isArray(report.noStaticImportDependencyCandidates));
  assert.ok(report.noStaticImportDependencyCandidates.every(name => !name.startsWith('@types/')));
  assert.ok(report.limitations.some(item => item.includes('manual review')));
  assert.match(result.stdout, new RegExp(marker));
});

test('C1 inventory and static audit regressions remain wired into pull-request CI', () => {
  const workflow = fs.readFileSync('.github/workflows/e2e-login.yml', 'utf8');
  assert.match(workflow, /run: bun run quality:cleanup\b/);
  assert.match(workflow, /run: node --test tests\/cleanupInventoryAudit\.test\.mjs/);
  assert.match(workflow, /run: bun run quality:cleanup:static\b/);
  assert.match(workflow, /run: node --test tests\/cleanupStaticInventory\.test\.mjs/);
});
