import { API_BASE_URL } from '../http/apiConfig';

const auth = () => {
  const token = localStorage.getItem('kurali_auth_token');
  if (!token) throw new Error('Your seller session has expired. Please sign in again.');
  return { Authorization: `Bearer ${token}` };
};
const read = async (res: Response) => {
  const data = await res.json().catch(() => null);
  if (!res.ok) throw new Error(data?.message || `Request failed (HTTP ${res.status})`);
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
