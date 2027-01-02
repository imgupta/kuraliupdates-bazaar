/**
 * Delivery domain API.
 * All delivery-agent workflow calls are owned here; the shared API client no longer
 * exposes delivery lifecycle operations. Keep server lifecycle state authoritative.
 */
import { API_BASE_URL } from '../http/apiConfig';
import type { Order } from '../../types';
import type {
  AvailableDeliveryJobResponse,
  DeliveryAgentProfile,
  DeliveryJobResponse,
  DeliveryRouteResponse,
} from '../../types/delivery';
import { trackingApi } from './trackingApi';

const authHeaders = (token: string) => ({ Accept: 'application/json', Authorization: `Bearer ${token}` });
const responseErrorMessage = (value: unknown): string | undefined => {
  if (typeof value !== 'object' || value === null) return undefined;
  const record = value as Record<string, unknown>;
  return typeof record.message === 'string' ? record.message
    : typeof record.error === 'string' ? record.error : undefined;
};

export const toDeliveryOrderViewModel = (
  job: DeliveryJobResponse | AvailableDeliveryJobResponse,
): Order => {
  const assigned = 'buyerName' in job;
  const items = assigned
    ? job.items.map(item => ({
        productId: item.productId || '',
        title: item.title || '',
        quantity: Number(item.quantity || 0),
        unitPrice: 0,
        totalPrice: 0,
      })) as unknown as Order['items']
    : [];

  return {
    id: job.orderId,
    buyerName: assigned ? job.buyerName || '' : '',
    buyerPhone: assigned ? job.buyerPhone || '' : '',
    buyerEmail: '',
    deliveryAddress: assigned ? job.deliveryAddress || '' : '',
    deliveryLocality: job.deliveryLocality || 'Kurali',
    deliveryLatitude: assigned && job.deliveryLatitude != null ? Number(job.deliveryLatitude) : undefined,
    deliveryLongitude: assigned && job.deliveryLongitude != null ? Number(job.deliveryLongitude) : undefined,
    items,
    sellerId: '',
    sellerName: job.sellerName || '',
    sellerAddress: job.sellerAddress || '',
    sellerLocality: job.sellerLocality || job.deliveryLocality || 'Kurali',
    subtotal: 0,
    billDiscountAmount: 0,
    couponDiscountAmount: 0,
    deliveryFee: 0,
    isFreeDelivery: true,
    totalAmount: 0,
    paymentMethod: 'COD',
    paymentStatus: 'pending',
    status: String(job.status || 'READY_FOR_PICKUP').toLowerCase() as Order['status'],
    placedAt: job.placedAt || '',
    deliveryAgentId: assigned ? job.deliveryAgentId || undefined : undefined,
    deliveryOtp: '',
    fulfilmentMode: job.fulfilmentMode || 'DELIVERY',
    checkoutGroupId: job.checkoutGroupId || undefined,
    distanceKm: Number(job.distanceKm || 0),
    estimatedDeliveryMins: job.estimatedDeliveryMins == null ? undefined : Number(job.estimatedDeliveryMins),
    statusUpdates: [],
  };
};

