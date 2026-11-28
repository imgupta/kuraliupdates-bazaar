#!/usr/bin/env node
/**
 * Dependency-free TypeScript/TSX complexity inventory.
 * A conservative lexer finds block-bodied functions/methods and counts
 * branching tokens. Values are heuristics, not compiler or Sonar scores.
 */
import fs from 'node:fs';
import path from 'node:path';
import process from 'node:process';

const args = process.argv.slice(2);
const outputIndex = args.indexOf('--output-dir');
const outputDir = outputIndex >= 0 ? args[outputIndex + 1] : 'artifacts/complexity';
const sourceFiles = [];
const functions = [];
const roots = ['src'];
const extensions = new Set(['.ts', '.tsx']);
const controlWords = new Set(['if', 'for', 'while', 'switch', 'catch', 'with']);
const decisions = new Set(['if', 'for', 'while', 'do', 'catch', 'case', '?', '&&', '||', '??']);

function walk(directory) {
  if (!fs.existsSync(directory)) return;
  for (const entry of fs.readdirSync(directory, { withFileTypes: true })) {
    const file = path.join(directory, entry.name);
    if (entry.isDirectory()) walk(file);
    else if (entry.isFile() && extensions.has(path.extname(entry.name)) &&
      !/(\.test|\.spec)\.[jt]sx?$/.test(entry.name)) sourceFiles.push(file);
  }
}

// Keep only syntax-bearing tokens; comments and quoted text are intentionally skipped.
function tokenize(source) {
  const tokens = [];
  let i = 0, line = 1;
  const push = (value, startLine) => tokens.push({ value, line: startLine });
  while (i < source.length) {
    const ch = source[i], next = source[i + 1];
    if (ch === '\n') { line++; i++; continue; }
    if (/\s/.test(ch)) { i++; continue; }
    if (ch === '/' && next === '/') {
      while (i < source.length && source[i] !== '\n') i++;
      continue;
    }
    if (ch === '/' && next === '*') {
      i += 2;
      while (i < source.length && !(source[i] === '*' && source[i + 1] === '/')) {
        if (source[i] === '\n') line++;
        i++;
      }
      i += 2;
      continue;
    }
    if (ch === '"' || ch === "'" || ch === '`') {
      const quote = ch, startLine = line;
      i++;
      while (i < source.length) {
        if (source[i] === '\\') { i += 2; continue; }
        if (source[i] === '\n') line++;
        if (source[i++] === quote) break;
      }
      push('<literal>', startLine);
      continue;
    }
    const startLine = line;
    if (/[A-Za-z_$]/.test(ch)) {
      const start = i++;
      while (i < source.length && /[\w$]/.test(source[i])) i++;
      push(source.slice(start, i), startLine);
      continue;
    }
    const op = ['=>', '&&', '||', '??', '?.', '===', '!==', '==', '!=', '>=', '<=', '++', '--']
      .find(value => source.startsWith(value, i));
    if (op) { push(op, startLine); i += op.length; continue; }
    push(ch, startLine);
    i++;
  }
  return tokens;
}

function matching(tokens, start, open, close) {
  let depth = 0;
  for (let i = start; i < tokens.length; i++) {
    if (tokens[i].value === open) depth++;
    if (tokens[i].value === close && --depth === 0) return i;
  }
  return -1;
}

function functionRanges(tokens) {
  const ranges = [];
  const inferArrowName = index => {
    for (let j = index - 1, limit = Math.max(0, index - 40); j >= limit; j--) {
      if ([';', '{', '}'].includes(tokens[j].value)) break;
      if (tokens[j].value === '=' && /^[\\w$]+$/.test(tokens[j - 1]?.value || '')) return tokens[j - 1].value;
      if (tokens[j].value === ':' && /^[\\w$]+$/.test(tokens[j - 1]?.value || '')) return tokens[j - 1].value;
    }
    return '<arrow>';
  };
  const addBlock = (open, name) => {
    const end = matching(tokens, open, '{', '}');
    if (end > open) ranges.push({ start: open, end, name, line: tokens[open].line });
  };
  for (let i = 0; i < tokens.length; i++) {
    if (tokens[i].value === 'function') {
      let open = i + 1, parens = 0, brackets = 0;
      for (; open < tokens.length; open++) {
        const v = tokens[open].value;
        if (v === '(') parens++;
        if (v === ')') parens--;
        if (v === '[') brackets++;
        if (v === ']') brackets--;
        if (v === '{' && parens === 0 && brackets === 0) break;
      }
      if (open < tokens.length) addBlock(open, tokens[i + 1]?.value || '<function>');
    }
    if (tokens[i].value === '=>' && tokens[i + 1]?.value === '{') {
      const prior = tokens[i - 1]?.value || '<callback>';
      addBlock(i + 1, prior.match(/^[\w$]+$/) ? prior : '<arrow>');
    }
    if (tokens[i].value === '{' && tokens[i - 1]?.value === ')') {
      let open = i - 1, depth = 0;
      for (; open >= 0; open--) {
        if (tokens[open].value === ')') depth++;
        if (tokens[open].value === '(' && --depth === 0) break;
      }
      const candidate = tokens[open - 1]?.value;
      if (candidate && /^[\w$]+$/.test(candidate) && !controlWords.has(candidate) &&
          candidate !== 'function' && tokens[open - 2]?.value !== '=>') {
        addBlock(i, candidate);
      }
    }
  }
  const unique = new Map();
  for (const range of ranges) unique.set(range.start + ':' + range.end, range);
  return [...unique.values()].sort((a, b) => a.start - b.start || b.end - a.end);
}

