import type { SellerCommercialTermsResponse, SellerCommissionLedgerEntry, SellerPurchaseInvoiceDetail, SellerPurchaseInvoiceInventoryResult, SellerPurchaseInvoiceListItem, SellerPurchaseInvoiceManualItemRequest, SellerPurchaseInvoiceManualItemResult, SellerPurchaseInvoiceRetryResult, SellerPurchaseInvoiceReviewRequest, SellerPurchaseInvoiceReviewResult, SellerPurchaseInvoiceSkipResult, SellerSubscriptionInvoice } from '../apiTypes';
import { API_BASE_URL } from '../http/apiConfig';

const auth = () => {
  const token = localStorage.getItem('kurali_auth_token');
  if (!token) throw new Error('Your seller session has expired. Please sign in again.');
  return { Authorization: `Bearer ${token}` };
};
const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value);
const errorText = (value: unknown): string => {
  if (typeof value === 'string') return value;
  if (isRecord(value)) {
    const message = value.defaultMessage ?? value.message;
    if (typeof message === 'string') return message;
    return JSON.stringify(value) ?? String(value);
  }
  return JSON.stringify(value) ?? String(value);
};
const read = async <T>(res: Response): Promise<T> => {
  const raw = await res.text();
  let data: unknown = null;
  try { data = raw ? JSON.parse(raw) as unknown : null; } catch { data = null; }
  if (!res.ok) {
    const payload = isRecord(data) ? data : {};
    const details = payload.message ?? payload.detail ?? payload.error_description ?? payload.error ?? payload.title ?? payload.errors;
    const message = Array.isArray(details) ? details.map(errorText).join('; ')
      : isRecord(details) ? Object.values(details).flatMap(value => Array.isArray(value) ? value : [value]).map(errorText).join('; ')
      : typeof details === 'string' ? details : raw && raw.length < 400 ? raw : '';
    const fallback = res.status === 400 ? 'Please check the bill details and try again.'
      : res.status === 401 ? 'Your seller session has expired. Please sign in again.'
      : res.status === 403 ? 'Your seller account is not allowed to perform this action.'
      : res.status === 404 ? 'This bill or product line could not be found. Refresh the bill and try again.'
      : res.status === 409 ? 'This bill has changed. Refresh it and check its current status.'
      : res.status >= 500 ? 'The server could not complete this action. Your changes may not have been saved. Refresh the bill before retrying.' : `Request failed (HTTP ${res.status}).`;
    throw new Error(message || fallback);
  }
  if (!data && raw) throw new Error('The server returned an unreadable response. Refresh the bill and try again.');
  return data as T;
};
export const sellerPurchaseInvoiceApi = {
  async upload(file: File): Promise<SellerPurchaseInvoiceDetail> {
    const form = new FormData(); form.append('file', file);
    return read<SellerPurchaseInvoiceDetail>(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices`, { method: 'POST', headers: auth(), body: form }));
  },
  async list(): Promise<SellerPurchaseInvoiceListItem[]> { return read<SellerPurchaseInvoiceListItem[]>(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices`, { headers: auth(), cache: 'no-store' })); },
  async get(invoiceId: string): Promise<SellerPurchaseInvoiceDetail> { return read<SellerPurchaseInvoiceDetail>(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}`, { headers: auth(), cache: 'no-store' })); },
  async retryOcr(invoiceId: string): Promise<SellerPurchaseInvoiceRetryResult> { return read<SellerPurchaseInvoiceRetryResult>(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/retry-ocr`, { method: 'POST', headers: auth() })); },
  async addManualItem(invoiceId: string, payload: SellerPurchaseInvoiceManualItemRequest): Promise<SellerPurchaseInvoiceManualItemResult> { return read<SellerPurchaseInvoiceManualItemResult>(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/items`, { method: 'POST', headers: { ...auth(), 'Content-Type': 'application/json' }, body: JSON.stringify(payload) })); },
  async review(invoiceId: string, itemId: string, payload: SellerPurchaseInvoiceReviewRequest): Promise<SellerPurchaseInvoiceReviewResult> {
    return read<SellerPurchaseInvoiceReviewResult>(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/items/${encodeURIComponent(itemId)}`, { method: 'PUT', headers: { ...auth(), 'Content-Type': 'application/json' }, body: JSON.stringify(payload) }));
  },
  async skip(invoiceId: string, itemId: string): Promise<SellerPurchaseInvoiceSkipResult> { return read<SellerPurchaseInvoiceSkipResult>(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/items/${encodeURIComponent(itemId)}/skip`, { method: 'POST', headers: auth() })); },
  async postToInventory(invoiceId: string): Promise<SellerPurchaseInvoiceInventoryResult> {
    return read<SellerPurchaseInvoiceInventoryResult>(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/post-to-inventory`, { method: 'POST', headers: auth() }));
  },
  async commercialTerms(): Promise<SellerCommercialTermsResponse> { return read<SellerCommercialTermsResponse>(await fetch(`${API_BASE_URL}/sellers/me/commercial-terms`, { headers: auth(), cache: 'no-store' })); },
  async ledger(): Promise<SellerCommissionLedgerEntry[]> { return read<SellerCommissionLedgerEntry[]>(await fetch(`${API_BASE_URL}/sellers/me/commission-ledger`, { headers: auth(), cache: 'no-store' })); },
  async subscriptionInvoices(): Promise<SellerSubscriptionInvoice[]> { return read<SellerSubscriptionInvoice[]>(await fetch(`${API_BASE_URL}/sellers/me/subscription-invoices`, { headers: auth(), cache: 'no-store' })); },
};
