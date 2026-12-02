import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const source = readFileSync(new URL('../src/features/seller/SellerPortal.tsx', import.meta.url), 'utf8');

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

test('seller workspaces are split into lazy-loaded chunks', () => {
  for (const name of workspaces) {
    assert.match(
      source,
      new RegExp(`const ${name} = lazy\\(\\(\\) => import\\(`),
      `${name} must be loaded through React.lazy`,
    );
    assert.doesNotMatch(
      source,
      new RegExp(`import \\{ ${name} \\} from`),
      `${name} must not be eagerly imported`,
    );
  }
});

test('each lazy seller workspace has an accessible loading fallback', () => {
  assert.match(source, /const SellerWorkspaceLoading[\\s\\S]*?role="status"/);
  for (const tab of ['overview', 'orders', 'inventory', 'payments', 'returns', 'complaints', 'purchase', 'billing']) {
    const position = source.indexOf(`activeTab === '${tab}'`);
    assert.notEqual(position, -1, `missing ${tab} workspace`);
    const fragment = source.slice(position, position + 420);
    assert.match(fragment, /Suspense fallback=\{<SellerWorkspaceLoading \/>\}/, `${tab} needs a Suspense fallback`);
  }
});

test('seller workspace route and session navigation contract remain present', () => {
  assert.match(source, /kuraliupdates:seller-workspace:v1/);
  assert.match(source, /SELLER_WORKSPACE_TABS/);
  assert.match(source, /sessionStorage\\.setItem/);
  assert.match(source, /sessionStorage\\.getItem/);
});
