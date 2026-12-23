import type { BargainOffer, NegotiationChat, Product, ChatMessage } from '../../types';
import { API_BASE_URL } from '../http/apiConfig';
import type { NegotiationChatApiResponse } from '../apiTypes';

const token = () => localStorage.getItem('kurali_auth_token');

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value);

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const auth = token();
  if (!auth) throw new Error('Please sign in to use bargaining chat.');
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers: {
      Accept: 'application/json',
      'Content-Type': 'application/json',
      Authorization: `Bearer ${auth}`,
      ...(init.headers || {}),
    },
  });
  const rawBody: unknown = await response.json().catch((): unknown => null);
  const body = isRecord(rawBody) ? rawBody : {};
  if (!response.ok) throw new Error(typeof body.message === 'string' ? body.message : typeof body.error === 'string' ? body.error : `Chat request failed (${response.status})`);
  return rawBody as T;
}

const normalizeChat = (raw: NegotiationChatApiResponse): NegotiationChat => ({
  id: String(raw.id),
  productId: String(raw.productId),
  productTitle: raw.productTitle || 'Product',
  productImage: raw.productImage || '',
  sellerId: String(raw.sellerId),
  sellerName: raw.sellerName || 'Seller',
  buyerName: raw.buyerName || 'Buyer',
  buyerEmail: raw.buyerEmail || '',
  messages: (raw.messages || []).map((message): ChatMessage => ({
    id: String(message.id),
    chatId: String(message.chatId || raw.id),
    senderRole: String(message.senderRole).toLowerCase() === 'seller' ? 'seller' : 'buyer',
    senderName: message.senderName || 'User',
    text: message.text || '',
    timestamp: message.timestamp || '',
    ...(message.offer ? { offer: {
      id: String(message.offer.id || message.id),
      productId: String(message.offer.productId || raw.productId),
      productTitle: message.offer.productTitle || raw.productTitle || 'Product',
      productImage: message.offer.productImage || raw.productImage || '',
      originalPrice: Number(message.offer.originalPrice ?? raw.originalPrice ?? 0),
      offeredPrice: Number(message.offer.offeredPrice),
      senderRole: String(message.offer.senderRole).toLowerCase() === 'seller' ? 'seller' : 'buyer',
      quantity: Number(message.offer.quantity || 1),
      status: String(message.offer.status || 'pending').toLowerCase() as BargainOffer['status'],
    } } : {}),
  })),
  lastUpdated: raw.lastUpdated || '',
  ...(raw.bargainStatus ? { bargainStatus: String(raw.bargainStatus).toUpperCase() as NegotiationChat['bargainStatus'] } : {}),
  ...(raw.expiresAt ? { expiresAt: String(raw.expiresAt) } : {}),
  ...(raw.originalPrice != null ? { originalPrice: Number(raw.originalPrice) } : {}),
  ...(raw.currentAgreedPrice != null ? { currentAgreedPrice: Number(raw.currentAgreedPrice) } : {}),
  ...(raw.currentAgreedOfferId ? { currentAgreedOfferId: String(raw.currentAgreedOfferId) } : {}),
});

export const negotiationChatApi = {
  async list(role: 'buyer' | 'seller'): Promise<NegotiationChat[]> {
    const rows = await request<NegotiationChatApiResponse[]>(`/negotiations?role=${encodeURIComponent(role.toUpperCase())}`);
    return rows.map(normalizeChat);
  },
  async listUnreadNotifications(role: 'buyer' | 'seller'): Promise<Array<{ id: string; chatId: string; message: string }>> {
    return request<Array<{ id: string; chatId: string; message: string }>>(
      `/negotiations/notifications?role=${encodeURIComponent(role.toUpperCase())}`
    );
  },
  async markNotificationRead(id: string, role: 'buyer' | 'seller'): Promise<void> {
    await request<void>(`/negotiations/notifications/${encodeURIComponent(id)}/read`, {
      method: 'POST',
      headers: { 'X-Active-Role': role.toUpperCase() },
    });
  },
  async open(product: Product): Promise<NegotiationChat> {
    const raw = await request<NegotiationChatApiResponse>('/negotiations', {
      method: 'POST',
      body: JSON.stringify({ productId: product.id }),
    });
    return normalizeChat(raw);
  },
  async send(chatId: string, text: string, role: 'buyer' | 'seller', offer?: BargainOffer): Promise<NegotiationChat> {
    const raw = await request<NegotiationChatApiResponse>(`/negotiations/${encodeURIComponent(chatId)}/messages`, {
      method: 'POST',
      headers: { 'X-Active-Role': role.toUpperCase() },
      body: JSON.stringify({ text, ...(offer ? { offerPrice: offer.offeredPrice } : {}) }),
    });
    return normalizeChat(raw);
  },
  async respond(chatId: string, offerId: string, role: 'buyer' | 'seller', action: 'accept' | 'reject' | 'counter', counterPrice?: number): Promise<NegotiationChat> {
    const raw = await request<NegotiationChatApiResponse>(`/negotiations/${encodeURIComponent(chatId)}/offers/${encodeURIComponent(offerId)}/respond`, {
      method: 'POST',
      headers: { 'X-Active-Role': role.toUpperCase() },
      body: JSON.stringify({ action, ...(counterPrice != null ? { counterPrice } : {}) }),
    });
    return normalizeChat(raw);
  },
};
