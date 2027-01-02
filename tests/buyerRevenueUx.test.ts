import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';

const read = (path: string) => readFileSync(new URL(path, import.meta.url), 'utf8');
const cart = read('../src/features/buyer-cart-checkout/ui/CartDrawer.tsx');
const checkout = read('../src/features/buyer-cart-checkout/ui/CheckoutModal.tsx');

test('cart keeps all payable components visible and labels the coupon as optional', () => {
  assert.match(cart, /Items total/);
  assert.match(cart, /Store Bill Discount/);
  assert.match(cart, /Coupon \(/);
  assert.match(cart, /Delivery Fee/);
  assert.match(cart, /Final Payable/);
  assert.match(cart, /Apply a coupon \(optional\)/);
  assert.match(cart, /Free delivery threshold:/);
  assert.doesNotMatch(cart, /Add ₹\$\{cartCalculations\.amountNeededForFreeDelivery\} more for FREE Delivery/);
  assert.match(cart, /cartCalculations\.finalTotal/);
});

test('cart quantity and removal controls meet the 44px touch target requirement', () => {
  assert.match(cart, /min-h-11 min-w-11 items-center justify-center hover:bg-slate-200/);
  assert.match(cart, /min-h-11 min-w-11 items-center justify-center text-slate-400/);
});

test('checkout displays the verified server total and explains seller-direct payment', () => {
  assert.match(checkout, /quote\.totalAmount\.toFixed\(2\)/);
  assert.doesNotMatch(checkout, /cartCalculations\.finalTotal|buyNowDeliveryFee/);
  assert.match(checkout, /displayedDeliveryFee/);
  assert.match(checkout, /quoteCheckout\(checkoutItems, fulfilmentMode/);
  assert.match(checkout, /Pay each store separately/);
  assert.match(checkout, /seller must confirm it/);
  assert.match(checkout, /Total payable/);
  assert.match(checkout, /Cart discounts have not been applied/);
  assert.match(checkout, /Place seller-direct UPI order/);
});

test('checkout quantity and address controls meet the 44px touch target requirement', () => {
  assert.match(checkout, /min-h-11 min-w-11 items-center justify-center text-slate-700/);
  assert.match(checkout, /min-h-11 w-full px-3 text-sm bg-slate-50/);
});
