import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const read = path => readFileSync(new URL(path, import.meta.url), 'utf8');

test('Buy Now uses an isolated item set and does not mutate or clear the saved basket', () => {
  const portal = read('../src/features/buyer/BuyerPortal.tsx');
  const checkout = read('../src/features/buyer-cart-checkout/ui/CheckoutModal.tsx');
  const operations = read('../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts');

  assert.match(portal, /setBuyNowItems\(\[\{ product, quantity: 1 \}\]\)/);
  assert.match(portal, /<CheckoutModal\s+items=\{buyNowItems \?\? undefined\}/);
  assert.match(checkout, /const checkoutItems = items \?\? cart/);
  assert.match(checkout, /items: checkoutItems/);
  assert.match(operations, /const checkoutItems = orderData\.items \?\? cart/);
  assert.match(operations, /if \(!isIsolatedCheckout\) clearCart\(\)/);
});

test('buyer catalogue has no implicit maximum-price filter', () => {
  const source = read('../src/features/buyer-catalogue/ui/OnlineShopHome.tsx');
  assert.match(source, /useState<number \| null>\(null\)/);
  assert.match(source, /maxPrice !== null && effectivePrice > maxPrice/);
});

test('product cards offer Add, Buy Now and quantity controls as separate actions', () => {
  const source = read('../src/features/buyer-catalogue/ui/ProductCard.tsx');
  assert.match(source, /quantity <= 0 \?/);
  assert.match(source, /> ADD\s*</);
  const details = read('../src/features/buyer-catalogue/ui/ProductDetailsModal.tsx');
  assert.match(details, /Buy now/);
  assert.match(details, /onBuyNow/);
  assert.match(details, /onClick=\{\(\) => onBuyNow\(product\)\}/);
});

test('buyer has a persistent cart shortcut that opens the cart drawer without scrolling', () => {
  const source = read('../src/features/buyer-catalogue/ui/BuyerHome.tsx');
  assert.match(source, /aria-label=.{1,3}Open cart,/);
  assert.match(source, /onClick=\{\(\) => setIsCartOpen\(true\)\}/);
  assert.match(source, /cartCalculations\.finalTotal/);
  assert.match(source, /fixed inset-x-0/);
});

test('checkout does not promise a fixed delivery ETA', () => {
  const checkout = read('../src/features/buyer-cart-checkout/ui/CheckoutModal.tsx');
  const orders = read('../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts');
  const service = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/OrderService.java');
  assert.doesNotMatch(checkout, /25 Mins ETA/);
  assert.doesNotMatch(orders, /30-45 mins \(Local Express\)/);
  assert.doesNotMatch(service, /estimatedDeliveryMins\(25\)/);
});

test('buyer ETA is admin-configurable, snapshotted by backend, and disabled when zero', () => {
  const admin = read('../src/features/admin/AdminPortal.tsx');
  const hook = read('../src/features/admin/useAdminConfiguration.ts');
  const controller = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/AdminController.java');
  const service = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/DeliveryConfigurationService.java');
  const orders = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/OrderService.java');
  const migration = read('../backend-java-spring/src/main/java/db/migration/V48__Configurable_buyer_delivery_eta.java');
  assert.match(admin, /Buyer delivery ETA \(minutes; 0 disables\)/);
  assert.match(hook, /estimatedDeliveryMins: Number\(config\.estimatedDeliveryMins \?\? 0\)/);
  assert.match(controller, /deliveryConfigurationService.getAdminConfiguration/);
  assert.match(controller, /deliveryConfigurationService.updateAdminConfiguration/);
  assert.match(service, /ESTIMATED_DELIVERY_MINS AS "estimatedDeliveryMins"/);
  assert.match(service, /estimatedDeliveryMins == 0 \? null : estimatedDeliveryMins/);
  assert.match(service, /SELECT ESTIMATED_DELIVERY_MINS FROM DELIVERY_CONFIGURATION/);
  assert.match(orders, /estimatedDeliveryMins\(deliveryConfigurationService\.estimatedDeliveryMins\(\)\)/);
  assert.match(migration, /ADD ESTIMATED_DELIVERY_MINS NUMBER\(3\)/);
});

test('multi-store pickup checkout keeps all seller orders independent in buyer history and confirmation', () => {
  const operations = read('../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts');
  const visibility = read('../src/entities/buyerOrderVisibility.ts');
  const grouping = read('../src/entities/orderGrouping.ts');
  const receipt = read('../src/features/buyer-orders/ui/BuyerOrderConfirmation.tsx');
  assert.match(operations, /independentPickupCheckout = isStorePickupCheckout && confirmedOrders\.length > 1/);
  assert.match(operations, /ordersForContext = independentPickupCheckout \? groupedBuyerOrders : \[buyerOrder\]/);
  assert.match(visibility, /order\.fulfilmentMode !== 'STORE_PICKUP'/);
  assert.match(grouping, /order\.fulfilmentMode !== 'STORE_PICKUP'/);
  assert.match(receipt, /groups\.flatMap\(group => group\.sellerOrders\)/);
});
