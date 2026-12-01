import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
const read = path => readFileSync(new URL(path, import.meta.url), 'utf8');
test('buyer portal exposes the complete primary navigation without replacing existing account workflows',()=>{
 const portal=read('../src/features/buyer/BuyerPortal.tsx');const account=read('../src/features/buyer-account/ui/BuyerAccountPage.tsx');
 for(const label of ['Shop','Daily Help','Orders','Account','Help']) assert.ok(portal.includes(label),label);
 for(const section of ['orders','addresses','dailyHelpHistory','help','profile']) assert.ok(account.includes(section),section);
 assert.match(portal,/aria-label="Buyer navigation"/);assert.match(portal,/safe-area-inset-bottom/);
});
test('shared UI kit and Indian Rupee formatter are dependency-free and accessible by default',()=>{
 const ui=read('../src/shared/ui/index.tsx');const money=read('../src/shared/formatters/money.ts');
 for(const name of ['useDialogFocus','Button','IconButton','Card','Badge','Stat','Sheet','Modal','Tabs','Field','Input','Select','Skeleton','EmptyState','ErrorState','Toast','Money','PageHeader']) assert.match(ui,new RegExp('export const '+name+'\\b'),name);
 assert.match(ui,/focus-visible:outline/);assert.match(ui,/aria-modal="true"/);assert.match(money,/en-IN/);
 const productCard=read('../src/features/buyer-catalogue/ui/ProductCard.tsx');const cart=read('../src/features/buyer-cart-checkout/ui/CartDrawer.tsx');const checkout=read('../src/features/buyer-cart-checkout/ui/CheckoutModal.tsx');
 assert.match(productCard,/formatINR/);assert.match(cart,/formatINR/);assert.match(cart,/shared\/ui/);assert.match(checkout,/import \{ Button, useDialogFocus \} from '\.\.\.\/shared\/ui'/);
});

test('Buyer checkout hands the server-confirmed grouped order to its receipt and Seller cards use the shared order model',()=>{
 const portal=read('../src/features/buyer/BuyerPortal.tsx');
 const checkout=read('../src/features/buyer-cart-checkout/ui/CheckoutModal.tsx');
 const sellerOrders=read('../src/components/Seller/SellerOrdersWorkspace.tsx');
 const confirmation=read('../src/features/buyer-orders/ui/BuyerOrderConfirmation.tsx');
 assert.match(checkout,/onOrderPlaced\?\.\(created\)/);
 assert.match(checkout,/submitInFlightRef = useRef\(false\)/);assert.match(checkout,/isProcessing \|\| submitInFlightRef\.current/);assert.match(checkout,/submitInFlightRef\.current = true/);
 assert.match(portal,/onOrderPlaced=\{order => \{ setTrackingOrderId\(null\); setOrderConfirmation\(order\); \}\}/);
 assert.match(portal,/<BuyerOrderConfirmation/);
 assert.match(confirmation,/toBuyerOrderGroupViewModels/);
 assert.match(sellerOrders,/toSellerOrderViewModel/);
 assert.match(sellerOrders,/orderView\.itemCount/);
});

test('Buyer discovery, product details, seller comparison and negotiation use shared UI primitives',()=>{
 const details=read('../src/features/buyer-catalogue/ui/ProductDetailsModal.tsx');
 const compare=read('../src/features/buyer-catalogue/ui/CompareSellersModal.tsx');
 const negotiation=read('../src/features/buyer-catalogue/ui/NegotiationChatModal.tsx');
 const discovery=read('../src/features/buyer-catalogue/ui/OnlineShopHome.tsx');
 const home=read('../src/features/buyer-catalogue/ui/BuyerHome.tsx');
 for(const component of [details,compare,negotiation,discovery,home]) assert.match(component,/formatINR/);
 assert.match(details,/<Button/);assert.match(compare,/<Button/);assert.match(negotiation,/<Button/);assert.match(discovery,/<Button/);assert.match(home,/<Button/);
});

test('Buyer checkout, product, compare and negotiation dialogs support Escape and focus restoration',()=>{
 const ui=read('../src/shared/ui/index.tsx');
 for(const token of ['event.key === \'Escape\'','previouslyFocused?.focus()','dialog.addEventListener(\'keydown\'']) assert.ok(ui.includes(token),token);
 for(const path of ['ProductDetailsModal.tsx','CompareSellersModal.tsx','NegotiationChatModal.tsx']) {
  const component=read('../src/features/buyer-catalogue/ui/'+path);
  assert.match(component,/useDialogFocus/);
  assert.match(component,/aria-modal="true"/);
 }
 const checkout=read('../src/features/buyer-cart-checkout/ui/CheckoutModal.tsx');assert.match(checkout,/useDialogFocus/);assert.match(checkout,/aria-modal="true"/);
 const primitives=read('../src/shared/ui/index.tsx');assert.match(primitives,/useDialogFocus\(onClose,open\)/);
});

test('multi-store pickup checkout retains every seller order and shows all rows in the confirmation receipt',()=>{
 const operations=read('../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts');
 const confirmation=read('../src/features/buyer-orders/ui/BuyerOrderConfirmation.tsx');
 assert.match(operations,/const independentPickupCheckout = isStorePickupCheckout && confirmedOrders\.length > 1/);
 assert.match(operations,/const ordersForContext = independentPickupCheckout \? groupedBuyerOrders : \[buyerOrder\]/);
 assert.match(operations,/checkoutGroupOrders: confirmedOrders/);
 assert.match(confirmation,/groups\.flatMap\(group => group\.sellerOrders\)/);
 assert.match(confirmation,/sellerOrders\.map\(sellerOrder/);
});

test('Buyer account and Daily Help history use shared page, form, action and empty-state primitives',()=>{
 const account=read('../src/features/buyer-account/ui/BuyerAccountPage.tsx');
 assert.match(account,/import \{ Badge, Button, EmptyState, Input, PageHeader \} from '\.\.\.\/shared\/ui'/);
 assert.match(account,/<PageHeader eyebrow="Buyer account"/);
 assert.match(account,/<EmptyState title="No saved addresses"/);
 assert.match(account,/<EmptyState title=\{current \? 'No active orders'/);
 assert.match(account,/<Badge tone=\{booking\.status === 'COMPLETED'/);
 assert.match(account,/<Button type="button" onClick=\{saveProfile\}/);
});

test('Buyer tracking uses shared page header, status badge, empty state and accessible action primitives',()=>{
 const tracking=read('../src/features/buyer-orders/ui/OrderTrackingPage.tsx');
 assert.match(tracking,/import \{ Badge, Button, EmptyState, IconButton, PageHeader \} from '\.\.\.\/shared\/ui'/);
 assert.match(tracking,/<PageHeader eyebrow="Current order status"/);
 assert.match(tracking,/<Badge tone=\{isCancelled/);
 assert.match(tracking,/<EmptyState title="Order details are still loading"/);
 assert.match(tracking,/<IconButton type="button" onClick=\{onClose\} label="Back to orders"/);
});
