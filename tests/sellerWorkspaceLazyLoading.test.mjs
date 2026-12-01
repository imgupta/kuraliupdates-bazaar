import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = path => fs.readFileSync(new URL(path, import.meta.url), 'utf8');
const portal = read('../src/features/seller/SellerPortal.tsx');
const loaders = read('../src/features/seller/ui/lazySellerWorkspaces.tsx');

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
      loaders,
      new RegExp('React\\.lazy\\(\\s*\\(\\) =>\\s*import\\([^)]*' + workspace + '[^)]*\\)'),
      workspace + ' must be dynamically imported',
    );
  }
  for (const workspace of workspaces) {
    assert.doesNotMatch(
      loaders,
      new RegExp("import \\{ " + workspace + " \\} from"),
      workspace + ' must not remain a static import',
    );
  }
});

test('lazy seller workspaces expose a consistent accessible loading state', () => {
  assert.match(loaders, /export const SellerWorkspaceLoading/);
  assert.match(loaders, /role="status" aria-live="polite"/);
  assert.equal((portal.match(/fallback=\{<SellerWorkspaceLoading \/>\}/g) || []).length, 8);
  assert.match(portal, /from '\.\/ui\/lazySellerWorkspaces'/);
});