export const deliveryApi = {
  async getCurrentDeliveryAgent(): Promise<DeliveryAgentProfile | null> {
    try {
      const token = '';

      const res = await fetch(`${API_BASE_URL}/delivery/me`, { headers: authHeaders(token) });
      if (!res.ok) return null;
      const profile = await res.json() as DeliveryAgentProfile;
      return profile?.agentId?.trim() && profile.status?.trim() ? profile : null;
    } catch (err) {
      console.warn('Backend getCurrentDeliveryAgent failed:', err);
      return null;
    }
  },

  async setAvailability(available: boolean): Promise<DeliveryAgentProfile> {
    const token = '';

    const res = await fetch(`${API_BASE_URL}/delivery/me/availability`, {
      method: 'PUT',
      headers: { ...authHeaders(token), 'Content-Type': 'application/json' },
      body: JSON.stringify({ available }),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `HTTP ${res.status}`);
    return data as DeliveryAgentProfile;
  },

  async getDeliveryAvailableJobs(): Promise<Order[]> {
    const token = '';

    const res = await fetch(`${API_BASE_URL}/delivery/jobs/available`, {
      headers: authHeaders(token), cache: 'no-store',
    });
    const data: unknown = await res.json().catch(() => null);
    if (!res.ok) throw new Error(responseErrorMessage(data) || `Unable to load available delivery jobs (HTTP ${res.status})`);
    if (!Array.isArray(data)) throw new Error('Invalid available delivery jobs response');
    const jobs = data as AvailableDeliveryJobResponse[];
    return jobs.map(toDeliveryOrderViewModel);
  },

  async getCurrentRoute(): Promise<DeliveryRouteResponse> {
    const token = '';

    const res = await fetch(`${API_BASE_URL}/delivery/route`, {
      headers: authHeaders(token), cache: 'no-store',
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || data?.error || `Unable to load your active route (HTTP ${res.status})`);
    const route = data as DeliveryRouteResponse;
    if (typeof route?.active !== 'boolean' || !Array.isArray(route.orders) || !Array.isArray(route.stops)
      || route.orders.some(order => !order?.orderId?.trim()) || route.stops.some(stop => !stop?.stopId?.trim())
      || (route.active ? !route.route?.routeId?.trim() : data.route || route.orders.length || route.stops.length)) {
      throw new Error('Invalid active route response');
    }
    return route;
  },

  async getMyAssignedJobs(): Promise<Order[]> {
    const token = '';

    const res = await fetch(`${API_BASE_URL}/delivery/jobs/mine`, {
      headers: authHeaders(token), cache: 'no-store',
    });
    const data: unknown = await res.json().catch(() => null);
    if (!res.ok) throw new Error(responseErrorMessage(data) || `Unable to load assigned deliveries (HTTP ${res.status})`);
    if (!Array.isArray(data) || data.some(job => !job?.orderId?.trim() || !job.status?.trim())) {
      throw new Error('Invalid assigned deliveries response');
    }
    const jobs = data as DeliveryJobResponse[];
    return jobs.map(toDeliveryOrderViewModel);
  },

  async claimDeliveryJob(orderId: string, agentId: string): Promise<void> {
    const token = '';

    const res = await fetch(
      `${API_BASE_URL}/delivery/jobs/${encodeURIComponent(orderId)}/claim?agentId=${encodeURIComponent(agentId)}`,
      { method: 'POST', headers: authHeaders(token) }
    );
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || data?.error || `Unable to accept this delivery (HTTP ${res.status})`);
  },

  async claimDeliveryCheckoutGroup(checkoutGroupId: string, agentId: string): Promise<void> {
    const token = '';

    const res = await fetch(
      `${API_BASE_URL}/delivery/jobs/checkout/${encodeURIComponent(checkoutGroupId)}/claim?agentId=${encodeURIComponent(agentId)}`,
      { method: 'POST', headers: authHeaders(token) }
    );
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || data?.error || `Unable to accept this combined delivery (HTTP ${res.status})`);
  },

  async confirmSellerPickup(orderId: string): Promise<DeliveryJobResponse> {
    const token = '';

    const res = await fetch(`${API_BASE_URL}/delivery/jobs/${encodeURIComponent(orderId)}/confirm-pickup`, {
      method: 'POST', headers: authHeaders(token),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || 'Unable to confirm seller pickup');
    return data as DeliveryJobResponse;
  },

  async verifyDeliveryOtp(orderId: string, otp: string): Promise<{ success: boolean; message: string }> {
    try {
      const token = '';

      const res = await fetch(`${API_BASE_URL}/delivery/jobs/${encodeURIComponent(orderId)}/verify-otp`, {
        method: 'POST',
        headers: { ...authHeaders(token), 'Content-Type': 'application/json' },
        body: JSON.stringify({ otp }),
      });
      const data = await res.json().catch(() => null);
      if (res.ok && data?.success === true) {
        return { success: true, message: responseErrorMessage(data) || 'Delivery confirmed.' };
      }
      if ((res.status >= 400 && res.status < 500) || (res.ok && data?.success === false)) {
        return { success: false, message: responseErrorMessage(data) || 'Unable to verify OTP.' };
      }
    } catch {
      // A lost response may follow a committed delivery. Never auto-retry.
    }
    return { success: false, message: 'Delivery not confirmed. Check assigned jobs before retrying.' };
  },

  async resendDeliveryOtp(orderId: string): Promise<{ success: boolean; message: string }> {
    const token = '';

    const res = await fetch(`${API_BASE_URL}/delivery/jobs/${encodeURIComponent(orderId)}/resend-otp`, {
      method: 'POST', headers: authHeaders(token),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || 'Unable to resend delivery OTP');
    return data;
  },

  updateDeliveryLocation: trackingApi.updateDeliveryLocation,
};
