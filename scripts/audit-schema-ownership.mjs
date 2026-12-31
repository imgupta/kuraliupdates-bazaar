#!/usr/bin/env node
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const repositoryRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const migrationRoots = [
  'backend-java-spring/src/main/resources/db/migration',
  'backend-java-spring/src/main/java/db/migration',
];
const runtimeRoot = 'backend-java-spring/src/main/java';

const walk = directory => {
  if (!fs.existsSync(directory)) return [];
  return fs.readdirSync(directory, { withFileTypes: true }).flatMap(entry => {
    const fullPath = path.join(directory, entry.name);
    if (entry.isDirectory()) return walk(fullPath);
    return [fullPath];
  });
};
const relative = file => path.relative(repositoryRoot, file).split(path.sep).join('/');
// Each file is read once per invocation even when matching many table names.
const contents = new Map();
const read = file => {
  if (!contents.has(file)) contents.set(file, fs.readFileSync(file, 'utf8'));
  return contents.get(file);
};
const migrations = migrationRoots.flatMap(root => walk(path.join(repositoryRoot, root)))
  .filter(file => /\.sql$|\.java$/i.test(file))
  .sort();
const runtimeSources = walk(path.join(repositoryRoot, runtimeRoot))
  .filter(file => file.endsWith('.java') && !file.includes('/db/migration/'));

const patterns = [
  /\bCREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?(?:"([^"]+)"|([A-Z][A-Z0-9_$#]*))/gi,
  /\bALTER\s+TABLE\s+(?:ONLY\s+)?(?:"([^"]+)"|([A-Z][A-Z0-9_$#]*))/gi,
  /\bCREATE\s+(?:UNIQUE\s+)?INDEX\s+(?:"[^"]+"|[A-Z][A-Z0-9_$#]*)\s+ON\s+(?:"([^"]+)"|([A-Z][A-Z0-9_$#]*))/gi,
  /\bREFERENCES\s+(?:"([^"]+)"|([A-Z][A-Z0-9_$#]*))/gi,
  /\b(?:INSERT\s+INTO|MERGE\s+INTO|DELETE\s+FROM|UPDATE)\s+(?:"([^"]+)"|([A-Z][A-Z0-9_$#]*))/gi,
];
const migrationObjects = new Map();
for (const file of migrations) {
  const source = read(file);
  for (const pattern of patterns) {
    pattern.lastIndex = 0;
    for (const match of source.matchAll(pattern)) {
      const name = String(match[1] || match[2] || '').toUpperCase();
      if (!name) continue;
      if (!migrationObjects.has(name)) migrationObjects.set(name, new Set());
      migrationObjects.get(name).add(relative(file));
    }
  }
}

// CREATE ownership is distinct from ALTER, DML and FK references.
const createOwners = new Map();
const createPattern = /\bCREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?(?:"([^"]+)"|([A-Z][A-Z0-9_$#]*))/gi;
for (const file of migrations) {
  const source = read(file).replace(/^\s*--.*$/gm, '');
  for (const match of source.matchAll(createPattern)) {
    const name = String(match[1] || match[2]).toUpperCase();
    if (!createOwners.has(name)) createOwners.set(name, new Set());
    createOwners.get(name).add(relative(file));
  }
}

// Capture explicit REFERENCES edges per migration. This deliberately over-approximates
// when a file creates multiple tables; such edges are evidence, not deletion permission.
const referencedByMigrations = new Map();
const referencePattern = /\bREFERENCES\s+(?:"([^"]+)"|([A-Z][A-Z0-9_$#]*))/gi;
for (const file of migrations) {
  const source = read(file).replace(/^\s*--.*$/gm, '');
  for (const match of source.matchAll(referencePattern)) {
    const parent = String(match[1] || match[2]).toUpperCase();
    if (!referencedByMigrations.has(parent)) referencedByMigrations.set(parent, new Set());
    referencedByMigrations.get(parent).add(relative(file));
  }
}

