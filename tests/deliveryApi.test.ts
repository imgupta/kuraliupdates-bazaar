import { test } from 'node:test';
import assert from 'node:assert/strict';
import { deliveryApi } from '../src/services/domains/deliveryApi.ts';

const withBrowserMocks = async (run: (requests: string[]) => Promise<void>) => {
  const originalFetch = globalThis.fetch;
  const originalStorage = Object.getOwnPropertyDescriptor(globalThis, 'localStorage');
  const requests: string[] = [];
  Object.defineProperty(globalThis, 'localStorage', {
    configurable: true,
    value: { getItem: (key: string) => key === 'kurali_auth_token' ? 'synthetic-token' : null },
  });
  globalThis.fetch = async (input: RequestInfo | URL) => {
    requests.push(String(input));
    return new Response(JSON.stringify({ active: false, stops: [], orders: [] }), {
      status: 200,
      headers: { 'Content-Type': 'application/json' },
    });
  };
  try {
    await run(requests);
  } finally {
    globalThis.fetch = originalFetch;
    if (originalStorage) Object.defineProperty(globalThis, 'localStorage', originalStorage);
    else delete (globalThis as typeof globalThis & { localStorage?: Storage }).localStorage;
  }
};

test('fetches persisted rider route from the controller route endpoint', async () => {
  await withBrowserMocks(async requests => {
    const route = await deliveryApi.getCurrentRoute();
    assert.deepEqual(route, { active: false, stops: [], orders: [] });
    assert.equal(requests.length, 1);
    assert.match(requests[0], /\/delivery\/route$/);
    assert.doesNotMatch(requests[0], /\/delivery\/route\/current$/);
  });
});

test('requires an authenticated delivery session before loading the route', async () => {
  const originalStorage = Object.getOwnPropertyDescriptor(globalThis, 'localStorage');
  Object.defineProperty(globalThis, 'localStorage', {
    configurable: true,
    value: { getItem: () => null },
  });
  try {
    await assert.rejects(() => deliveryApi.getCurrentRoute(), /session has expired/i);
  } finally {
    if (originalStorage) Object.defineProperty(globalThis, 'localStorage', originalStorage);
    else delete (globalThis as typeof globalThis & { localStorage?: Storage }).localStorage;
  }
});
