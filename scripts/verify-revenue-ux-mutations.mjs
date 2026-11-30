import assert from 'node:assert/strict';
import { mkdtempSync, mkdirSync, copyFileSync, readFileSync, writeFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, dirname } from 'node:path';
import { spawnSync } from 'node:child_process';

const root = process.cwd();
const scratch = mkdtempSync(join(tmpdir(), 'kurali-revenue-ux-mutation-'));

function copy(relativePath) {
  const destination = join(scratch, relativePath);
  mkdirSync(dirname(destination), { recursive: true });
  copyFileSync(join(root, relativePath), destination);
  return destination;
}

function mutate(relativePath, before, after, useLast = false) {
  const path = copy(relativePath);
  const original = readFileSync(path, 'utf8');
  const index = useLast ? original.lastIndexOf(before) : original.indexOf(before);
  assert.notEqual(index, -1, 'Mutation target not found: ' + relativePath);
  const changed = original.slice(0, index) + after + original.slice(index + before.length);
  writeFileSync(path, changed);
}

function expectNamedTestToFail(testPath, expectedName, label) {
  const result = spawnSync(process.execPath, ['--import', 'tsx', '--test', join(scratch, testPath)], {
    cwd: root,
    encoding: 'utf8',
  });
  const output = (result.stdout || '') + (result.stderr || '');
  assert.notEqual(result.status, 0, label + ': mutation unexpectedly passed');
  const escaped = expectedName.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  assert.match(output, new RegExp('not ok \\d+ - ' + escaped), label + ': expected test did not fail');
}

try {
  copy('tests/buyerPaymentPanelActions.test.ts');
  copy('src/components/Buyer/BuyerSellerPaymentPanel.tsx');
  mutate(
    'src/features/buyer/buyerPaymentPanelActions.ts',
    "    if (error instanceof Error && error.message.includes('404')) return [];",
    '    // mutation: 404 no longer maps to an empty state',
  );
  expectNamedTestToFail(
    'tests/buyerPaymentPanelActions.test.ts',
    'a 404 remains a non-error empty payment state and does not call another endpoint',
    'buyer payment 404 guard',
  );
  rmSync(scratch, { recursive: true, force: true });
  mkdirSync(scratch, { recursive: true });

  copy('tests/sellerBillingUx.test.ts');
  copy('src/components/Seller/SellerBillingWorkspace.tsx');
  mutate(
    'src/features/seller/sellerBillingActions.ts',
    "    if (!response.ok) throw new Error(responseErrorMessage(body, 'Request failed (' + response.status + ')'));",
    '    // mutation: HTTP error response guard removed',
  );
  expectNamedTestToFail(
    'tests/sellerBillingUx.test.ts',
    'seller billing read action propagates an API failure for the UI retry state',
    'seller billing HTTP response guard',
  );
  rmSync(scratch, { recursive: true, force: true });
  mkdirSync(scratch, { recursive: true });

  copy('tests/sellerBillingUx.test.ts');
  copy('src/components/Seller/SellerBillingWorkspace.tsx');
  mutate(
    'src/features/seller/sellerBillingActions.ts',
    '      if (!response.ok) {',
    '      if (false) {',
    true,
  );
  expectNamedTestToFail(
    'tests/sellerBillingUx.test.ts',
    'invoice download action returns a PDF blob and reports a failed download',
    'seller invoice download error guard',
  );

  process.stdout.write('Revenue UX mutation checks passed: all 3 removed guards caused their named tests to fail.\\n');
} finally {
  rmSync(scratch, { recursive: true, force: true });
}
