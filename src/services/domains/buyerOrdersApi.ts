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
  ) {
    super(message);
    this.name = 'OrderPlacementApiError';
  }
}

const createCheckoutCorrelationId = (): string =>
  globalThis.crypto?.randomUUID?.() || `ku-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value);

export const buyerOrdersApi = {
  async getBuyerDeliveryEstimate(): Promise<number | null> {
    const token = '';

    const response = await fetch(`${API_BASE_URL}/buyers/delivery-estimate`, {
      headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
      cache: 'no-store',
    });
    if (!response.ok) throw new Error(`Unable to load delivery estimate (HTTP ${response.status})`);
    const data = await response.json();
    const minutes = Number(data?.estimatedDeliveryMins ?? 0);
    return Number.isInteger(minutes) && minutes > 0 ? minutes : null;
  },

  async quoteBuyerPlatformFee(sellerCount: number): Promise<{ fee: number; storePickupEnabled: boolean }> {
    const response = await fetch(`${API_BASE_URL}/buyers/platform-fee-quote?sellerCount=${sellerCount}`, { cache: 'no-store' });
    const quote = response.ok ? await response.json() : null;
    const fee = quote?.buyerPlatformFee;
    if (!Number.isFinite(fee) || fee < 0) throw new Error('Unable to verify the platform fee. Reopen checkout to retry.');
    return { fee, storePickupEnabled: quote.storePickupEnabled === true };
  },

  async placeOrder(order: Partial<Order>, expectedBuyerPlatformFee?: number): Promise<BuyerCheckoutResponse> {
    const sellerCount = new Set((order.items || []).map(item => item.product.sellerId)).size;
    const grouped = sellerCount > 1 || order.fulfilmentMode === 'STORE_PICKUP';
    const endpoint = grouped ? '/buyers/orders/checkout' : '/buyers/orders';
    const items = (order.items || []).map(item => ({
      productId: item.product.id,
      quantity: item.quantity,
      negotiatedPrice: item.negotiatedPrice,
      acceptedOfferId: item.acceptedOfferId,
    }));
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
      subtotal: order.itemSubtotal || order.subtotal || order.totalAmount,
      totalAmount: order.totalAmount,
      discountAmount: (order.billDiscountAmount || 0) + (order.couponDiscountAmount || 0),
      deliveryFee: order.deliveryFee,
      finalPayable: order.totalAmount,
      paymentMethod: order.paymentMethod,
      distanceKm: Number(order.distanceKm ?? 0),
      deliveryLatitude: order.deliveryLatitude,
      deliveryLongitude: order.deliveryLongitude,
      deliveryPlaceId: order.deliveryPlaceId,
      items,
    };
    const payload = grouped ? multiSellerPayload : singleSellerPayload;
    const requestBody = JSON.stringify({ ...payload, expectedBuyerPlatformFee });
    // A lost response and a refreshed quote still refer to the same checkout attempt.
    const fingerprintSource = `${endpoint}|${JSON.stringify(payload)}`;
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
