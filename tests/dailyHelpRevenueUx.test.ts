import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';

const source = readFileSync(new URL('../src/components/Buyer/DailyHelpHome.tsx', import.meta.url), 'utf8');

test('Daily Help booking review shows the existing hourly rate and estimated total before confirmation', () => {
  assert.match(source, /const estimatedTotal = selected \? selected\.pricePerHour \* hours : 0/);
  assert.match(source, /Estimated service total/);
  assert.match(source, /₹\{selected\.pricePerHour\} × \{hours\}/);
  assert.match(source, /Estimate only\. Confirming this booking does not take an online payment/);
  assert.match(source, /Confirm booking · ₹\$\{estimatedTotal\}/);
});

test('Daily Help booking payload and availability revalidation remain unchanged', () => {
  assert.match(source, /buyerApi\.getDailyHelpAvailableSlots\(bookingDate, hours, user\.locality\)/);
  assert.match(source, /buyerApi\.createDailyHelpBooking\(\{/);
  assert.match(source, /serviceId: selected\.id/);
  assert.match(source, /requestedHours: hours/);
  assert.match(source, /slotId: selectedSlot\.slotId/);
  assert.match(source, /Your booking is revalidated by the server before confirmation/);
  assert.doesNotMatch(source, /buyerPaymentsApi|createPaymentIntent|checkoutPayment/);
});

test('Daily Help booking controls have mobile touch targets and retry/loading states', () => {
  assert.match(source, /min-h-11 min-w-11 items-center justify-center rounded-full/);
  assert.match(source, /min-h-11 rounded-xl border px-3 py-3 text-xs font-black/);
  assert.match(source, /min-h-11 w-full rounded-xl border/);
  assert.match(source, /min-h-11 w-full rounded-2xl bg-amber-600/);
  assert.match(source, /Checking local availability/);
  assert.match(source, /Couldn’t check availability/);
  assert.match(source, /Retry services/);
  assert.match(source, /setCatalogRetry\(value => value \+ 1\)/);
  assert.match(source, /Retry by selecting the date again/);
});
