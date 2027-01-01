/** Buyer order API boundary. Server remains authoritative for order creation and status. */
import type { Order } from '../../types';
import type { AdminOrderResponse, BuyerCheckoutResponse } from '../apiTypes';
import { mapBackendOrder, type BackendOrder } from '../../entities/orderMapping';
import { API_BASE_URL } from '../http/apiConfig';
import { groupCheckoutOrders } from '../../entities/orderGrouping';

export class OrderPlacementApiError extends Error {
  constructor(
    message: string,
    readonly status: number | null,
    readonly correlationId: string,
    readonly code?: string,
    readonly recover?: () => Promise<{ reference: string; startNew: () => boolean } | null>,
  ) {
    super(message);
    this.name = 'OrderPlacementApiError';
  }
}

const createCheckoutCorrelationId = (): string =>
  globalThis.crypto?.randomUUID?.() || `ku-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value);

export type CheckoutQuote = {
  subtotal: number; deliveryFee: number; buyerPlatformFee: number; totalAmount: number;
  itemTotals: Record<string, number>; sellerTotals: Record<string, number>;
};
const lines = (items: Order['items']) => items.map(({product, quantity, negotiatedPrice, acceptedOfferId}) =>
  ({productId: product.id, quantity, negotiatedPrice, acceptedOfferId}));
const validMoney = (n: number) => Number.isFinite(n) && n >= 0 && Number.isSafeInteger(Math.round(n * 100)) && Math.round(n * 100) / 100 === n;
const sum = (values: number[]) => values.reduce((a,b) => a + Math.round(b * 100), 0);

export const buyerOrdersApi = {
  async getBuyerDeliveryEstimate() {
    const token = '';

    const response = await fetch(`${API_BASE_URL}/buyers/delivery-estimate`, {
      headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
      cache: 'no-store',
    });
    if (!response.ok) throw new Error(`Unable to load delivery estimate (HTTP ${response.status})`);
    const data = await response.json();
    const minutes = Number(data?.estimatedDeliveryMins ?? 0);
    return { minutes: Number.isInteger(minutes) && minutes > 0 ? minutes : null, storePickupEnabled: data.storePickupEnabled === true };
  },

  async quoteCheckout(items: Order['items'], fulfilmentMode: string,
      location: {deliveryLatitude: number; deliveryLongitude: number} | null, signal?: AbortSignal): Promise<CheckoutQuote> {
    if (!items.length || new Set(items.map(i => i.product.id)).size !== items.length)
      throw new Error('Review the cart and combine duplicate products.');
    const response = await fetch(API_BASE_URL + '/buyers/orders/quote', {
      method: 'POST', cache: 'no-store', signal, headers: {'Content-Type':'application/json'},
      body: JSON.stringify({items: lines(items), fulfilmentMode, deliveryLatitude: location?.deliveryLatitude, deliveryLongitude: location?.deliveryLongitude}),
    });
    const data = await response.json().catch(() => null);
    if (!response.ok) throw new Error(data?.message || 'Unable to verify checkout prices.');
    const sellers = [...new Set(items.map(i => i.product.sellerId))].map(id => data?.sellerTotals?.[id]);
    const products = items.map(i => data?.itemTotals?.[i.product.id]);
    if (![data?.subtotal,data?.deliveryFee,data?.buyerPlatformFee,data?.totalAmount,...sellers,...products].every(validMoney)
      || !isRecord(data.sellerTotals) || !isRecord(data.itemTotals)
      || Object.keys(data.sellerTotals).length !== sellers.length || Object.keys(data.itemTotals).length !== products.length
      || sellers.some(amount => amount <= 0) || products.some(amount => amount <= 0)
      || (sellers.length > 1 && data.buyerPlatformFee !== 0)
      || (fulfilmentMode === 'STORE_PICKUP' && data.deliveryFee !== 0)
      || sum(products) !== sum([data.subtotal]) || sum(sellers) !== sum([data.totalAmount])
      || sum([data.subtotal,data.deliveryFee,data.buyerPlatformFee]) !== sum([data.totalAmount]))
      throw new Error('Unable to verify checkout prices. Please retry.');
    return data;
  },

  async placeOrder(order: Partial<Order>, expectedQuote?: CheckoutQuote): Promise<BuyerCheckoutResponse> {
    const sellerCount = new Set((order.items || []).map(item => item.product.sellerId)).size;
    const grouped = sellerCount > 1 || order.fulfilmentMode === 'STORE_PICKUP';
    const endpoint = grouped ? '/buyers/orders/checkout' : '/buyers/orders';
    const items = lines(order.items || []);
    const multiSellerPayload = {
      deliveryAddress: order.deliveryAddress,
      deliveryLocality: order.deliveryLocality,
      paymentMethod: order.paymentMethod,
      fulfilmentMode: order.fulfilmentMode || 'DELIVERY',
      deliveryLatitude: order.deliveryLatitude,
      deliveryLongitude: order.deliveryLongitude,
      deliveryPlaceId: order.deliveryPlaceId,
      items,
    };
    const singleSellerPayload = {
      buyerName: order.buyerName,
      buyerEmail: order.buyerEmail,
      buyerPhone: order.buyerPhone,
      deliveryAddress: order.deliveryAddress,
      deliveryLocality: order.deliveryLocality,
      sellerId: order.sellerId,
      subtotal: expectedQuote?.subtotal ?? order.itemSubtotal ?? order.subtotal ?? order.totalAmount,
      totalAmount: expectedQuote?.totalAmount ?? order.totalAmount,
      discountAmount: expectedQuote ? 0 : (order.billDiscountAmount || 0) + (order.couponDiscountAmount || 0),
      deliveryFee: expectedQuote?.deliveryFee ?? order.deliveryFee,
      finalPayable: expectedQuote?.totalAmount ?? order.totalAmount,
      paymentMethod: order.paymentMethod,
      distanceKm: Number(order.distanceKm ?? 0),
      deliveryLatitude: order.deliveryLatitude,
      deliveryLongitude: order.deliveryLongitude,
      deliveryPlaceId: order.deliveryPlaceId,
      items,
    };
    const payload = grouped ? multiSellerPayload : singleSellerPayload;
    const requestBody = JSON.stringify({ ...payload, expectedBuyerPlatformFee: expectedQuote?.buyerPlatformFee, expectedQuote });
    // A lost response and a refreshed quote still refer to the same checkout attempt.
    // Draft totals can change on a catalog refresh, including Buy Now. Keep them in
    // the strict server request, but never use them to mint another pending key.
    const intent = {
      ...multiSellerPayload,
      buyerEmail: order.buyerEmail,
      buyerPhone: order.buyerPhone,
      sellerIds: order.items?.map(item => item.product.sellerId),
    };
    const fingerprintSource = `${endpoint}|${JSON.stringify(intent)}`;
    let fingerprint = 2166136261;
    for (let i = 0; i < fingerprintSource.length; i++) fingerprint = Math.imul(fingerprint ^ fingerprintSource.charCodeAt(i), 16777619);
    const storageKey = `ku-checkout-idem:${(fingerprint >>> 0).toString(16)}`;
    const idempotencyKey = sessionStorage.getItem(storageKey)
      || `ku-${globalThis.crypto?.randomUUID?.() || Date.now().toString(36) + Math.random().toString(36).slice(2)}`;
    sessionStorage.setItem(storageKey, idempotencyKey);
    const correlationId = createCheckoutCorrelationId();

    let res: Response;
    try {
      res = await fetch(`${API_BASE_URL}${endpoint}`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Accept: 'application/json',
          'Idempotency-Key': idempotencyKey,
          'X-Correlation-ID': correlationId,
        },
        body: requestBody,
      });
    } catch {
      throw new OrderPlacementApiError(
        'Could not reach KuraliUpdates. Check your connection and Order History before retrying.',
        null,
        'network',
      );
    }

    const rawBody: unknown = await res.json().catch((): unknown => ({}));
    const body = isRecord(rawBody) ? rawBody : {};
    const responseCorrelationId = res.headers.get('X-Correlation-ID') || correlationId;
    if (!res.ok) {
      if (res.status === 409 && body.message === 'This idempotency key was already used for a different checkout request') {
        throw new OrderPlacementApiError(
          'A previous checkout was recorded with different details. Check Order History before placing another order.',
          res.status, responseCorrelationId, 'CHECKOUT_ALREADY_RECORDED',
          async () => {
            const current = () => sessionStorage.getItem(storageKey) === idempotencyKey;
            if (!current()) return null;
            const lookup = await fetch(API_BASE_URL + '/buyers/me/checkout-confirmation?grouped=' + grouped, {
              cache: 'no-store', headers: { 'Idempotency-Key': idempotencyKey, Accept: 'application/json' },
            });
            if (lookup.status !== 200) return null;
            const result: unknown = await lookup.json();
            if (!isRecord(result) || Object.keys(result).length !== 1 || !current()) return null;
            const reference = result[grouped ? 'checkoutGroupId' : 'orderId'];
            if (typeof reference !== 'string' || !reference.trim()) return null;
            return { reference, startNew: () => {
              if (!current()) return false;
              sessionStorage.removeItem(storageKey);
              return true;
            }};
          },
        );
      }
      const message = typeof body.message === 'string' ? body.message
        : typeof body.error === 'string' ? body.error
        : `Order could not be placed (HTTP ${res.status}).`;
      throw new OrderPlacementApiError(
        message,
        res.status,
        responseCorrelationId,
        typeof body.code === 'string' ? body.code
          : typeof body.errorCode === 'string' ? body.errorCode : undefined,
      );
    }

    const hasDeliveryOtp = (value: Record<string, unknown>): boolean =>
      value.deliveryOtp === null || typeof value.deliveryOtp === 'string';
    const singleOrder = isRecord(body.order)
      && typeof body.order.orderId === 'string'
      && hasDeliveryOtp(body);
    const multiOrders = typeof body.checkoutGroupId === 'string'
      && Array.isArray(body.orders)
      && body.orders.length > 0
      && body.orders.every(entry => isRecord(entry)
        && isRecord(entry.order)
        && typeof entry.order.orderId === 'string'
        && hasDeliveryOtp(entry));
    const hasConfirmedOrder = singleOrder || multiOrders;
    if (!hasConfirmedOrder) {
      throw new OrderPlacementApiError(
        'The server response did not include a confirmed order ID. Your cart has been kept; check Order History before retrying.',
        res.status,
        responseCorrelationId,
        'ORDER_CONFIRMATION_MISSING',
      );
    }

    sessionStorage.removeItem(storageKey);
    return body as unknown as BuyerCheckoutResponse;
  },

  async getMyOrders(): Promise<Order[] | null> {
    const token = '';

    try {
      const res = await fetch(`${API_BASE_URL}/buyers/me/orders`, {
        headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data: BackendOrder[] = await res.json();
      return groupCheckoutOrders(data.map(order => mapBackendOrder(order)));
    } catch (err) {
      console.warn('Backend getMyOrders request failed:', err);
      return null;
    }
  },

  async cancelOrder(orderId: string): Promise<void> {
    const token = '';

    const response = await fetch(`${API_BASE_URL}/buyers/orders/${encodeURIComponent(orderId)}/cancel`, {
      method: 'POST',
      headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
      throw new Error(typeof body?.message === 'string' ? body.message : `Unable to cancel order (HTTP ${response.status}).`);
    }
  },

  async trackOrder(orderId: string): Promise<AdminOrderResponse | null> {
    try {
      const token = '';
      const res = await fetch(`${API_BASE_URL}/buyers/orders/${encodeURIComponent(orderId)}/track`, {
        headers: { Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return await res.json();
    } catch (err) {
      console.warn('Backend trackOrder failed:', err);
      return null;
    }
  },
};
