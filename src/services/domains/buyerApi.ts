/**
 * Buyer-domain API boundary.
 *
 * Buyer profile, saved-address, customer Daily Help, and tracking requests are
 * composed from their domain-owned APIs. Legacy transport is not a dependency.
 */
import { API_BASE_URL } from '../http/apiConfig';
import type {
  AddressRequest, AddressResponse, AuthProfileUpdateResponse, BuyerOrderItemAdjustment,
  BuyerRefundDestinationRequest, ProfileUpdateRequest,
} from '../apiTypes';
import { dailyHelpApi } from './dailyHelpApi';
import { trackingApi } from './trackingApi';

export const buyerApi = {
  getDailyHelpServices: dailyHelpApi.getDailyHelpServices,
  getLatestDailyHelpBooking: dailyHelpApi.getLatestDailyHelpBooking,
  getDailyHelpBookings: dailyHelpApi.getDailyHelpBookings,
  getDailyHelpBooking: dailyHelpApi.getDailyHelpBooking,
  getDailyHelpAvailableSlots: dailyHelpApi.getDailyHelpAvailableSlots,
  createDailyHelpBooking: dailyHelpApi.createDailyHelpBooking,
  cancelDailyHelpBooking: dailyHelpApi.cancelDailyHelpBooking,
  getLiveTracking: trackingApi.getLiveTracking,

  async getOrderItemAdjustments(orderId: string): Promise<BuyerOrderItemAdjustment[]> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Please sign in again.');
    const res = await fetch(`${API_BASE_URL}/buyers/orders/${encodeURIComponent(orderId)}/item-adjustments`, {
      headers: { Accept: 'application/json', Authorization: `Bearer ${token}` }, cache: 'no-store',
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load item adjustments (HTTP ${res.status})`);
    return Array.isArray(data) ? data : [];
  },

  async submitOrderRefundDestination(batchId: string, payload: BuyerRefundDestinationRequest): Promise<BuyerOrderItemAdjustment> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Please sign in again.');
    const res = await fetch(`${API_BASE_URL}/buyers/order-adjustments/${encodeURIComponent(batchId)}/refund-destination`, {
      method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify(payload),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to submit refund details (HTTP ${res.status})`);
    return data;
  },

  async updateCurrentUser(token: string, updates: ProfileUpdateRequest): Promise<AuthProfileUpdateResponse> {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/me`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify(updates),
      });
      const data = await res.json().catch(() => ({ success: false, message: 'Invalid response' }));
      if (!res.ok) return { success: false, message: data.message || 'Unable to update profile' };
      return data;
    } catch (err: unknown) {
      return { success: false, message: err instanceof Error ? err.message : 'Unable to update profile' };
    }
  },

  async getBuyerAddresses(token: string): Promise<AddressResponse[] | null> {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/me/addresses`, {
        headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
      });
      if (!res.ok) return null;
      const data = await res.json();
      return Array.isArray(data) ? data : null;
    } catch (err) {
      console.warn('Buyer API getBuyerAddresses failed:', err);
      return null;
    }
  },

  async createBuyerAddress(token: string, address: AddressRequest): Promise<AddressResponse | null> {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/me/addresses`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify(address),
      });
      const data = await res.json().catch(() => null);
      return res.ok ? data : null;
    } catch (err) {
      console.warn('Buyer API createBuyerAddress failed:', err);
      return null;
    }
  },

  async updateBuyerAddress(token: string, addressId: string, address: AddressRequest): Promise<AddressResponse | null> {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/me/addresses/${encodeURIComponent(addressId)}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify(address),
      });
      const data = await res.json().catch(() => null);
      return res.ok ? data : null;
    } catch (err) {
      console.warn('Buyer API updateBuyerAddress failed:', err);
      return null;
    }
  },

  async setDefaultBuyerAddress(token: string, addressId: string): Promise<AddressResponse | null> {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/me/addresses/${encodeURIComponent(addressId)}/default`, {
        method: 'PUT',
        headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
      });
      const data = await res.json().catch(() => null);
      return res.ok ? data : null;
    } catch (err) {
      console.warn('Buyer API setDefaultBuyerAddress failed:', err);
      return null;
    }
  },
};
