import type { Order } from '../types';

type BuyerIdentity = { email?: string | null; phone?: string | null };

const normalizeEmail = (value?: string | null) => String(value || '').trim().toLowerCase();
const normalizePhone = (value?: string | null) => String(value || '').replace(/\D/g, '').slice(-10);

export const matchesBuyerOrderIdentity = (order: Pick<Order, 'buyerEmail' | 'buyerPhone'>, identity: BuyerIdentity): boolean => {
  const email = normalizeEmail(identity.email);
  const phone = normalizePhone(identity.phone);
  const orderEmail = normalizeEmail(order.buyerEmail);
  const orderPhone = normalizePhone(order.buyerPhone);
  return Boolean((email && orderEmail && email === orderEmail) || (phone && orderPhone && phone.length === 10 && orderPhone.length === 10 && phone === orderPhone));
};

const TERMINAL_ORDER_STATUSES = new Set([
  'delivered', 'completed', 'cancelled', 'canceled', 'rejected',
  'failed', 'refunded', 'returned', 'closed',
]);

export const isActiveBuyerOrder = (order: Pick<Order, 'status'>): boolean => {
  const status = String(order.status || 'placed').trim().replace(/[\s-]+/g, '_').toLowerCase();
  return !TERMINAL_ORDER_STATUSES.has(status);
};

/** Keep cancelled seller rows visible while a sibling in the same delivery checkout remains active. Store Pickup orders stay independent. */
export const retainActiveBuyerCheckoutSiblings = (orders: Order[]): Order[] => {
  const activeCheckoutGroupIds = new Set(orders
    .filter(order => order.checkoutGroupId && order.fulfilmentMode !== 'STORE_PICKUP' && isActiveBuyerOrder(order))
    .map(order => order.checkoutGroupId as string));
  return orders.filter(order => isActiveBuyerOrder(order)
    || Boolean(order.checkoutGroupId && order.fulfilmentMode !== 'STORE_PICKUP'
      && activeCheckoutGroupIds.has(order.checkoutGroupId)));
};

/**
 * A confirmed checkout response is inserted optimistically before the list API
 * necessarily observes the transaction. Preserve only this buyer's recent,
 * active local confirmations when an overlapping/stale list sync completes.
 */
export const mergeBuyerOrderSnapshots = (
  remoteOrders: Order[],
  localOrders: Order[],
  identity: BuyerIdentity,
  now = Date.now(),
): Order[] => {
  const merged = [...remoteOrders];
  const knownIds = new Set(remoteOrders.map(order => order.id).filter(Boolean));
  const knownCheckoutGroups = new Set(remoteOrders.filter(order => order.fulfilmentMode !== 'STORE_PICKUP').map(order => order.checkoutGroupId).filter(Boolean));
  const confirmationWindowMs = 15 * 60 * 1000;

  for (const localOrder of localOrders) {
    const placedAt = Date.parse(localOrder.placedAt || '');
    const age = now - placedAt;
    if (!localOrder.id || knownIds.has(localOrder.id)
      || (localOrder.checkoutGroupId && localOrder.fulfilmentMode !== 'STORE_PICKUP' && knownCheckoutGroups.has(localOrder.checkoutGroupId))
      || !Number.isFinite(placedAt) || age < -60_000 || age > confirmationWindowMs
      || !isActiveBuyerOrder(localOrder) || !matchesBuyerOrderIdentity(localOrder, identity)) continue;
    merged.push(localOrder);
    knownIds.add(localOrder.id);
    if (localOrder.checkoutGroupId && localOrder.fulfilmentMode !== 'STORE_PICKUP') knownCheckoutGroups.add(localOrder.checkoutGroupId);
  }

  return merged.sort((a, b) => Date.parse(b.placedAt || '') - Date.parse(a.placedAt || ''));
};
