import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const hook = fs.readFileSync(new URL('../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts', import.meta.url), 'utf8');
const portal = fs.readFileSync(new URL('../src/features/delivery/DeliveryPortal.tsx', import.meta.url), 'utf8');

test('delivery completion leaves status and rider payout authoritative to the backend', () => {
  const start = hook.indexOf('const completeDelivery = async');
  const end = hook.indexOf('return { createOrder', start);
  assert.notEqual(start, -1);
  assert.notEqual(end, -1);
  const completion = hook.slice(start, end);
  assert.match(completion, /deliveryApi\.verifyDeliveryOtp/);
  assert.doesNotMatch(completion, /deliveryFeePayout|setDeliveryAgents|setOrders/);
  assert.match(portal, /await syncWithBackend\(\);\s*setCurrentRoute\(await deliveryApi\.getCurrentRoute\(\)\)/);
});
