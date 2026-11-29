import { API_BASE_URL } from '../http/apiConfig';

const auth = () => {
  const token = localStorage.getItem('kurali_auth_token');
  if (!token) throw new Error('Your seller session has expired. Please sign in again.');
  return { Authorization: `Bearer ${token}` };
};
const read = async (res: Response) => {
  const raw = await res.text();
  let data: any = null;
  try { data = raw ? JSON.parse(raw) : null; } catch { data = null; }
  if (!res.ok) {
    const details = data?.message ?? data?.detail ?? data?.error_description ?? data?.error ?? data?.title ?? data?.errors;
    const message = Array.isArray(details) ? details.map((v:any) => typeof v === 'string' ? v : v?.defaultMessage || v?.message || JSON.stringify(v)).join('; ')
      : details && typeof details === 'object' ? Object.values(details).flat().join('; ')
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
  return data;
};
export const sellerPurchaseInvoiceApi = {
  async upload(file: File) {
    const form = new FormData(); form.append('file', file);
    return read(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices`, { method: 'POST', headers: auth(), body: form }));
  },
  async list() { return read(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices`, { headers: auth(), cache: 'no-store' })); },
  async get(invoiceId: string) { return read(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}`, { headers: auth(), cache: 'no-store' })); },
  async retryOcr(invoiceId: string) { return read(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/retry-ocr`, { method: 'POST', headers: auth() })); },
  async addManualItem(invoiceId: string, payload: { name: string; quantity: number; unit: string; purchaseCost?: number }) { return read(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/items`, { method: 'POST', headers: { ...auth(), 'Content-Type': 'application/json' }, body: JSON.stringify(payload) })); },
  async review(invoiceId: string, itemId: string, payload: { quantity: number; mrp: number; sellerPrice: number }) {
    return read(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/items/${encodeURIComponent(itemId)}`, { method: 'PUT', headers: { ...auth(), 'Content-Type': 'application/json' }, body: JSON.stringify(payload) }));
  },
  async skip(invoiceId: string, itemId: string) { return read(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/items/${encodeURIComponent(itemId)}/skip`, { method: 'POST', headers: auth() })); },
  async postToInventory(invoiceId: string) {
    return read(await fetch(`${API_BASE_URL}/sellers/me/purchase-invoices/${encodeURIComponent(invoiceId)}/post-to-inventory`, { method: 'POST', headers: auth() }));
  },
  async commercialTerms() { return read(await fetch(`${API_BASE_URL}/sellers/me/commercial-terms`, { headers: auth(), cache: 'no-store' })); },
  async ledger() { return read(await fetch(`${API_BASE_URL}/sellers/me/commission-ledger`, { headers: auth(), cache: 'no-store' })); },
  async subscriptionInvoices() { return read(await fetch(`${API_BASE_URL}/sellers/me/subscription-invoices`, { headers: auth(), cache: 'no-store' })); },
};
