import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';

const read = (path: string) => readFileSync(new URL('../' + path, import.meta.url), 'utf8');
const java = 'backend-java-spring/src/main/java/com/kuraliupdates/bazaar/';

test('database workspace exposes only fixed read-only presets under staging root and MFA', () => {
  const service = read(java + 'service/AdminDatabaseWorkspaceService.java');
  const controller = read(java + 'controller/AdminDiagnosticsController.java');
  const security = read(java + 'security/AdminMfaFilter.java');
  assert.match(service, /KU_ADMIN_DATABASE_WORKSPACE_ENABLED:false/);
  assert.match(service, /enabled && "staging"\.equalsIgnoreCase/);
  assert.match(service, /List\.of\("FIXTURE_PROFILES", "SCHEMA_SUMMARY", "TABLE_INVENTORY", "TABLE_COLUMNS"\)/);
  assert.match(service, /ps\.setString\(1, bound\)/);
  assert.match(service, /ps\.setQueryTimeout\(TIMEOUT_SECONDS\)/);
  assert.match(service, /ps\.setMaxRows\(LIMIT \+ 1\)/);
  assert.doesNotMatch(service, /jdbc\.(update|execute)\(/);
  assert.doesNotMatch(service, /@Transactional\b/); // release read connection before mandatory independent audit
  assert.match(controller, /authService\.isRootAdminAccount\(user\)/);
  assert.match(controller, /if \(!root\) throw new ApiException\(HttpStatus\.FORBIDDEN/);
  assert.match(security, /path\.startsWith\("\/admin\/"\)/);
  assert.match(security, /adminMfaService == null \|\| !adminMfaService\.isStepUpValid/);
  assert.match(service, /audit\.recordDatabaseQuery\(actor, preset, result, status, count, truncated\)/);
});

test('UI never accepts or sends a free-form query', () => {
  const ui = read('src/features/admin/AdminDatabaseWorkspace.tsx');
  const tab = read('src/features/admin/AdminDiagnosticsTab.tsx');
  const api = read('src/services/domains/adminApi.ts');
  assert.match(tab, /diagnostics\.databaseWorkspaceEnabled === true && <AdminDatabaseWorkspace \/>/);
  assert.match(ui, /<select id="database-preset"/);
  assert.doesNotMatch(ui, /<textarea/);
  assert.match(ui, /runDatabasePreset\(preset, tableNeeded/);
  assert.match(api, /new URLSearchParams\(\{ preset \}\)/);
  assert.match(api, /query\.set\('table', table\)/);
  assert.match(ui, /aria-busy=\{loading\}/);
  assert.match(ui, /role="alert"/);
});
