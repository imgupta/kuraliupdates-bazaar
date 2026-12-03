import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const source = readFileSync(new URL('../src/features/seller/SellerPortal.tsx', import.meta.url), 'utf8');
const loader = readFileSync(new URL('../src/components/Seller/SellerWorkspaceLoader.tsx', import.meta.url), 'utf8');

const workspaces = [
  'SellerOverviewWorkspace',
  'SellerOrdersWorkspace',
  'SellerInventoryWorkspace',
  'SellerPaymentWorkspace',
  'SellerReturnsWorkspace',
  'SellerComplaintsWorkspace',
  'SellerPurchaseInvoiceWorkspace',
  'SellerBillingWorkspace',
  'SellerDiscountsWorkspace',
  'SellerChatsWorkspace',
  'SellerStoreSettingsWorkspace',
];

test('seller workspaces are split into lazy-loaded chunks', () => {
  for (const name of workspaces) {
    assert.ok(source.includes(`const ${name} = lazy(() => import(`), `${name} must be loaded through React.lazy`);
    assert.ok(!source.includes(`import { ${name} } from`), `${name} must not be eagerly imported`);
  }
});

test('each lazy seller workspace has an accessible loading fallback', () => {
  assert.match(source, /const SellerWorkspaceLoading[\s\S]*?role="status"/);
  for (const tab of ['overview', 'orders', 'inventory', 'payments', 'returns', 'complaints', 'purchase', 'billing', 'discounts', 'chats', 'settings']) {
    const position = source.indexOf(`activeTab === '${tab}'`);
    assert.notEqual(position, -1, `missing ${tab} workspace`);
    const fragment = source.slice(position, position + 420);
    assert.match(fragment, /Suspense fallback=\{<SellerWorkspaceLoading \/>\}/, `${tab} needs a Suspense fallback`);
  }
});

test('seller workspace route and session navigation contract remain present', () => {
  assert.match(source, /kuraliupdates:seller-workspace:v1/);
  assert.match(source, /SELLER_WORKSPACE_TABS/);
  assert.ok(source.includes('sessionStorage.setItem'));
  assert.ok(source.includes('sessionStorage.getItem'));
});


test('lazy chunk failures are surfaced with an accessible full-reload recovery action', () => {
  assert.match(loader, /class SellerChunkErrorBoundary/);
  assert.match(loader, /getDerivedStateFromError/);
  assert.match(loader, /role="alert"/);
  assert.match(loader, /window\.location\.reload\(\)/);
  assert.match(loader, /Your saved seller data is not changed/);
});
