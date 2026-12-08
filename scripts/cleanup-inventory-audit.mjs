#!/usr/bin/env node
/**
 * Guard the C1 controller inventory against source drift.
 *
 * This verifies controller declarations and expanded method/path counts. It is
 * not a security proof or a substitute for reviewing route consumers,
 * authorization, DTO contracts, or runtime behavior.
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
const EXPECTED_BASELINE_MAPPING_DECLARATIONS = 287;
const EXPECTED_BASELINE_PATH_OPERATIONS = 289;

function fail(message) {
  console.error('[cleanup-inventory] ' + message);
  process.exitCode = 1;
}

function annotationArgs(source, annotation) {
  let index = annotation.index + annotation[0].length;
  while (/\s/.test(source[index] || '')) index += 1;
  if (source[index] !== '(') return '';

  const start = index + 1;
  let depth = 1;
  let inString = false;
  let escaped = false;
  for (index += 1; index < source.length; index += 1) {
    const character = source[index];
    if (inString) {
      if (escaped) escaped = false;
      else if (character === '\\') escaped = true;
      else if (character === '"') inString = false;
      continue;
    }
    if (character === '"') inString = true;
    else if (character === '(') depth += 1;
    else if (character === ')') {
      depth -= 1;
      if (depth === 0) return source.slice(start, index);
    }
  }
  fail('Unterminated mapping annotation: ' + annotation[0]);
  return '';
}

function pathsFromArgs(args) {
  const trimmed = args.trim();
  if (!trimmed) return [''];

  const namedPath = trimmed.match(/(?:^|,)\s*(?:value|path)\s*=\s*(\{[^}]*\}|"[^"]*")/s);
  let expression = namedPath?.[1];
  if (!expression && trimmed.startsWith('{')) {
    const closingBrace = trimmed.indexOf('}');
    expression = closingBrace >= 0 ? trimmed.slice(0, closingBrace + 1) : trimmed;
  } else if (!expression && trimmed.startsWith('"')) {
    expression = trimmed.match(/^"[^"]*"/)?.[0];
  }

  const paths = expression
    ? [...expression.matchAll(/"([^"]*)"/g)].map(match => match[1])
    : [];
  return paths.length ? paths : [''];
}

function joinPath(prefix, route) {
  const left = prefix.replace(/\/+$/, '');
  const right = route.replace(/^\/+/, '');
  const joined = [left, right].filter(Boolean).join('/');
  return '/' + joined.replace(/^\/+/, '');
}

function methodNameAfter(source, annotation) {
  const after = source.slice(annotation.index + annotation[0].length);
  const signature = after.match(/\b(?:public|protected|private)\s+(?:(?:static|final|synchronized)\s+)*[\w$.<>?,\[\] ]+\s+(\w+)\s*\(/);
  return signature?.[1] || '(method name unresolved)';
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
  const classDeclaration = source.search(/\bclass\s+\w+/);
  const classHeader = classDeclaration >= 0 ? source.slice(0, classDeclaration) : source;
  const classMappings = [...classHeader.matchAll(/@RequestMapping\b/g)];
  const classPrefixes = classMappings.length
    ? pathsFromArgs(annotationArgs(classHeader, classMappings.at(-1)))
    : [''];

  const mappingAnnotations = [...source.matchAll(/@(Get|Post|Put|Patch|Delete)Mapping\b/g)];
  const operations = mappingAnnotations.flatMap(annotation => {
    const method = annotation[1].toUpperCase();
    const methodName = methodNameAfter(source, annotation);
    const methodPaths = pathsFromArgs(annotationArgs(source, annotation));
    return classPrefixes.flatMap(prefix => methodPaths.map(route => ({
      method,
      path: joinPath(prefix, route),
      controller,
      methodName,
    })));
  });
  const unresolvedHandlers = operations.filter(operation => operation.methodName === '(method name unresolved)');
  if (unresolvedHandlers.length > 0) {
    fail(controller + ' has ' + unresolvedHandlers.length + ' mapping declaration(s) without a resolved handler method.');
  }
  const pathOperations = operations.length;

  const methodRequestMappings = classDeclaration >= 0
    ? [...source.slice(classDeclaration).matchAll(/@RequestMapping\b/g)]
    : [];
  if (methodRequestMappings.length > 0) {
    fail(controller + ' has method-level @RequestMapping; add explicit parser coverage before updating the baseline.');
  }

  controllers.set(controller, {
    mappings: mappingAnnotations.length,
    pathOperations,
    operations,
  });
}

const inventory = fs.readFileSync(inventoryPath, 'utf8');
const register = fs.readFileSync(registerPath, 'utf8');
const inventorySection = inventory.split('## 2A. Mapping annotation count by controller')[0];
const controllerRows = [...inventorySection.matchAll(/^\| \`([A-Za-z0-9]+Controller)\` \|/gm)]
  .map(match => match[1]);
const countSection = inventory.split('## 2A. Mapping annotation count by controller')[1]?.split('## 3. API client modules')[0] || '';
const countRows = [...countSection.matchAll(/^\| ([A-Za-z0-9]+Controller) \| (\d+) \| (\d+) \|/gm)];
const expectedCounts = new Map(countRows.map(match => [
  match[1],
  { mappings: Number(match[2]), pathOperations: Number(match[3]) },
]));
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

const crosswalkSection = inventory
  .split('## 3A. Controller consumer, security and test crosswalk')[1]
  ?.split('## 3. API client modules')[0] || '';
// A single canonical KEEP disposition ensures every controller row is counted; rationale belongs in the consumer/security/test/E2E cells.
const crosswalkRows = [...crosswalkSection.matchAll(
  /^\| `([A-Za-z0-9]+Controller)` \| (\d+) \| ([^|]+) \| ([^|]+) \| ([^|]+) \| ([^|]+) \| KEEP — no removal proposed without method-level negative proof \|$/gm,
)].map(match => ({
  controller: match[1],
  operations: Number(match[2]),
  consumer: match[3].trim(),
  security: match[4].trim(),
  backendTests: match[5].trim(),
  e2e: match[6].trim(),
}));
if (crosswalkRows.length !== controllers.size) {
  fail('Controller crosswalk has ' + crosswalkRows.length +
    ' rows but source contains ' + controllers.size + ' controllers.');
}
const crosswalkNames = new Set(crosswalkRows.map(row => row.controller));
for (const [name, actual] of controllers) {
  const row = crosswalkRows.find(item => item.controller === name);
  if (!row) {
    fail('Controller missing from consumer/security/test crosswalk: ' + name);
    continue;
  }
  if (row.operations !== actual.pathOperations) {
    fail(name + ' crosswalk operation count is ' + row.operations +
      ' but source expands to ' + actual.pathOperations + '.');
  }
  if (!row.consumer || !row.security || !row.backendTests || !row.e2e) {
    fail(name + ' crosswalk has an empty consumer, security, backend-test or E2E/operations cell.');
  }
}
if (crosswalkNames.size !== crosswalkRows.length) {
  fail('Controller crosswalk contains duplicate controller rows.');
}
const apiDomainDir = path.join(root, 'src/services/domains');
const actualApiModules = fs.existsSync(apiDomainDir)
  ? fs.readdirSync(apiDomainDir).filter(name => name.endsWith('.ts')).map(name => name.replace(/\.ts$/, '')).sort()
  : [];
const apiModuleSection = inventory.split('## 3. API client modules')[1]?.split('## 4. Known route candidates')[0] || '';
const listedApiModules = [...apiModuleSection.matchAll(/- `([A-Za-z0-9]+Api)`/g)]
  .map(match => match[1]).sort();
if (actualApiModules.length !== listedApiModules.length ||
    actualApiModules.some((name, index) => name !== listedApiModules[index])) {
  fail('Frontend domain API module inventory does not match src/services/domains.');
}
if (new Set(controllerRows).size !== controllerRows.length) {
  fail('Controller class inventory contains duplicate rows.');
}

const registerIds = [...register.matchAll(/^\| (C1-\d{3}) \|/gm)].map(match => match[1]);
if (registerIds.length === 0 || new Set(registerIds).size !== registerIds.length) {
  fail('Deletion register must contain unique C1-### IDs.');
}
const allowedClassifications = new Set([
  'Remove now',
  'Remove with baseline (C3)',
  'Keep (reason)',
  'Needs my decision',
]);
const registerRows = register.split('\n').filter(line => /^\| C1-\d{3} \|/.test(line));
if (registerRows.length === 0) fail('Deletion register has no C1-### entries.');
for (const row of registerRows) {
  const cells = row.split('|').map(cell => cell.trim());
  const classification = cells[3];
  if (!allowedClassifications.has(classification)) {
    fail('Deletion register row has a non-canonical classification: ' + cells[1] + ' => ' + classification);
  }
}

const routeOperations = [...controllers.values()].flatMap(counts => counts.operations);
const routeManifestSection = inventory
  .split('## 2B. Generated controller method/path manifest')[1]
  ?.split('## 3. API client modules')[0] || '';
const documentedRouteOperations = [...routeManifestSection.matchAll(
  /^\| (GET|POST|PUT|PATCH|DELETE) \| `([^`]+)` \| `([^`]+)` \|/gm,
)].map(match => ({
  method: match[1],
  path: match[2],
  handler: match[3],
}));
if (documentedRouteOperations.length !== routeOperations.length) {
  fail('Persisted route manifest has ' + documentedRouteOperations.length +
    ' operations but source expands to ' + routeOperations.length + '.');
}
for (let index = 0; index < routeOperations.length; index += 1) {
  const actual = routeOperations[index];
  const documented = documentedRouteOperations[index];
  const handler = actual.controller + '.' + actual.methodName;
  if (
    documented?.method !== actual.method ||
    documented?.path !== actual.path ||
    documented?.handler !== handler
  ) {
    fail('Persisted route manifest drift at row ' + (index + 1) +
      ': expected ' + actual.method + ' ' + actual.path + ' (' + handler + ').');
    break;
  }
}

const documentedRouteCrosswalk = [...routeManifestSection.matchAll(
  /^\| (GET|POST|PUT|PATCH|DELETE) \| `([^`]+)` \| `([^`]+)` \| See `([A-Za-z0-9]+Controller)` crosswalk; KEEP — no route removal proposed \|$/gm,
)].map(match => ({
  method: match[1],
  path: match[2],
  handler: match[3],
  controller: match[4],
}));
if (documentedRouteCrosswalk.length !== routeOperations.length) {
  fail('Route-to-controller crosswalk has ' + documentedRouteCrosswalk.length +
    ' rows but source expands to ' + routeOperations.length + ' operations.');
}
for (let index = 0; index < routeOperations.length; index += 1) {
  const actual = routeOperations[index];
  const documented = documentedRouteCrosswalk[index];
  if (
    documented?.method !== actual.method ||
    documented?.path !== actual.path ||
    documented?.handler !== actual.controller + '.' + actual.methodName ||
    documented?.controller !== actual.controller
  ) {
    fail('Route-to-controller crosswalk drift at row ' + (index + 1) + '.');
    break;
  }
}

const operationMatrixPath = path.join(root, 'docs/C2-OPERATION-CONTRACT-MATRIX.md');
if (!fs.existsSync(operationMatrixPath)) {
  fail('C2 operation contract matrix is missing.');
} else {
  const operationMatrix = fs.readFileSync(operationMatrixPath, 'utf8');
  const matrixRows = operationMatrix.split('\n')
    .filter(line => ['| GET |', '| POST |', '| PUT |', '| PATCH |', '| DELETE |']
      .some(prefix => line.startsWith(prefix)))
    .map(line => {
      const columns = line.split('|').map(value => value.trim());
      return {
        method: columns[1],
        path: columns[2]?.replaceAll('`', ''),
        handler: columns[3]?.replaceAll('`', ''),
      };
    });
  if (matrixRows.length !== routeOperations.length) {
    fail('C2 operation matrix has ' + matrixRows.length +
      ' rows but source expands to ' + routeOperations.length + ' operations.');
  }
  for (let index = 0; index < routeOperations.length; index += 1) {
    const actual = routeOperations[index];
    const matrix = matrixRows[index];
    if (
      matrix?.method !== actual.method ||
      matrix?.path !== actual.path ||
      matrix?.handler !== actual.controller + '.' + actual.methodName
    ) {
      fail('C2 operation matrix drift at row ' + (index + 1) + '.');
      break;
    }
  }
}
const routeSummary = [
  '### Expanded controller route operations',
  '',
  '| Method | Full path | Controller method |',
  '|---|---|---|',
  ...routeOperations.map(operation =>
    '| ' + operation.method + ' | `' + operation.path + '` | `' +
    operation.controller + '.' + operation.methodName + '` |',
  ),
  '',
].join('\n');
if (process.env.GITHUB_STEP_SUMMARY) {
  fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, routeSummary);
}
console.log(routeSummary);

const crosswalkSummary = [
  '### C1 controller consumer/security/test crosswalk',
  '',
  '- Controllers reconciled: **' + crosswalkRows.length + '/' + controllers.size + '**',
  '- Route rows linked to controller crosswalk: **' + documentedRouteCrosswalk.length + '/' + routeOperations.length + '**',
  '- C2 operation-level contract matrix rows reconciled: **' + routeOperations.length + '/' + routeOperations.length + '**',
  '- Expanded operations covered by controller-level crosswalk rows: **' +
    crosswalkRows.reduce((sum, row) => sum + row.operations, 0) + '/' + routeOperations.length + '**',
  '- Frontend domain API modules inventoried: **' + listedApiModules.length + '/' + actualApiModules.length + '**',
  '- Test references marked absent remain explicit coverage gaps; they are not treated as proof of endpoint inactivity.',
  '',
].join(String.fromCharCode(10));
if (process.env.GITHUB_STEP_SUMMARY) {
  fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, crosswalkSummary + String.fromCharCode(10));
}
console.log(crosswalkSummary);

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
if (totalPathOperations !== EXPECTED_BASELINE_PATH_OPERATIONS) {
  fail('Expanded path-operation baseline changed: expected ' + EXPECTED_BASELINE_PATH_OPERATIONS + ', found ' + totalPathOperations + '. Update only with reviewed route inventory.');
}
if (controllers.size !== controllerRows.length || controllers.size !== expectedCounts.size) {
  fail('Controller source, class inventory and mapping-count table totals do not match.');
}
if (totalMappings !== expectedTotalMappings) {
  fail('Source mapping total ' + totalMappings + ' does not match documented total ' + expectedTotalMappings + '.');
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
  totalMappings + ' mapping declarations, ' + totalPathOperations +
  ' expanded method/path operations, ' + registerIds.length +
  ' unique deletion-register entries.',
);
console.log('[cleanup-inventory] This check verifies inventory freshness only; route ownership, permissions and deletion proof require review.');
