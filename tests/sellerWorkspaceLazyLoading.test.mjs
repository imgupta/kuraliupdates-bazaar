import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = path => fs.readFileSync(new URL(path, import.meta.url), 'utf8');
const portal = read('../src/features/seller/SellerPortal.tsx');

const workspaces = [
  'SellerOverviewWorkspace',
  'SellerOrdersWorkspace',
  'SellerInventoryWorkspace',
  'SellerPaymentWorkspace',
  'SellerReturnsWorkspace',
  'SellerComplaintsWorkspace',
  'SellerPurchaseInvoiceWorkspace',
  'SellerBillingWorkspace',
];

test('seller workspaces are code-split and loaded only when their tab is selected', () => {
  for (const workspace of workspaces) {
    assert.match(
      portal,
      new RegExp('React\\.lazy\\(\\(\\) => import\\([^)]*' + workspace + '[^)]*\\)'),
      workspace + ' must be dynamically imported',
    );
  }
  for (const workspace of workspaces) {
    assert.doesNotMatch(
      portal,
      new RegExp("import \\{ " + workspace + " \\} from"),
      workspace + ' must not remain a static import',
    );
  }
});

test('lazy seller workspaces expose a consistent accessible loading state', () => {
  assert.match(portal, /const SellerWorkspaceLoading/);
  assert.match(portal, /role="status" aria-live="polite"/);
  assert.equal((portal.match(/fallback=\{<SellerWorkspaceLoading \/>\}/g) || []).length, 8);
});
