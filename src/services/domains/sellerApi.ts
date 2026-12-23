import type {
  AdminOrderResponse, AdminSellerDocumentMetadata, SellerDiscountRequest, SellerDiscountResponse,
  SellerDocumentUploadResponse, SellerOnboardingStatusResponse, SellerOrderAdjustmentCase,
  SellerOrderRefundDestinationRevealResponse, SellerProductRequest, SellerProductResponse,
  SellerProfileResponse, SellerRegistrationDraftPayload, SellerRegistrationDraftResponse,
  SellerRegistrationDraftSaveResponse,
} from '../apiTypes';
import type { Product } from '../../types';
import { API_BASE_URL } from '../http/apiConfig';

/** Domain-owned API operations; endpoint and fallback behavior retained from the legacy client. */
export const sellerApi = {
  async addProduct(sellerId: string, product: Partial<Product>): Promise<SellerProductResponse | null> {
      try {
        const res = await fetch(`${API_BASE_URL}/sellers/${encodeURIComponent(sellerId)}/products`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            title: product.title,
            category: product.category,
            description: product.description,
            imageUrl: product.image,
            mrp: product.mrp,
            sellerPrice: product.sellerPrice,
            additionalDiscountPercent: product.additionalDiscountPercent || 0,
            stock: product.stock,
            unit: product.unit,
            tags: product.tags || [],
            isFeatured: product.isFeatured || false,
          }),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) {
        console.warn('Backend addProduct failed:', err);
        return null;
      }
    },

  async getSellerRegistrationDraft(): Promise<SellerRegistrationDraftResponse> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Sign in to resume your seller registration.');
    const res = await fetch(`${API_BASE_URL}/sellers/me/draft`, { headers: { Accept: 'application/json', Authorization: `Bearer ${token}` }, cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load saved seller draft (HTTP ${res.status})`);
    return data;
  },

  async saveSellerRegistrationDraft(draft: SellerRegistrationDraftPayload): Promise<SellerRegistrationDraftSaveResponse> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Sign in to save your seller registration.');
    const res = await fetch(`${API_BASE_URL}/sellers/me/draft`, { method: 'PUT', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify(draft) });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to save seller draft (HTTP ${res.status})`);
    return data;
  },

  async deleteSellerRegistrationDraft(): Promise<void> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Sign in to manage your seller registration.');
    const res = await fetch(`${API_BASE_URL}/sellers/me/draft`, { method: 'DELETE', headers: { Authorization: `Bearer ${token}` } });
    if (!res.ok) throw new Error(`Unable to delete saved seller draft (HTTP ${res.status})`);
  },

  async getMySellerDocuments(): Promise<AdminSellerDocumentMetadata[]> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) return [];
    const res = await fetch(`${API_BASE_URL}/sellers/me/documents`, { headers: { Accept: 'application/json', Authorization: `Bearer ${token}` }, cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load seller documents (HTTP ${res.status})`);
    return Array.isArray(data) ? data : [];
  },

  async getSellerOnboardingStatus(): Promise<SellerOnboardingStatusResponse> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your seller session has expired.');
    const res = await fetch(`${API_BASE_URL}/auth/onboarding-status?role=SELLER`, { headers: { Accept: 'application/json', Authorization: `Bearer ${token}` }, cache: 'no-store' });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to load seller application status (HTTP ${res.status})`);
    return data;
  },

  async uploadMySellerDocument(documentType: string, file: File): Promise<SellerDocumentUploadResponse> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your seller session has expired.');
    const form = new FormData();
    form.append('documentType', documentType);
    form.append('file', file);
    const res = await fetch(`${API_BASE_URL}/sellers/me/documents`, { method: 'POST', headers: { Authorization: `Bearer ${token}` }, body: form });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to upload document (HTTP ${res.status})`);
    return data;
  },

  async getCurrentSeller(): Promise<SellerProfileResponse | null> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) return null;
      try {
        const res = await fetch(`${API_BASE_URL}/sellers/me`, { headers: { Accept: 'application/json', Authorization: `Bearer ${token}` } });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) { console.warn('Backend getCurrentSeller failed:', err); return null; }
    },


  async updateMyAddress(payload: { address: string; locality: string; latitude: number; longitude: number }): Promise<SellerProfileResponse> {
    const token = localStorage.getItem('kurali_auth_token');
    if (!token) throw new Error('Your seller session has expired. Please sign in again.');
    const res = await fetch(`${API_BASE_URL}/sellers/me/address`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify(payload),
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error(data?.message || `Unable to update shop address (HTTP ${res.status})`);
    return data;
  },

  async setStoreAvailability(open: boolean): Promise<SellerProfileResponse> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/availability`, { method: 'PUT', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify({ open }) });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `HTTP ${res.status}`);
      return data;
    },

  async getSellerProducts(): Promise<SellerProductResponse[]> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) return [];
      try {
        const res = await fetch(`${API_BASE_URL}/sellers/me/products`, { headers: { Accept: 'application/json', Authorization: `Bearer ${token}` } });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) { console.warn('Backend getSellerProducts failed:', err); return []; }
    },

  async createSellerProduct(product: SellerProductRequest): Promise<SellerProductResponse | null> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/products`, {
        method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify(product),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `HTTP ${res.status}`);
      return data;
    },

  async updateSellerProduct(productId: string, product: SellerProductRequest): Promise<SellerProductResponse | null> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/products/${encodeURIComponent(productId)}`, {
        method: 'PUT', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify(product),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `HTTP ${res.status}`);
      return data;
    },

  async deleteSellerProduct(productId: string): Promise<boolean> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) return false;
      const res = await fetch(`${API_BASE_URL}/sellers/me/products/${encodeURIComponent(productId)}`, {
        method: 'DELETE', headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
      });
      if (!res.ok) { const data = await res.json().catch(() => null); throw new Error(data?.message || `HTTP ${res.status}`); }
      return true;
    },

  async getSellerOrders(): Promise<AdminOrderResponse[]> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) return [];
      try {
        const res = await fetch(`${API_BASE_URL}/sellers/me/orders`, { headers: { Accept: 'application/json', Authorization: `Bearer ${token}` } });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) { console.warn('Backend getSellerOrders failed:', err); return []; }
    },

  async updateSellerOrderStatus(orderId: string, status: string): Promise<AdminOrderResponse | null> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/orders/${encodeURIComponent(orderId)}/status?status=${encodeURIComponent(status)}`, {
        method: 'POST', headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `HTTP ${res.status}`);
      return data;
    },

  async getSellerOrderAdjustments(): Promise<SellerOrderAdjustmentCase[]> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/order-adjustments`, { headers: { Accept: 'application/json', Authorization: `Bearer ${token}` }, cache: 'no-store' });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `Unable to load order adjustments (HTTP ${res.status})`);
      return Array.isArray(data) ? data : [];
    },

  async createSellerOrderAdjustment(orderId: string, items: Array<{ itemId: string; unavailableQuantity: number }>, reason: string, idempotencyKey: string): Promise<SellerOrderAdjustmentCase> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/orders/${encodeURIComponent(orderId)}/unavailable-items`, {
        method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}`, 'Idempotency-Key': idempotencyKey },
        body: JSON.stringify({ items, reason }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `Unable to update unavailable items (HTTP ${res.status})`);
      return data;
    },

  async revealSellerOrderRefundDestination(batchId: string): Promise<SellerOrderRefundDestinationRevealResponse> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/order-adjustments/${encodeURIComponent(batchId)}/refund/destination`, { method: 'POST', headers: { Accept: 'application/json', Authorization: `Bearer ${token}` } });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `Unable to reveal refund destination (HTTP ${res.status})`);
      return data;
    },

  async startSellerOrderRefund(batchId: string, destinationVersion: string): Promise<SellerOrderAdjustmentCase> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/order-adjustments/${encodeURIComponent(batchId)}/refund/start`, { method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify({ destinationVersion }) });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `Unable to start refund (HTTP ${res.status})`);
      return data;
    },

  async completeSellerOrderRefund(batchId: string, reference: string): Promise<SellerOrderAdjustmentCase> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/order-adjustments/${encodeURIComponent(batchId)}/refund/complete`, {
        method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify({ reference }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `Unable to record refund (HTTP ${res.status})`);
      return data;
    },

  async failSellerOrderRefund(batchId: string, reason: string, confirmsNoTransfer: boolean): Promise<SellerOrderAdjustmentCase> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired. Please sign in again.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/order-adjustments/${encodeURIComponent(batchId)}/refund/failed`, {
        method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify({ reason, confirmsNoTransfer }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `Unable to update refund attempt (HTTP ${res.status})`);
      return data;
    },

  async getSellerDiscounts(): Promise<SellerDiscountResponse[]> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) return [];
      try {
        const res = await fetch(`${API_BASE_URL}/sellers/me/discounts`, { headers: { Accept: 'application/json', Authorization: `Bearer ${token}` } });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
      } catch (err) { console.warn('Backend getSellerDiscounts failed:', err); return []; }
    },

  async createSellerDiscount(payload: SellerDiscountRequest): Promise<SellerDiscountResponse> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) throw new Error('Your seller session has expired.');
      const res = await fetch(`${API_BASE_URL}/sellers/me/discounts`, { method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify(payload) });
      const data = await res.json().catch(() => null);
      if (!res.ok) throw new Error(data?.message || `HTTP ${res.status}`);
      return data;
    },

  async deleteSellerDiscount(ruleId: string): Promise<boolean> {
      const token = localStorage.getItem('kurali_auth_token');
      if (!token) return false;
      const res = await fetch(`${API_BASE_URL}/sellers/me/discounts/${encodeURIComponent(ruleId)}`, { method: 'DELETE', headers: { Accept: 'application/json', Authorization: `Bearer ${token}` } });
      if (!res.ok) throw new Error((await res.json().catch(() => null))?.message || `HTTP ${res.status}`);
      return true;
    }
};