function measure(tokens, fn, allRanges) {
  let cyclomatic = 1, cognitive = 0, previousLogical = null;
  const nested = allRanges.filter(other => other !== fn && other.start > fn.start && other.end < fn.end);
  const controlOpen = new Set();
  for (let i = fn.start + 1; i < fn.end; i++) {
    const value = tokens[i].value;
    if (['if', 'for', 'while', 'switch', 'catch'].includes(value)) {
      let cursor = i + 1;
      if (tokens[cursor]?.value === '(') {
        const close = matching(tokens, cursor, '(', ')');
        if (close > cursor && tokens[close + 1]?.value === '{') controlOpen.add(close + 1);
      } else if (value === 'switch' && tokens[cursor]?.value === '{') controlOpen.add(cursor);
    } else if (value === 'do' && tokens[i + 1]?.value === '{') {
      controlOpen.add(i + 1);
    } else if (value === 'else' && tokens[i + 1]?.value !== 'if' && tokens[i + 1]?.value === '{') {
      controlOpen.add(i + 1);
    }
  }
  const activeControls = [];
  for (let i = fn.start + 1; i < fn.end; i++) {
    const child = nested.find(range => range.start === i);
    if (child) { i = child.end; continue; }
    const value = tokens[i].value;
    if (value === '{') {
      if (controlOpen.has(i)) activeControls.push(matching(tokens, i, '{', '}'));
      continue;
    }
    if (value === '}') {
      while (activeControls.length && activeControls[activeControls.length - 1] === i) activeControls.pop();
      continue;
    }
    if (['if', 'for', 'while', 'do', 'switch', 'catch'].includes(value)) {
      cyclomatic++;
      cognitive += 1 + activeControls.length;
      previousLogical = null;
    } else if (value === 'case') {
      cyclomatic++;
      previousLogical = null;
    } else if (value === 'else') {
      cognitive++;
      previousLogical = null;
    } else if (['&&', '||', '??'].includes(value)) {
      cyclomatic++;
      if (previousLogical !== value) cognitive++;
      previousLogical = value;
    } else if (value === '?') {
      // Ignore optional-property/type markers (?:); count ternaries/conditional types.
      if (tokens[i + 1]?.value !== ':' && tokens.slice(i + 1, Math.min(fn.end, i + 40)).some(t => t.value === ':')) {
        cyclomatic++;
        cognitive++;
      }
      previousLogical = null;
    } else {
      previousLogical = null;
    }
  }
  return { name: fn.name, line: fn.line, cyclomatic, cognitive };
}

for (const root of roots) walk(root);
for (const file of sourceFiles) {
  const tokens = tokenize(fs.readFileSync(file, 'utf8'));
  const ranges = functionRanges(tokens);
  for (const fn of ranges) {
    functions.push({
      file: file.replaceAll(path.sep, '/'),
      ...measure(tokens, fn, ranges),
      lines: tokens[fn.end].line - fn.line + 1
    });
  }
}
functions.sort((a, b) => b.cognitive - a.cognitive || b.cyclomatic - a.cyclomatic);
const report = {
  generatedAt: new Date().toISOString(),
  analyzer: 'Dependency-free lexical complexity heuristic',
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
  `- Detected block-bodied functions/methods: **${report.functions}**`,
  `- Functions above warning thresholds: **${report.overThreshold}**`,
  '- Cyclomatic warning: **> 10**',
  '- Cognitive warning: **> 15**',
  '',
  'Lexical estimates only: comments and quoted literals are skipped; nested function bodies are excluded from their parent metric. Expression-bodied arrows and some overloaded/macro-like constructs are not separately measured.',
  '',
  '| Function | Location | Lines | Cyclomatic | Cognitive |',
  '|---|---|---:|---:|---:|',
  ...report.topFunctions.slice(0, 30).map(fn =>
    `| \`${fn.name.replaceAll('|', '\\|')}\` | \`${fn.file}:${fn.line}\` | ${fn.lines} | ${fn.cyclomatic} | ${fn.cognitive} |`)
].join('\n') + '\n';
fs.writeFileSync(path.join(outputDir, 'typescript-complexity.md'), markdown);
console.log(markdown);
