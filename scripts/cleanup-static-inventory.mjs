#!/usr/bin/env node
/**
 * C1 static inventory for TypeScript types, comments, dependencies and config.
 * Static absence is never treated as proof that a package/export is unused.
 */
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const packageJson = JSON.parse(fs.readFileSync(path.join(root, 'package.json'), 'utf8'));
const roots = ['src', 'backend-java-spring/src/main/java', 'backend-java-spring/src/main/resources', 'scripts', 'tests', 'e2e', '.github/workflows'];
const extensions = new Set(['.ts', '.tsx', '.js', '.jsx', '.java', '.mjs', '.cjs', '.css', '.yml', '.yaml', '.properties']);
const tsExtensions = new Set(['.ts', '.tsx']);
const markers = [
  ['TODO', /\bTODO\b/gi], ['FIXME', /\bFIXME\b/gi], ['HACK', /\bHACK\b/gi],
  ['XXX', /\bXXX\b/gi], ['PR-history marker', /\bPR\d+\b/gi],
  ['legacy', /\blegacy\b/gi], ['deprecated', /\bdeprecated\b/gi],
  ['fallback', /\bfallback\b/gi], ['compatibility', /\bcompatib(?:ility|le)\b/gi],
];
const files = [];
function walk(dir) {
  if (!fs.existsSync(dir)) return;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (['node_modules', '.git', 'dist', 'build', 'target'].includes(entry.name)) continue;
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(full);
    else if (entry.isFile() && extensions.has(path.extname(entry.name))) files.push(full);
  }
}
for (const item of roots) walk(path.join(root, item));
for (const entry of fs.readdirSync(root, { withFileTypes: true })) {
  if (entry.isFile() && extensions.has(path.extname(entry.name))) files.push(path.join(root, entry.name));
}
const uniqueFiles = [...new Set(files)].sort();
const markerCounts = Object.fromEntries(markers.map(item => [item[0], 0]));
const markerExamples = [];
const config = new Map();
const deps = { ...packageJson.dependencies, ...packageJson.devDependencies };
const depUsage = new Map(Object.keys(deps).map(name => [name, { count: 0, files: new Set() }]));
let anyCount = 0, exportCount = 0, commentCount = 0, tsFiles = 0, tsLines = 0;

function recordComment(file, value, line) {
  commentCount += 1;
  for (const item of markers) {
    item[1].lastIndex = 0;
    for (const match of value.matchAll(item[1])) {
      markerCounts[item[0]] += 1;
      if (markerExamples.length < 200) markerExamples.push({
        marker: item[0], file: path.relative(root, file).replaceAll(path.sep, '/'),
        line, excerpt: value.trim().slice(0, 180),
      });
    }
  }
}
function scanNonTsComments(file, source) {
  let i = 0, line = 1;
  while (i < source.length) {
    const ch = source[i];
    if (ch === '\n') { line += 1; i += 1; continue; }
    if (ch === '"' || ch === "'" || ch === String.fromCharCode(96)) {
      const quote = ch; i += 1;
      while (i < source.length) {
        if (source[i] === '\\') { if (source[i + 1] === '\n') line += 1; i += 2; }
        else if (source[i] === quote) { i += 1; break; }
        else { if (source[i] === '\n') line += 1; i += 1; }
      }
      continue;
    }
    if (ch === '/' && source[i + 1] === '/') {
      const startLine = line, start = i; i += 2;
      while (i < source.length && source[i] !== '\n') i += 1;
      recordComment(file, source.slice(start, i), startLine);
      continue;
    }
    if (ch === '/' && source[i + 1] === '*') {
      const startLine = line, start = i; i += 2;
      while (i < source.length && !(source[i] === '*' && source[i + 1] === '/')) {
        if (source[i] === '\n') line += 1;
        i += 1;
      }
      i = Math.min(source.length, i + 2);
      recordComment(file, source.slice(start, i), startLine);
      continue;
    }
    i += 1;
  }
}

function scanTypeScriptTokens(source) {
  const tokens = [];
  let i = 0;
  while (i < source.length) {
    const ch = source[i], next = source[i + 1];
    if (/\s/.test(ch)) { i += 1; continue; }
    if (ch === '/' && next === '/') {
      i += 2;
      while (i < source.length && source[i] !== '\n') i += 1;
      continue;
    }
    if (ch === '/' && next === '*') {
      i += 2;
      while (i < source.length && !(source[i] === '*' && source[i + 1] === '/')) i += 1;
      i = Math.min(source.length, i + 2);
      continue;
    }
    if (ch === '"' || ch === "'" || ch === String.fromCharCode(96)) {
      const quote = ch;
      i += 1;
      while (i < source.length) {
        if (source[i] === '\\') i += 2;
        else if (source[i] === quote) { i += 1; break; }
        else i += 1;
      }
      continue;
    }
    if (/[A-Za-z_$]/.test(ch)) {
      const start = i++;
      while (i < source.length && /[A-Za-z0-9_$]/.test(source[i])) i += 1;
      tokens.push(source.slice(start, i));
      continue;
    }
    if (['{', '}', '(', ')', '[', ']', ';', ',', ':', '=', '<', '>'].includes(ch)) tokens.push(ch);
    i += 1;
  }
  return tokens;
}

function packageName(specifier) {
  if (!specifier || specifier.startsWith('.') || specifier.startsWith('/') || specifier.startsWith('#')) return null;
  const parts = specifier.split('/');
  return specifier.startsWith('@') ? parts.slice(0, 2).join('/') : parts[0];
}

