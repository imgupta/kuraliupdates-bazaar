import { test } from 'node:test';
import assert from 'node:assert/strict';
import { formatCurrency, formatDateTime } from '../src/shared/formatters.ts';

test('formats INR using Indian digit grouping and two decimal places', () => {
  assert.equal(formatCurrency(123456.5), '₹1,23,456.50');
  assert.equal(formatCurrency('1000'), '₹1,000.00');
});

test('formats invalid or missing money values as zero without leaking NaN', () => {
  assert.equal(formatCurrency(null), '₹0.00');
  assert.equal(formatCurrency('not-a-number'), '₹0.00');
  assert.equal(formatCurrency(Number.POSITIVE_INFINITY), '₹0.00');
});

test('allows currency and precision overrides', () => {
  assert.equal(formatCurrency(12.5, {
    currency: 'USD',
    locale: 'en-US',
    minimumFractionDigits: 0,
    maximumFractionDigits: 0,
  }), '$13');
});

test('formats dates deterministically when locale and timezone are supplied', () => {
  assert.match(formatDateTime('2026-01-01T00:00:00.000Z', { timeZone: 'UTC' }), /1 Jan 2026/);
});

test('returns a safe placeholder for missing or invalid dates', () => {
  assert.equal(formatDateTime(null), 'Date unavailable');
  assert.equal(formatDateTime('not-a-date'), 'Date unavailable');
});
