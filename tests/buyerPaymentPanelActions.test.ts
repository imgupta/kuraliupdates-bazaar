import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import { getBuyerPaymentErrorMessage, loadBuyerSellerPayments, type BuyerSellerPaymentReader } from '../src/features/buyer/buyerPaymentPanelActions';

const read = (path: string) => readFileSync(new URL(path, import.meta.url), 'utf8');

test('payment panel read action loads checkout-group payments without a per-order fallback call', async () => {
  const calls: string[] = [];
  const fake: BuyerSellerPaymentReader = {
    async getCheckoutPayments(id) { calls.push('group:' + id); return [{ paymentId: 'p-1' }]; },
    async getOrderPayment(id) { calls.push('order:' + id); return { paymentId: 'p-2' }; },
  };
  const result = await loadBuyerSellerPayments(fake, 'order-1', 'group-1');
  assert.deepEqual(result, [{ paymentId: 'p-1' }]);
  assert.deepEqual(calls, ['group:group-1']);
});

test('payment panel read action loads a single order and normalizes the response to a list', async () => {
  const calls: string[] = [];
  const fake: BuyerSellerPaymentReader = {
    async getCheckoutPayments(id) { calls.push('group:' + id); return []; },
    async getOrderPayment(id) { calls.push('order:' + id); return { paymentId: 'p-1' }; },
  };
  const result = await loadBuyerSellerPayments(fake, 'order-1');
  assert.deepEqual(result, [{ paymentId: 'p-1' }]);
  assert.deepEqual(calls, ['order:order-1']);
});

test('a 404 remains a non-error empty payment state and does not call another endpoint', async () => {
  let orderCalls = 0;
  const fake: BuyerSellerPaymentReader = {
    async getCheckoutPayments() { throw new Error('Payment request failed (HTTP 404)'); },
    async getOrderPayment() { orderCalls += 1; return {}; },
  };
  const result = await loadBuyerSellerPayments(fake, 'order-1', 'group-1');
  assert.deepEqual(result, []);
  assert.equal(orderCalls, 0);
});

test('non-404 read failures propagate for the UI retry state', async () => {
  const failure = new Error('Network unavailable');
  const fake: BuyerSellerPaymentReader = {
    async getCheckoutPayments() { throw failure; },
    async getOrderPayment() { return {}; },
  };
  await assert.rejects(loadBuyerSellerPayments(fake, 'order-1', 'group-1'), failure);
  assert.equal(getBuyerPaymentErrorMessage(failure), 'Network unavailable');
  assert.equal(getBuyerPaymentErrorMessage('unexpected'), 'Unable to load seller payment details. Please try again.');
});

test('payment panel exposes loading, empty, error/retry and seller-confirmation states', () => {
  const panel = read('../src/features/buyer-orders/ui/BuyerSellerPaymentPanel.tsx');
  assert.match(panel, /Loading seller payment details/);
  assert.match(panel, /No separate seller-direct UPI payment is required/);
  assert.match(panel, /Try again/);
  assert.match(panel, /role="alert"/);
  assert.match(panel, /role="status"/);
  assert.match(panel, /Waiting for seller confirmation/);
  assert.match(panel, /Seller confirmed payment/);
  assert.match(panel, /UPI app return and UTR submission are not proof of payment/);
});

test('payment actions remain seller-direct and require the existing explicit UTR or refund action', () => {
  const panel = read('../src/features/buyer-orders/ui/BuyerSellerPaymentPanel.tsx');
  assert.match(panel, /buyerPaymentsApi\.submitUtr\(payment\.orderId, reference\)/);
  assert.match(panel, /buyerPaymentsApi\.requestRefund\(payment\.orderId, reason\)/);
  assert.match(panel, /payment\.upiIntentUri\?\.startsWith\('upi:\/\/pay\?'\)/);
  assert.match(panel, /if \(!reference\) return/);
  assert.match(panel, /if \(!reason\) return/);
});