for (const file of uniqueFiles) {
  const source = fs.readFileSync(file, 'utf8');
  const relative = path.relative(root, file).replaceAll(path.sep, '/');
  const ext = path.extname(file);
  if (tsExtensions.has(ext)) {
    tsFiles += 1;
    tsLines += source.split(/\r?\n/).length - (source.endsWith('\n') ? 1 : 0);
    const tokens = scanTypeScriptTokens(source);
    anyCount += tokens.filter(token => token === 'any').length;
    for (let index = 0; index < tokens.length; index += 1) {
      if (tokens[index] !== 'export') continue;
      let next = index + 1;
      while (['default', 'declare', 'abstract', 'async'].includes(tokens[next])) next += 1;
      if (['function', 'class', 'interface', 'type', 'enum', 'const', 'let', 'var'].includes(tokens[next])) exportCount += 1;
      else if (tokens[next] === '=') exportCount += 1;
    }
    scanNonTsComments(file, source);
  } else if (['.java', '.js', '.jsx', '.mjs', '.cjs'].includes(ext)) {
    scanNonTsComments(file, source);
  }
  if (source.includes('--import tsx') && depUsage.has('tsx')) {
    const usage = depUsage.get('tsx'); usage.count += 1; usage.files.add(relative);
  }
  const imports = /\b(?:from\s*|import\s+(?:\(\s*)?|require\s*\(\s*|@import\s+)['"]([^'"]+)['"]/g;
  for (const match of source.matchAll(imports)) {
    const name = packageName(match[1]), usage = name ? depUsage.get(name) : null;
    if (usage) { usage.count += 1; usage.files.add(relative); }
  }
  const configPatterns = [
    /\bimport\.meta\.env\.([A-Z][A-Z0-9_]*)/g,
    /\bprocess\.env\.([A-Z][A-Z0-9_]*)/g,
    /\bSystem\.getenv\s*\(\s*["']([^"']+)["']\s*\)/g,
    /\bSystem\.getProperty\s*\(\s*["']([^"']+)["']\s*\)/g,
    /@Value\s*\(\s*["']\$\{([^}:]+)(?::[^}]*)?\}["']\s*\)/g,
    /\$\{([A-Z][A-Z0-9_]+)(?::[^}]*)?\}/g,
  ];
  for (const pattern of configPatterns) for (const match of source.matchAll(pattern)) {
    const refs = config.get(match[1]) || new Set();
    refs.add(relative); config.set(match[1], refs);
  }
}

const dependencies = Object.entries(deps).map(([name, version]) => {
  const usage = depUsage.get(name);
  return { name, version, staticImportSites: usage.count, files: [...usage.files].sort(),
    disposition: name.startsWith('@types/') ? 'Type declaration package; compiler-resolved' : usage.count ? 'Static import or CLI usage found' : 'No static import found; manual review only' };
});
const configurationKeys = [...config.entries()].sort(([a], [b]) => a.localeCompare(b)).map(([key, refs]) => ({
  key, files: [...refs].sort(), featureFlagCandidate: /FEATURE|ENABLE|DISABLE|FLAG|BATCH|OTP|EXPERIMENT|ROLLOUT/i.test(key),
}));
const report = {
  scannedFiles: uniqueFiles.length, typescriptFiles: tsFiles, typescriptLines: tsLines,
  typescriptAnyKeywordCount: anyCount, exportedDeclarationCount: exportCount,
  sourceCommentsScanned: commentCount, commentMarkerCounts: markerCounts,
  commentMarkerExamples: markerExamples, directDependencies: dependencies,
  noStaticImportDependencyCandidates: dependencies.filter(item => item.staticImportSites === 0 && !item.name.startsWith('@types/')).map(item => item.name),
  configurationKeyCount: configurationKeys.length, configurationKeys,
  featureFlagCandidates: configurationKeys.filter(item => item.featureFlagCandidate),
  limitations: [
    'TypeScript any count is a dependency-free lexical identifier count in .ts/.tsx files; comments and quoted strings/templates are excluded, but type context is not inferred.',
    'Comment marker counts are lexical matches inside recognized line/block comments; JavaScript template-expression comments may be skipped.',
    'Dependency usage is a static import/require scan; framework plugins, reflection, CSS directives and dynamic package-name construction require manual review.',
    'Export count is a dependency-free lexical count of exported declaration keywords; it is an inventory, not an unused-export detector. Re-exports and external consumers require manual review.',
    'Configuration keys are direct source references; provider dashboard values and externally injected secrets are not discoverable from source.',
  ],
};
console.log('C1 static inventory report');
console.log(JSON.stringify(report, null, 2));
if (process.env.GITHUB_STEP_SUMMARY) {
  const summary = [
    '# C1 static source inventory', '',
    '- Scanned source files: **' + report.scannedFiles + '**',
    '- TypeScript files / lines: **' + report.typescriptFiles + ' / ' + report.typescriptLines.toLocaleString() + '**',
    '- TypeScript AST any keyword nodes: **' + report.typescriptAnyKeywordCount + '**',
    '- Exported declarations inventoried (not unused proof): **' + report.exportedDeclarationCount + '**',
    '- Source comments scanned: **' + report.sourceCommentsScanned + '**',
    ...Object.entries(report.commentMarkerCounts).map(entry => '- Comment marker ' + entry[0] + ': **' + entry[1] + '**'),
    '- Direct package dependencies inventoried: **' + report.directDependencies.length + '**',
    '- Dependencies with no static import (manual review only): **' + report.noStaticImportDependencyCandidates.length + '**',
    '- Direct configuration keys discovered: **' + report.configurationKeyCount + '**',
    '- Feature-flag-like configuration keys: **' + report.featureFlagCandidates.length + '**', '',
    'No dependency or export is removed by this report. Static absence is not deletion proof.',
  ].join('\n');
  fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, summary + '\n');
}
