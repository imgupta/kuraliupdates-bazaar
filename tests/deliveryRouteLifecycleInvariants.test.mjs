import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const delivery = fs.readFileSync(new URL('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/DeliveryService.java', import.meta.url), 'utf8');

function section(startMarker, endMarker) {
  const start = delivery.indexOf(startMarker);
  assert.notEqual(start, -1, `missing source marker: ${startMarker}`);
  const end = delivery.indexOf(endMarker, start + startMarker.length);
  assert.notEqual(end, -1, `missing end marker: ${endMarker}`);
  return delivery.slice(start, end);
}

test('independent buyer orders complete independently while combined seller checkout remains atomic', () => {
  const verify = section('public Map<String, Object> verifyDeliveryOtp', 'private void lockAgentForClaim');
  assert.match(verify, /List<OrderEntity> activeCheckoutOrders = checkoutOrders\\.stream\\(\\)[\\s\\S]*?filter\\(deliveryOrder -> !"CANCELLED"\\.equalsIgnoreCase\\(deliveryOrder\\.getStatus\\(\\)\\)\\)/);
  assert.match(verify, /List<OrderEntity> deliveryOrders = combinedClaim \\? activeCheckoutOrders : List\\.of\\(order\\)/);
  assert.match(verify, /if \(combinedClaim\) orderRepository\.saveAll\(deliveryOrders\);\s*else orderRepository\.save\(order\)/);
  assert.match(verify, /if \(order\.getCombinedDeliveryBatchId\(\) != null && !combinedClaim\)/);
});

test('only the completed buyer-order stop is marked complete by its stable buyer-order key', () => {
  const verify = section('public Map<String, Object> verifyDeliveryOtp', 'private void lockAgentForClaim');
  assert.match(verify, /STOP_TYPE='BUYER_DROPOFF' AND BUYER_ORDER_KEY=\?/);
  assert.match(verify, /buyerOrderKey\(order\)/);
});

test('route closes only after no active forward-delivery orders remain', () => {
  const refresh = section('private void refreshActiveRoute', 'private void refreshRouteStopForPickup');
  assert.match(refresh, /if \(active\.isEmpty\(\)\)/);
  assert.match(refresh, /SET STATUS='COMPLETED', COMPLETED_AT=CURRENT_TIMESTAMP/);
  assert.doesNotMatch(refresh, /DELETE\s+FROM\s+DELIVERY_ROUTE_STOPS/i);
});

test('existing route stop identity is updated by route, stop type and order identity', () => {
  const refresh = section('private void refreshActiveRoute', 'private void refreshRouteStopForPickup');
  assert.match(refresh, /WHERE ROUTE_ID=\? AND STOP_TYPE='SELLER_PICKUP' AND ORDER_ID=\?/);
  assert.match(refresh, /WHERE ROUTE_ID=\? AND STOP_TYPE='BUYER_DROPOFF' AND ORDER_ID=\?/);
  assert.match(refresh, /STOP_ID, ROUTE_ID, STOP_SEQUENCE/);
});
