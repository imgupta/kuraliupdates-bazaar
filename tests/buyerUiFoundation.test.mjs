import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
const read = path => readFileSync(new URL(path, import.meta.url), 'utf8');
test('buyer portal exposes the complete primary navigation without replacing existing account workflows',()=>{
 const portal=read('../src/features/buyer/BuyerPortal.tsx');const account=read('../src/components/Buyer/BuyerAccountPage.tsx');
 for(const label of ['Shop','Daily Help','Orders','Account','Help']) assert.ok(portal.includes(label),label);
 for(const section of ['orders','addresses','dailyHelpHistory','help','profile']) assert.ok(account.includes(section),section);
 assert.match(portal,/aria-label="Buyer navigation"/);assert.match(portal,/safe-area-inset-bottom/);
});
test('shared UI kit and Indian Rupee formatter are dependency-free and accessible by default',()=>{
 const ui=read('../src/shared/ui/index.tsx');const money=read('../src/shared/formatters/money.ts');
 for(const name of ['Button','IconButton','Card','Badge','Stat','Sheet','Modal','Tabs','Field','Input','Select','Skeleton','EmptyState','ErrorState','Toast','Money','PageHeader']) assert.match(ui,new RegExp('export const '+name+'\\b'),name);
 assert.match(ui,/focus-visible:outline/);assert.match(ui,/aria-modal="true"/);assert.match(money,/en-IN/);
 const productCard=read('../src/components/Buyer/ProductCard.tsx');const cart=read('../src/components/Buyer/CartDrawer.tsx');const checkout=read('../src/components/Buyer/CheckoutModal.tsx');
 assert.match(productCard,/formatINR/);assert.match(cart,/formatINR/);assert.match(cart,/shared\/ui/);assert.match(checkout,/import \{ Button \} from '\.\.\/\.\.\/shared\/ui'/);
});
