import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const read = path => readFileSync(new URL(path, import.meta.url), 'utf8');

test('buyer tracking opens as a dedicated page instead of an overlay modal', () => {
  const portal = read('../src/features/buyer/BuyerPortal.tsx');
  const page = read('../src/features/buyer-orders/ui/OrderTrackingPage.tsx');
  assert.match(portal, /trackingOrderId && \(\s*<OrderTrackingPage/);
  assert.match(portal, /!trackingOrderId && !orderConfirmation && \(activeTab === 'shop' \|\| activeTab === 'daily-help'\) && <BuyerHome/);
  assert.match(portal, /!trackingOrderId && !orderConfirmation && activeTab === 'shop' && <CartDrawer/);
  assert.match(page, /min-h-screen bg-slate-50/);
  assert.match(page, /max-w-6xl/);
  assert.match(page, /min-w-0 w-full overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm lg:col-span-4/, 'Order details must occupy a full-width responsive sidebar track');
  assert.match(page, /toBuyerOrderGroupViewModels/);
  assert.match(page, /orderGroup\.sellerOrders\.map/);
  assert.doesNotMatch(page, /fixed inset-0|aria-modal="true"|document\.body\.style\.overflow/);
  assert.match(page, /Back to orders/);
});

test('buyer tracking owns one polling loop and passes the same snapshot into the live map', () => {
  const page = read('../src/features/buyer-orders/ui/OrderTrackingPage.tsx');
  const map = read('../src/components/shared/LiveOrderMap.tsx');
  assert.match(page, /setTimeout\(\(\) => \{ void refresh\(\); \}, 15000\)/);
  assert.match(page, /trackingSnapshot=\{trackingSnapshot\}/);
  assert.match(map, /if \(trackingSnapshot !== undefined\)/);
  assert.match(map, /GPS signal may be delayed/);
  assert.match(map, /Waiting for the delivery partner’s first GPS update/);
});

test('tracking page preserves order actions and marketplace details', () => {
  const page = read('../src/features/buyer-orders/ui/OrderTrackingPage.tsx');
  for (const feature of [
    'BuyerSellerPaymentPanel',
    'BuyerOrderIssuePanel',
    'BuyerReturnPanel',
    'Delivery handover code',
    'One checkout',
    'Order details',
    'Buy again',
    'Call',
  ]) assert.ok(page.includes(feature), `Missing tracking capability: ${feature}`);
});


test('buyer tracking switches orders through swipeable cards, pagination dots, and snapshot isolation', () => {
  const page = read('../src/features/buyer-orders/ui/OrderTrackingPage.tsx');
  const portal = read('../src/features/buyer/BuyerPortal.tsx');
  const account = read('../src/features/buyer-account/ui/BuyerAccountPage.tsx');
  assert.match(page, /Your active orders/);
  assert.match(page, /overflow-x-auto overscroll-x-contain/);
  assert.match(page, /snap-x snap-mandatory/);
  assert.match(page, /onScroll=\{handleOrderCarouselScroll\}/);
  assert.match(page, /aria-label=\{'Show order/);
  assert.match(page, /switchTrackedOrder\(candidate\.fulfilmentMode !== 'STORE_PICKUP' && candidate\.checkoutGroupId \? candidate\.checkoutGroupId : candidate\.id\)/);
  assert.match(page, /terminalStatuses/);
  assert.match(page, /seen\.has\(groupKey\)/);
  assert.match(page, /setTrackingSnapshot\(null\)/);
  assert.match(portal, /onSwitchOrder=\{setTrackingOrderId\}/);
  assert.match(account, /onSwitchOrder=\{setTrackingOrderId\}/);
});


test('tracking page places issue reporting in Help & Support and active orders at the bottom', () => {
  const page = read('../src/features/buyer-orders/ui/OrderTrackingPage.tsx');
  const helpIndex = page.indexOf('aria-label="Help and support"');
  const issueIndex = page.indexOf('<BuyerOrderIssuePanel');
  const carouselIndex = page.indexOf('Your active orders');
  const detailsIndex = page.indexOf('>Order details</span>');
  assert.ok(helpIndex >= 0, 'Help & Support section should be present');
  assert.ok(issueIndex > helpIndex, 'Order issue form should be inside Help & Support');
  assert.ok(detailsIndex >= 0 && detailsIndex < helpIndex, 'Order details should remain before Help & Support and the bottom orders area');
  assert.ok(carouselIndex > helpIndex, 'Active orders carousel should appear after Help & Support');
  assert.ok(carouselIndex > page.indexOf('<BuyerReturnPanel'), 'Active orders should be after returns and at the end of the tracking content');
  assert.doesNotMatch(page.slice(0, carouselIndex), /Your active orders/);
});

test('group tracking keeps store-pickup orders independent and exposes returns per delivered seller order',()=>{
 const page=read('../src/features/buyer-orders/ui/OrderTrackingPage.tsx');
 assert.match(page,/candidate\.checkoutGroupId && candidate\.fulfilmentMode !== 'STORE_PICKUP' \? candidate\.checkoutGroupId : candidate\.id/);
 assert.match(page,/candidate\.fulfilmentMode !== 'STORE_PICKUP' && candidate\.checkoutGroupId === orderId/);
 assert.match(page,/filter\(sellerOrder => \['delivered', 'completed'\]\.includes\(sellerOrder\.status\.toLowerCase\(\)\)\)/);
 assert.match(page,/BuyerReturnPanel orderId=\{sellerOrder\.orderId\} items=\{sellerOrder\.sourceOrder\?\.items \|\| \[\]\}/);
 assert.match(page,/onClick=\{\(\) => switchTrackedOrder\(candidate\.fulfilmentMode !== 'STORE_PICKUP' && candidate\.checkoutGroupId \? candidate\.checkoutGroupId : candidate\.id\)\}/);
 assert.match(page,/useEffect\(\(\) => \{ setPickupOtp\(''\); \}, \[orderId\]\)/);
 assert.match(page,/orderIds=\{order\.checkoutGroupOrderIds\?\.length \? order\.checkoutGroupOrderIds : \[trackingOrderId\]\}/);
 assert.match(page,/<BuyerOrderIssuePanel key=\{order\.id\}/);
});


test('tracking and order history display revised payable after seller cancellation',()=>{
 const page=read('../src/features/buyer-orders/ui/OrderTrackingPage.tsx');
 const model=read('../src/features/buyer-orders/model/orderGroupViewModel.ts');
 const card=read('../src/features/buyer-orders/ui/BuyerOrderGroupCard.tsx');
 assert.match(model,/revisedPayableTotal: number/);
 assert.match(model,/revisedPayableTotal = sellerOrders/);
 assert.match(model,/cancelledOrderTotal = sellerOrders/);
 assert.match(page,/Revised payable/);
 assert.match(page,/Cancelled seller orders excluded/);
 assert.ok(page.includes('revisedPayableTotal'));
 assert.ok(page.includes('cancelledOrderTotal'));
 assert.match(card,/Revised payable/);
 assert.match(card,/Cancelled seller orders excluded/);
 assert.match(card,/Excluded from payable/);
 assert.ok(card.includes('revisedPayableTotal'));
});