// Scan checked-in implementation and integration files for exact identifiers, including
// dynamically assembled SQL and configuration. Documentation is intentionally excluded.
const sourceRoots = ['backend-java-spring/src/main', 'backend-java-spring/scripts', 'src', 'apps/ios/src', 'scripts', '.github/workflows'];
const integrationSources = sourceRoots.flatMap(root => walk(path.join(repositoryRoot, root)))
  .filter(file => /\.(?:java|sql|js|jsx|ts|tsx|mjs|cjs|json|ya?ml|properties|xml|sh|py)$/i.test(file))
  .filter(file => !migrations.includes(file))
  .filter(file => !relative(file).startsWith('scripts/audit-schema-ownership'));
const testSources = ['backend-java-spring/src/test', 'tests', 'test', 'e2e', 'playwright']
  .flatMap(root => walk(path.join(repositoryRoot, root)))
  .filter(file => /\.(?:java|sql|js|jsx|ts|tsx|mjs|cjs|json|ya?ml|properties|xml|sh|py)$/i.test(file));
const exactIdentifierReferences = new Map();
const testIdentifierReferences = new Map();
const runtimeIdentifierReferences = new Map();
for (const name of migrationObjects.keys()) {
  const escapedName = [...name].map(character => /[A-Za-z0-9_]/.test(character) ? character : String.fromCharCode(92) + character).join('');
  const identifier = new RegExp('(?<![A-Za-z0-9_$#])' + escapedName + '(?![A-Za-z0-9_$#])', 'i');
  exactIdentifierReferences.set(name, integrationSources.filter(file => identifier.test(read(file))).map(relative));
  runtimeIdentifierReferences.set(name, runtimeSources.filter(file => identifier.test(read(file))).map(relative));
  testIdentifierReferences.set(name, testSources.filter(file => identifier.test(read(file))).map(relative));
}

const runtimeReferences = new Map();
for (const name of migrationObjects.keys()) {
  // Extracted identifiers are restricted to SQL identifier characters, so they
  // can be inserted directly into these case-insensitive lexical patterns.
  const sqlAccess = new RegExp("\\b(?:FROM|JOIN|INTO|UPDATE|DELETE\\s+FROM)\\s+[\"\']?" + name + "\\b", "i");
  const entityMapping = new RegExp("@Table\\s*\\([^)]*\\bname\\s*=\\s*[\"\']" + name + "[\"\']", "i");
  const refs = runtimeSources.filter(file => {
    const source = read(file);
    return sqlAccess.test(source) || entityMapping.test(source);
  }).map(relative);
  runtimeReferences.set(name, refs);
}

// Flyway versions are dot-separated integer sequences, not decimal numbers.
// V1_10 sorts after V1_9 and is distinct from V1_1.
const versionOf = file => {
  const match = path.basename(file).match(/^V(\d+(?:[_.]\d+)*)__/i);
  return match ? match[1].split(/[_.]/).map(part => String(Number(part))).join('.') : null;
};
const compareVersions = (a, b) => {
  const left = a.split('.').map(Number);
  const right = b.split('.').map(Number);
  for (let i = 0; i < Math.max(left.length, right.length); i++) {
    const difference = (left[i] || 0) - (right[i] || 0);
    if (difference) return difference;
  }
  return 0;
};
const versions = migrations.map(versionOf).filter(value => value !== null).sort(compareVersions);
const duplicateMigrationVersions = versions.filter((version, index) =>
  index > 0 && compareVersions(version, versions[index - 1]) === 0);
const unversionedMigrations = migrations.filter(file => versionOf(file) === null).map(relative);
const pom = read(path.join(repositoryRoot, 'backend-java-spring/pom.xml'));
const resourceRoot = path.join(repositoryRoot, 'backend-java-spring/src/main/resources');
const resourceFiles = walk(resourceRoot);
const applicationConfigs = resourceFiles
  .filter(file => /^application(?:-.+)?\.(?:yml|yaml|properties)$/i.test(path.basename(file)))
  .map(file => ({ path: relative(file), source: read(file) }));
