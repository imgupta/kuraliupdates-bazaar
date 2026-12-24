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
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) return null;
      const res = await fetch(`${API_BASE_URL}/delivery/me`, { headers: authHeaders(token) });
      if (!res.ok) return null;
      return await res.json() as DeliveryAgentProfile;
    } catch (err) {
      console.warn('Backend getCurrentDeliveryAgent failed:', err);
      return null;
    }
  },

  async setAvailability(available: boolean): Promise<DeliveryAgentProfile> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your delivery session has expired. Please sign in again.');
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
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your delivery session has expired. Please sign in again.');
    const res = await fetch(`${API_BASE_URL}/delivery/jobs/available`, {
      headers: authHeaders(token), cache: 'no-store',
    });
    const data: unknown = await res.json().catch(() => null);
    if (!res.ok) throw new Error(responseErrorMessage(data) || `Unable to load available delivery jobs (HTTP ${res.status})`);
    const jobs = Array.isArray(data) ? data as AvailableDeliveryJobResponse[] : [];
    return jobs.map(toDeliveryOrderViewModel);
  },

  async getCurrentRoute(): Promise<DeliveryRouteResponse> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your delivery session has expired. Please sign in again.');
    const res = await fetch(`${API_BASE_URL}/delivery/route`, {
      headers: authHeaders(token), cache: 'no-store',
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || data?.error || `Unable to load your active route (HTTP ${res.status})`);
    return (data || { active: false, stops: [], orders: [] }) as DeliveryRouteResponse;
  },

  async getMyAssignedJobs(): Promise<Order[]> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) return [];
    const res = await fetch(`${API_BASE_URL}/delivery/jobs/mine`, {
      headers: authHeaders(token), cache: 'no-store',
    });
    const data: unknown = await res.json().catch(() => []);
    if (!res.ok) throw new Error(responseErrorMessage(data) || `Unable to load assigned deliveries (HTTP ${res.status})`);
    const jobs = Array.isArray(data) ? data as DeliveryJobResponse[] : [];
    return jobs.map(toDeliveryOrderViewModel);
  },

  async claimDeliveryJob(orderId: string, agentId: string): Promise<void> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your delivery session has expired. Please sign in again.');
    const res = await fetch(
      `${API_BASE_URL}/delivery/jobs/${encodeURIComponent(orderId)}/claim?agentId=${encodeURIComponent(agentId)}`,
      { method: 'POST', headers: authHeaders(token) }
    );
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || data?.error || `Unable to accept this delivery (HTTP ${res.status})`);
  },

  async claimDeliveryCheckoutGroup(checkoutGroupId: string, agentId: string): Promise<void> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your delivery session has expired. Please sign in again.');
    const res = await fetch(
      `${API_BASE_URL}/delivery/jobs/checkout/${encodeURIComponent(checkoutGroupId)}/claim?agentId=${encodeURIComponent(agentId)}`,
      { method: 'POST', headers: authHeaders(token) }
    );
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || data?.error || `Unable to accept this combined delivery (HTTP ${res.status})`);
  },

  async confirmSellerPickup(orderId: string): Promise<DeliveryJobResponse> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your delivery session has expired. Please sign in again.');
    const res = await fetch(`${API_BASE_URL}/delivery/jobs/${encodeURIComponent(orderId)}/confirm-pickup`, {
      method: 'POST', headers: authHeaders(token),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || 'Unable to confirm seller pickup');
    return data as DeliveryJobResponse;
  },

  async verifyDeliveryOtp(orderId: string, otp: string): Promise<{ success: boolean; message: string }> {
    try {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) return { success: false, message: 'Your session has expired.' };
      const res = await fetch(`${API_BASE_URL}/delivery/jobs/${encodeURIComponent(orderId)}/verify-otp`, {
        method: 'POST',
        headers: { ...authHeaders(token), 'Content-Type': 'application/json' },
        body: JSON.stringify({ otp }),
      });
      const data = await res.json().catch(() => ({}));
      return { success: res.ok && data.success !== false, message: data.message || (res.ok ? 'OTP verified' : 'Unable to verify OTP') };
    } catch (err: unknown) {
      console.warn('Backend verifyDeliveryOtp failed:', err);
      return { success: false, message: err instanceof Error ? err.message : 'Failed to verify OTP' };
    }
  },

  async resendDeliveryOtp(orderId: string): Promise<{ success: boolean; message: string }> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your delivery session has expired. Please sign in again.');
    const res = await fetch(`${API_BASE_URL}/delivery/jobs/${encodeURIComponent(orderId)}/resend-otp`, {
      method: 'POST', headers: authHeaders(token),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || 'Unable to resend delivery OTP');
    return data;
  },

  updateDeliveryLocation: trackingApi.updateDeliveryLocation,
};
