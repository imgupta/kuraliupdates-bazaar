#!/usr/bin/env node
/**
 * TypeScript/TSX function-level complexity inventory using the TypeScript AST.
 * Cyclomatic and cognitive values are estimates from syntax decisions, not
 * SonarQube-equivalent scores. Nested functions are measured independently.
 */
import fs from 'node:fs';
import path from 'node:path';
import process from 'node:process';
import * as ts from 'typescript';

const args = process.argv.slice(2);
const outputIndex = args.indexOf('--output-dir');
const outputDir = outputIndex >= 0 ? args[outputIndex + 1] : 'artifacts/complexity';
const roots = ['src'];
const extensions = new Set(['.ts', '.tsx']);
const decisions = new Set([
  ts.SyntaxKind.IfStatement,
  ts.SyntaxKind.ForStatement,
  ts.SyntaxKind.ForInStatement,
  ts.SyntaxKind.ForOfStatement,
  ts.SyntaxKind.WhileStatement,
  ts.SyntaxKind.DoStatement,
  ts.SyntaxKind.CatchClause,
  ts.SyntaxKind.ConditionalExpression
]);
const functions = [];
const sourceFiles = [];

function walk(directory) {
  if (!fs.existsSync(directory)) return;
  for (const entry of fs.readdirSync(directory, { withFileTypes: true })) {
    const fullPath = path.join(directory, entry.name);
    if (entry.isDirectory()) walk(fullPath);
    else if (entry.isFile() && extensions.has(path.extname(entry.name)) &&
      !/(\.test|\.spec)\.[jt]sx?$/.test(entry.name)) sourceFiles.push(fullPath);
  }
}

function isFunctionLike(node) {
  return ts.isFunctionDeclaration(node) || ts.isFunctionExpression(node) ||
    ts.isArrowFunction(node) || ts.isMethodDeclaration(node) ||
    ts.isGetAccessorDeclaration(node) || ts.isSetAccessorDeclaration(node) ||
    ts.isConstructorDeclaration(node);
}

function functionName(node, source) {
  if (node.name?.getText) return node.name.getText(source);
  if (ts.isVariableDeclaration(node.parent) && ts.isIdentifier(node.parent.name)) return node.parent.name.text;
  if (ts.isPropertyAssignment(node.parent)) return node.parent.name.getText(source);
  return '<anonymous>';
}

function measureFunction(root, source) {
  let cyclomatic = 1;
  let cognitive = 0;
  const visit = (node, nesting, isRoot = false) => {
    if (!isRoot && isFunctionLike(node)) return;
    if (decisions.has(node.kind)) {
      cyclomatic += 1;
      cognitive += 1 + nesting;
      const nested = node.kind === ts.SyntaxKind.IfStatement ||
        node.kind === ts.SyntaxKind.ForStatement || node.kind === ts.SyntaxKind.ForInStatement ||
        node.kind === ts.SyntaxKind.ForOfStatement || node.kind === ts.SyntaxKind.WhileStatement ||
        node.kind === ts.SyntaxKind.DoStatement || node.kind === ts.SyntaxKind.CatchClause ||
        node.kind === ts.SyntaxKind.ConditionalExpression;
      ts.forEachChild(node, child => visit(child, nesting + (nested ? 1 : 0)));
      return;
    }
    if (ts.isSwitchStatement(node)) {
      const clauses = node.caseBlock.clauses;
      const cases = clauses.filter(clause => ts.isCaseClause(clause)).length;
      cyclomatic += cases;
      cognitive += 1 + nesting;
      for (const clause of clauses) {
        ts.forEachChild(clause, child => visit(child, nesting + 1));
      }
      return;
    }
    if (ts.isBinaryExpression(node) &&
      [ts.SyntaxKind.AmpersandAmpersandToken, ts.SyntaxKind.BarBarToken,
       ts.SyntaxKind.QuestionQuestionToken].includes(node.operatorToken.kind)) {
      cyclomatic += 1;
      // A run of the same logical operator is one cognitive sequence.
      const parentSame = ts.isBinaryExpression(node.parent) &&
        node.parent.operatorToken.kind === node.operatorToken.kind;
      if (!parentSame) cognitive += 1;
    }
    if (ts.isConditionalTypeNode?.(node)) cyclomatic += 1;
    ts.forEachChild(node, child => visit(child, nesting));
  };
  if (root.body) visit(root.body, 0, true);
  const start = source.getLineAndCharacterOfPosition(root.getStart(source)).line + 1;
  const end = source.getLineAndCharacterOfPosition(root.end).line + 1;
  return {
    name: functionName(root, source),
    line: start,
    endLine: end,
    lines: end - start + 1,
    cyclomatic,
    cognitive
  };
}

for (const root of roots) walk(root);
for (const file of sourceFiles) {
  const source = ts.createSourceFile(file, fs.readFileSync(file, 'utf8'), ts.ScriptTarget.Latest, true,
    file.endsWith('.tsx') ? ts.ScriptKind.TSX : ts.ScriptKind.TS);
  const visit = node => {
    if (isFunctionLike(node) && node.body) {
      functions.push({ file: file.replaceAll(path.sep, '/'), ...measureFunction(node, source) });
    }
    ts.forEachChild(node, visit);
  };
  visit(source);
}

functions.sort((a, b) => b.cognitive - a.cognitive || b.cyclomatic - a.cyclomatic);
const report = {
  generatedAt: new Date().toISOString(),
  analyzer: 'TypeScript compiler AST (repository-owned heuristic)',
  scope: roots,
  sourceFiles: sourceFiles.length,
  functions: functions.length,
  thresholds: { cyclomaticWarning: 10, cognitiveWarning: 15 },
  overThreshold: functions.filter(fn => fn.cyclomatic > 10 || fn.cognitive > 15).length,
  topFunctions: functions.slice(0, 50),
  allFunctions: functions
};
fs.mkdirSync(outputDir, { recursive: true });
fs.writeFileSync(path.join(outputDir, 'typescript-complexity.json'), JSON.stringify(report, null, 2) + '\n');
const markdown = [
  '# TypeScript complexity baseline',
  '',
  `Generated: ${report.generatedAt}`,
  '',
  `- Source files: **${report.sourceFiles}**`,
  `- Functions/methods: **${report.functions}**`,
  `- Functions above warning thresholds: **${report.overThreshold}**`,
  '- Cyclomatic warning: **> 10**',
  '- Cognitive warning: **> 15**',
  '',
  'These are AST-based estimates, not SonarQube scores. Logical operator sequences and switch cases are counted using the documented repository heuristic.',
  '',
  '| Function | Location | Lines | Cyclomatic | Cognitive |',
  '|---|---|---:|---:|---:|',
  ...report.topFunctions.slice(0, 30).map(fn =>
    `| \`${fn.name.replaceAll('|', '\\|')}\` | \`${fn.file}:${fn.line}\` | ${fn.lines} | ${fn.cyclomatic} | ${fn.cognitive} |`)
].join('\n') + '\n';
fs.writeFileSync(path.join(outputDir, 'typescript-complexity.md'), markdown);
console.log(markdown);