const applicationConfig = applicationConfigs.find(file => file.path.endsWith('/application.yml'))?.source || '';
const flywayDisabledOverride = applicationConfigs.some(({ source }) =>
  /flyway:\s*\n\s*enabled:\s*false/m.test(source)
  || /spring\.flyway\.enabled\s*=\s*false/i.test(source));
const hibernateDdlGenerationEnabled = applicationConfigs.some(({ source }) =>
  /ddl-auto:\s*(?:create|create-drop|update)\b/i.test(source)
  || /spring\.jpa\.hibernate\.ddl-auto\s*=\s*(?:create|create-drop|update)\b/i.test(source));
const flywayAuthoritative = pom.includes('spring-boot-starter-flyway')
  && pom.includes('flyway-database-oracle')
  && /flyway:\s*\n\s*enabled:\s*true/m.test(applicationConfig)
  && !flywayDisabledOverride;
const hibernateDdlDisabled = /ddl-auto:\s*(?:none|validate)\b/i.test(applicationConfig)
  && !hibernateDdlGenerationEnabled;
// Flyway is the sole schema/bootstrap authority. No alternative runtime SQL
// script is supported; historical manual schema and seed files have been retired.
const nonFlywaySqlResources = resourceFiles
  .filter(file => /\.sql$/i.test(file) && !migrations.includes(file))
  .map(relative).sort();
