#!/usr/bin/env node
/**
 * Guard the C1 controller inventory against source drift.
 *
 * This is an inventory freshness check, not a security proof and not a
 * substitute for reviewing route consumers or authorization.
 */
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const controllerDir = path.join(
  root,
  'backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller',
);
const inventoryPath = path.join(root, 'docs/CLEANUP-ENDPOINT-INVENTORY.md');
const registerPath = path.join(root, 'docs/CLEANUP-DELETION-REGISTER.md');
const EXPECTED_BASELINE_CONTROLLER_COUNT = 41;
const EXPECTED_BASELINE_MAPPING_DECLARATIONS = 288;
const EXPECTED_BASELINE_PATH_OPERATIONS = 290;

function extractPaths(args) {
  const trimmed = args.trim();
  if (!trimmed) return [''];
  const namedPath = trimmed.match(/(?:^|,)\\s*(?:value|path)\\s*=\\s*(\\{[^}]*\\}|"[^"]*")/s);
  let expression = namedPath?.[1];
  if (!expression && (trimmed.startsWith('"') || trimmed.startsWith('{'))) {
    expression = trimmed.startsWith('{') ? trimmed.slice(0, trimmed.indexOf('}') + 1) : trimmed.match(/^"[^"]*"/)?.[0];
  }
  const paths = expression ? [...expression.matchAll(/"([^"]*)"/g)].map(match => match[1]) : [];
  return paths.length ? paths : [''];
}

function fail(message) {
  console.error('[cleanup-inventory] ' + message);
  process.exitCode = 1;
}

if (!fs.existsSync(controllerDir) || !fs.existsSync(inventoryPath) || !fs.existsSync(registerPath)) {
  fail('Controller directory or C1 inventory/register document is missing.');
  process.exit();
}

const files = fs.readdirSync(controllerDir)
  .filter(name => name.endsWith('.java'))
  .sort();
const controllers = new Map();

for (const name of files) {
  const source = fs.readFileSync(path.join(controllerDir, name), 'utf8');
  if (!/@RestController\b/.test(source)) continue;
  const controller = name.replace(/\.java$/, '');
  const mappings = [...source.matchAll(/@(Get|Post|Put|Patch|Delete)Mapping\b/g)].length;
  controllers.set(controller, mappings);
}

const inventory = fs.readFileSync(inventoryPath, 'utf8');
const register = fs.readFileSync(registerPath, 'utf8');
const inventorySection = inventory.split('## 3. API client modules')[0];
const controllerRows = [...inventorySection.matchAll(/^\| `([A-Za-z0-9]+Controller)` \|/gm)]
  .map(match => match[1]);
const countSection = inventory.split('## 2A. Mapping annotation count by controller')[1]?.split('## 3. API client modules')[0] || '';
const countRows = [...countSection.matchAll(/^\| ([A-Za-z0-9]+Controller) \| (\d+) \|/gm)];
const expectedCounts = new Map(countRows.map(match => [match[1], Number(match[2])]));
if (expectedCounts.size !== countRows.length) fail('Mapping-count table contains duplicate controller rows.');

for (const name of controllers.keys()) {
  if (!controllerRows.includes(name)) fail('Controller missing from inventory: ' + name);
  if (!expectedCounts.has(name)) fail('Controller missing mapping-count row: ' + name);
}
for (const name of controllerRows) {
  if (!controllers.has(name)) fail('Inventory contains a controller absent from source: ' + name);
}
for (const [name, actual] of controllers) {
  const expected = expectedCounts.get(name);
  if (expected?.mappings !== actual.mappings) {
    fail(name + ' mapping count is ' + actual.mappings + ' in source but ' + expected?.mappings + ' in inventory.');
  }
  if (expected?.pathOperations !== actual.pathOperations) {
    fail(name + ' expanded path count is ' + actual.pathOperations + ' in source but ' + expected?.pathOperations + ' in inventory.');
  }
}
for (const name of expectedCounts.keys()) {
  if (!controllers.has(name)) fail('Mapping-count table contains unknown controller: ' + name);
}
if (new Set(controllerRows).size !== controllerRows.length) {
  fail('Controller class inventory contains duplicate rows.');
}

const registerIds = [...register.matchAll(/^\| (C1-\d{3}) \|/gm)].map(match => match[1]);
if (registerIds.length === 0 || new Set(registerIds).size !== registerIds.length) {
  fail('Deletion register must contain unique C1-### IDs.');
}
for (const classification of ['Remove now', 'Remove with baseline (C3)', 'Keep (reason)', 'Needs my decision']) {
  if (!register.includes(classification)) fail('Deletion register is missing classification: ' + classification);
}

const totalMappings = [...controllers.values()].reduce((sum, counts) => sum + counts.mappings, 0);
const totalPathOperations = [...controllers.values()].reduce((sum, counts) => sum + counts.pathOperations, 0);
const expectedTotalMappings = [...expectedCounts.values()].reduce((sum, counts) => sum + counts.mappings, 0);
const expectedTotalPathOperations = [...expectedCounts.values()].reduce((sum, counts) => sum + counts.pathOperations, 0);
if (controllers.size !== EXPECTED_BASELINE_CONTROLLER_COUNT) {
  fail('Controller baseline changed: expected ' + EXPECTED_BASELINE_CONTROLLER_COUNT + ', found ' + controllers.size + '. Update only with reviewed deletion proof.');
}
if (totalMappings !== EXPECTED_BASELINE_MAPPING_DECLARATIONS) {
  fail('Mapping baseline changed: expected ' + EXPECTED_BASELINE_MAPPING_DECLARATIONS + ', found ' + totalMappings + '. Update only with reviewed deletion proof.');
}
if (controllers.size !== controllerRows.length || controllers.size !== expectedCounts.size) {
  fail('Controller source, class inventory and mapping-count table totals do not match.');
}
if (totalMappings !== expectedTotalMappings) {
  fail('Source mapping total ' + totalMappings + ' does not match documented total ' + expectedTotalMappings + '.');
}
if (totalPathOperations !== EXPECTED_BASELINE_PATH_OPERATIONS) {
  fail('Expanded path-operation baseline changed: expected ' + EXPECTED_BASELINE_PATH_OPERATIONS + ', found ' + totalPathOperations + '. Update only with reviewed route inventory.');
}
if (totalPathOperations !== expectedTotalPathOperations) {
  fail('Source expanded path total ' + totalPathOperations + ' does not match documented total ' + expectedTotalPathOperations + '.');
}
if (process.exitCode) {
  console.error('[cleanup-inventory] FAILED');
  process.exit(process.exitCode);
}
console.log(
  '[cleanup-inventory] PASS — ' + controllers.size + ' controllers, ' +
  totalMappings + ' mapping declarations, ' + totalPathOperations + ' expanded method/path operations, ' + registerIds.length +
  ' unique deletion-register entries.',
);
console.log('[cleanup-inventory] This check verifies inventory freshness only; route ownership, permissions and deletion proof require review.');