// Check the currently supported nested YAML and flat property forms. Deployment
// environment overrides still require independent release verification.
const sqlInitModes = source => {
  const modes = [...source.matchAll(/^\s*spring\.sql\.init\.mode\s*=\s*([^\s#]+)/gmi)]
    .map(match => match[1]);
  const sections = [];
  for (const line of source.split(/\r?\n/)) {
    if (/^\s*---\s*$/.test(line)) { sections.length = 0; continue; }
    const match = line.match(/^( *)([\w.-]+):\s*([^#]*?)(?:\s*#.*)?$/);
    if (!match) continue;
    const [, spaces, key, raw] = match;
    while (sections.length && sections.at(-1).indent >= spaces.length) sections.pop();
    const qualifiedKey = [...sections.map(section => section.key), key].join('.');
    const value = raw.trim();
    if (qualifiedKey.toLowerCase() === 'spring.sql.init.mode') modes.push(value);
    if (!value) sections.push({ indent: spaces.length, key });
  }
  return modes.map(mode => mode.replace(/^['"]|['"]$/g, '').toLowerCase());
};
const sqlInitModeOverrides = applicationConfigs.flatMap(({ path, source }) =>
  sqlInitModes(source).map(mode => ({ path, mode })));
const sqlInitializationDisabled = sqlInitModes(applicationConfig).includes('never')
  && sqlInitModeOverrides.every(({ mode }) => mode === 'never');
const destructiveResetUtilityPresent = fs.existsSync(
  path.join(repositoryRoot, 'backend-java-spring/scripts/OracleStagingReset.java')
);
const requiredObjects = ['ORDERS', 'DELIVERY_ROUTES', 'DELIVERY_ROUTE_ORDERS', 'DELIVERY_ROUTE_STOPS'];
const missingObjects = requiredObjects.filter(name => !migrationObjects.has(name));
const deliveryService = 'backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/DeliveryService.java';
const missingDeliveryReferences = requiredObjects.slice(1).filter(name =>
  !(runtimeReferences.get(name) || []).includes(deliveryService)
);
const orderEntity = 'backend-java-spring/src/main/java/com/kuraliupdates/bazaar/entity/OrderEntity.java';
const orderEntityMapped = (runtimeReferences.get('ORDERS') || []).includes(orderEntity);

// Fresh-schema guard: only V1 owns foundational CREATEs; V14 owns negotiation.
const negotiationOwner = 'backend-java-spring/src/main/java/db/migration/V14__NegotiationChatSchema.java';
const misplacedNegotiationTables = ['NEGOTIATION_CHATS', 'CHAT_MESSAGES'].filter(name => {
  const owners = createOwners.get(name);
  return owners?.size !== 1 || !owners.has(negotiationOwner);
});
const foundation = migrations.find(file => path.basename(file) === 'V1__fresh_oracle_foundation.sql');
const foundationTables = foundation ? [...createOwners].filter(([, files]) => files.has(relative(foundation))).map(([name]) => name) : [];
const duplicateFoundationOwners = foundationTables.filter(name => createOwners.get(name).size > 1);
const requiredFoundationTables = [
  'SELLERS','PRODUCTS','BILL_DISCOUNTS','COUPONS','DELIVERY_AGENTS','USERS',
  'USER_ADDRESSES','ORDERS','ORDER_ITEMS','AUTH_OTPS','USER_SESSIONS','SEARCH_TRENDS',
  'DAILY_HELP_SERVICES','DAILY_HELP_PROFESSIONALS','DAILY_HELP_BOOKINGS','DAILY_HELP_PROFESSIONAL_SLOTS',
];
const missingFoundationTables = requiredFoundationTables.filter(name => !foundationTables.includes(name));
const unexpectedFoundationTables = foundationTables.filter(name => !requiredFoundationTables.includes(name));

const historicalRegister = JSON.parse(read(path.join(repositoryRoot, 'docs/oracle-historical-table-register.json')));
const historicalCoverage = historicalRegister.rows.map(row => ({
  ...row,
  migrationCreateFiles: [...(createOwners.get(row.name) || [])].sort(),
  runtimeReferences: runtimeReferences.get(row.name) || [],
  exactRuntimeReferences: runtimeIdentifierReferences.get(row.name) || [],
  exactImplementationReferences: exactIdentifierReferences.get(row.name) || [],
  testReferences: testIdentifierReferences.get(row.name) || [],
}));
const registeredApplicationNames = new Set(historicalRegister.rows.filter(row =>
  !['oracle_tooling', 'flyway_metadata'].includes(row.classification)).map(row => row.name));
// Freeze the V78 inventory. Only exact, reviewed forward CREATE owners may extend it.
const forwardOwners = JSON.parse(read(path.join(repositoryRoot, 'docs/oracle-forward-table-owners.json')));
if (!Array.isArray(forwardOwners)) throw new Error('Forward table owners must be an array');
const ownerErrors = [];
const reservedNames = new Set(historicalRegister.rows.map(row => row.name));
for (const entry of forwardOwners) {
  const { name, migration, version, purpose } = entry ?? {};
  if (typeof name !== 'string' || !/^[A-Z][A-Z0-9_$#]*$/.test(name) ||
      typeof purpose !== 'string' || !purpose.trim() || typeof migration !== 'string' ||
      !/^V\d+(?:[_.]\d+)*__[A-Za-z0-9_]+\.(sql|java)$/.test(migration) ||
      versionOf(migration) !== version || compareVersions(version, '78') <= 0) {
    ownerErrors.push('Invalid forward table declaration: ' + name);
    continue;
  }
  if (reservedNames.has(name)) {
    ownerErrors.push('Duplicate or historical forward table: ' + name);
    continue;
  }
  reservedNames.add(name);
  const root = migration.endsWith('.sql') ? migrationRoots[0] : migrationRoots[1];
  if (!createOwners.get(name)?.has(root + '/' + migration)) {
    ownerErrors.push('Missing or mismatched forward CREATE owner: ' + name + ' in ' + migration);
    continue;
  }
  registeredApplicationNames.add(name);
}
const unregisteredCreatedTables = [...createOwners.keys()].filter(name => !registeredApplicationNames.has(name)).sort();
const registeredTablesWithoutCreate = historicalCoverage.filter(row =>
  !['oracle_tooling', 'flyway_metadata'].includes(row.classification) && row.migrationCreateFiles.length === 0).map(row => row.name).sort();
const tablesWithMultipleCreateSites = [...createOwners].filter(([, files]) => files.size > 1)
  .map(([name, files]) => ({ name, files: [...files].sort() })).sort((a,b) => a.name.localeCompare(b.name));
const historicalCreateSetMatches = unregisteredCreatedTables.length === 0
  && registeredTablesWithoutCreate.length === 0 && ownerErrors.length === 0;

const report = {
  forwardOwners,
  ownerErrors,
  historicalCoverage,
  unregisteredCreatedTables,
  registeredTablesWithoutCreate,
  migrationFileCount: migrations.length,
  migrationVersionRange: versions.length ? [versions[0], versions[versions.length - 1]] : [],
  migrationVersions: versions,
  discoveredObjectCount: migrationObjects.size,
  createdTableCount: createOwners.size,
  nonFlywaySqlResources,
  sqlInitModeOverrides,
  misplacedNegotiationTables,
  foundationTables: foundationTables.sort(),
  duplicateFoundationOwners: duplicateFoundationOwners.sort(),
  missingFoundationTables: missingFoundationTables.sort(),
  unexpectedFoundationTables: unexpectedFoundationTables.sort(),
  // Review candidates only; never use this list as an automatic DROP list.
  createdTablesWithoutStaticRuntimeReferences: [...createOwners.keys()].filter(name =>
    (runtimeReferences.get(name) || []).length === 0).sort(),
  createdTablesWithoutStaticRuntimeReferencesOrForeignKeys: [...createOwners.keys()].filter(name =>
    (runtimeReferences.get(name) || []).length === 0 && !referencedByMigrations.has(name)).sort(),
  createdTablesWithoutAnyRuntimeIdentifier: [...createOwners.keys()].filter(name =>
    (runtimeIdentifierReferences.get(name) || []).length === 0).sort(),
  tablesWithMultipleCreateSites,
  objects: [...migrationObjects.keys()].sort().map(name => ({
    name,
    createFiles: [...(createOwners.get(name) || [])].sort(),
    referencedByMigrations: [...(referencedByMigrations.get(name) || [])].sort(),
    migrationFiles: [...migrationObjects.get(name)].sort(),
    runtimeReferences: runtimeReferences.get(name) || [],
    exactRuntimeReferences: runtimeIdentifierReferences.get(name) || [],
    exactImplementationReferences: exactIdentifierReferences.get(name) || [],
    testReferences: testIdentifierReferences.get(name) || [],
  })),
  checks: {
    negotiationTablesOwnedByV14: misplacedNegotiationTables.length === 0,
    requiredObjectsPresent: missingObjects.length === 0,
    missingObjects,
    deliveryRouteTablesReferencedByDeliveryService: missingDeliveryReferences.length === 0,
    missingDeliveryServiceReferences: missingDeliveryReferences,
    ordersMappedByOrderEntity: orderEntityMapped,
    migrationVersionsUnique: duplicateMigrationVersions.length === 0,
    duplicateMigrationVersions,
    allMigrationsVersioned: unversionedMigrations.length === 0,
    unversionedMigrations,
    flywayRemainsAuthoritative: flywayAuthoritative,
    hibernateSchemaGenerationDisabled: hibernateDdlDisabled,
    destructiveResetUtilityAbsent: !destructiveResetUtilityPresent,
    nonFlywaySqlResourcesAbsent: nonFlywaySqlResources.length === 0,
    sqlInitializationDisabled,
    historicalCreateSetMatches,
    singleCreateOwnerPerTable: tablesWithMultipleCreateSites.length === 0,
    applicationConfigFilesScanned: applicationConfigs.map(file => file.path),
    flywayDisabledProfileOverrideAbsent: !flywayDisabledOverride,
    hibernateSchemaCreationOverrideAbsent: !hibernateDdlGenerationEnabled,
  },
  limitations: [
    'Lexical source scan only; comments and string literals can create false-positive references. Exact identifier scanning includes checked-in frontend, backend, scripts and workflows, but not external systems.',
    'Dynamically assembled SQL, stored procedures, triggers, external writers and runtime-generated identifiers are not resolved.',
    'The CREATE-set comparison is source history, not a live Oracle object inventory or final table count after forward drops.',
    'Migration source presence does not prove a migration has been applied in an environment.',
    'Only checked-in application*.yml/yaml/properties files are scanned; environment variables and external deployment overrides are not visible to this source audit.',
    'This report is not a substitute for full DDL/JPA/JDBC column, index and constraint reconciliation.',
  ],
};

if (process.argv.includes('--check')) {
  const hasVersion = version => versions.some(candidate => compareVersions(candidate, version) === 0);
  const failures = [];
  if (!report.checks.negotiationTablesOwnedByV14) {
    failures.push(negotiationOwner + ' must be the sole CREATE owner for: ' + misplacedNegotiationTables.join(', '));
  }
  if (!foundation) failures.push('Fresh Oracle V1 foundation is missing.');
  if (missingFoundationTables.length || unexpectedFoundationTables.length) failures.push('Foundation table manifest mismatch. Missing: ' + missingFoundationTables.join(', ') + '; unexpected: ' + unexpectedFoundationTables.join(', '));
  if (duplicateFoundationOwners.length) failures.push('Foundation tables have multiple CREATE owners: ' + duplicateFoundationOwners.join(', '));
  if (foundationTables.includes('NEGOTIATION_CHATS') || foundationTables.includes('CHAT_MESSAGES')) failures.push('Negotiation tables must be created only by V14.');
  if (migrations.length < 59) failures.push('Expected at least 59 tracked migration source files.');
  if (!hasVersion('14') || !hasVersion('22.1') || !hasVersion('71')) failures.push('Expected migration coverage for V14, V22.1 and V71.');
  if (!report.checks.requiredObjectsPresent) failures.push('Required order/route objects are missing from migration source.');
  if (!report.checks.deliveryRouteTablesReferencedByDeliveryService) failures.push('DeliveryService route-table SQL references are incomplete.');
  if (!report.checks.ordersMappedByOrderEntity) failures.push('OrderEntity @Table mapping for ORDERS was not found.');
  if (!report.checks.migrationVersionsUnique) failures.push('Duplicate Flyway migration versions were found: ' + duplicateMigrationVersions.join(', '));
  if (!report.checks.allMigrationsVersioned) failures.push('Unversioned migration files were found: ' + unversionedMigrations.join(', '));
  if (!report.checks.flywayRemainsAuthoritative) failures.push('Flyway SQL/Java migration authority must remain enabled for Oracle.');
  if (!report.checks.hibernateSchemaGenerationDisabled) failures.push('Hibernate schema generation must remain disabled (ddl-auto none/validate).');
  if (!report.checks.destructiveResetUtilityAbsent) failures.push('A destructive Oracle reset utility must not be merged into the application repository.');
  if (!report.checks.nonFlywaySqlResourcesAbsent) failures.push('Non-Flyway SQL resources must not be packaged in the application: ' + nonFlywaySqlResources.join(', '));
  if (!report.checks.sqlInitializationDisabled) failures.push('Spring SQL initialization must remain disabled (spring.sql.init.mode: never) in checked-in application profiles.');
  failures.push(...ownerErrors);
  if (unregisteredCreatedTables.length) failures.push('Migration CREATE tables outside historical register: ' + unregisteredCreatedTables.join(', '));
  if (registeredTablesWithoutCreate.length) failures.push('Historical application tables missing from migration CREATE sites: ' + registeredTablesWithoutCreate.join(', '));
  if (!report.checks.singleCreateOwnerPerTable) failures.push('Tables with multiple migration CREATE owners: ' + tablesWithMultipleCreateSites.map(({ name }) => name).join(', '));
  if (flywayDisabledOverride) failures.push('A profile-specific application config disables Flyway.');
  if (hibernateDdlGenerationEnabled) failures.push('A profile-specific application config enables Hibernate schema creation/update.');
  if (failures.length) {
    console.error(failures.join('\n'));
    process.exitCode = 1;
  } else {
    console.log('Schema ownership source audit passed: ' + migrations.length + ' migrations, ' + migrationObjects.size + ' discovered object names, V' + versions[0] + '–V' + versions[versions.length - 1] + '.');
    console.log('Required order/route migration objects and DeliveryService/OrderEntity source references are present.');
    console.log('This is a lexical inventory only; inspect the emitted report without --check for the full mapping.');
  }
} else {
  console.log(JSON.stringify(report, null, 2));
}
