import type { Order } from '../../../types';
import { groupCheckoutOrders } from '../../../entities/orderGrouping';

export interface BuyerSellerOrderViewModel {
  orderId: string;
  sourceOrder?: Order;
  sellerId: string;
  sellerName: string;
  status: string;
  paymentStatus: string;
  fulfilmentMode: string;
  itemCount: number;
  totalAmount: number;
  hasDeliveryAssignment: boolean;
}
export interface SellerOrderPresentationInput {
  id: string | number;
  sellerId?: string;
  sellerName?: string;
  status?: string;
  paymentStatus?: string;
  fulfilmentMode?: string;
  items?: Array<{ quantity?: number | string }>;
  totalAmount?: number | string;
  deliveryAgentId?: string;
  combinedDeliveryBatchId?: string;
}

/** Shared seller-suborder projection used by buyer grouped views and seller order cards. */
export const toSellerOrderViewModel = (order: SellerOrderPresentationInput): BuyerSellerOrderViewModel => ({
  orderId: String(order.id),
  sellerId: order.sellerId || '',
  sellerName: order.sellerName || 'Local store',
  status: String(order.status || 'placed'),
  paymentStatus: String(order.paymentStatus || 'pending'),
  fulfilmentMode: String(order.fulfilmentMode || 'DELIVERY'),
  itemCount: (order.items || []).reduce((sum, item) => sum + Math.max(0, Number(item.quantity) || 0), 0),
  totalAmount: Number(order.totalAmount || 0),
  hasDeliveryAssignment: Boolean(order.deliveryAgentId || order.combinedDeliveryBatchId),
});
export interface BuyerOrderGroupViewModel {
  id: string;
  sourceOrder: Order;
  checkoutGroupId?: string;
  status: string;
  paymentStatus: string;
  totalAmount: number;
  itemCount: number;
  isMultiSeller: boolean;
  sellerOrders: BuyerSellerOrderViewModel[];
}

/** One display model for a buyer checkout, retaining each seller order's independent state. */
export const toBuyerOrderGroupViewModels = (orders: Order[]): BuyerOrderGroupViewModel[] => {
  // AppContext stores an already grouped buyer order; API order history may
  // instead return raw seller suborders. Flatten once so both sources project
  // to the exact same seller-level rows without nesting a checkout as a child.
  const sellerOrders = orders.flatMap(order =>
    Array.isArray(order.checkoutGroupOrders) && order.checkoutGroupOrders.length > 0
      ? order.checkoutGroupOrders
      : [order],
  );
  return groupCheckoutOrders(sellerOrders).map(group => {
    const children = Array.isArray(group.checkoutGroupOrders) && group.checkoutGroupOrders.length
      ? group.checkoutGroupOrders
      : [group];
    const sellerOrders = children.map(child => ({
      ...toSellerOrderViewModel(child),
      sourceOrder: child,
    }));
    const paymentStates = new Set(sellerOrders.map(item => item.paymentStatus));
    return {
      id: group.id,
      sourceOrder: group,
      checkoutGroupId: group.checkoutGroupId,
      status: String(group.status || 'placed'),
      paymentStatus: paymentStates.size > 1 ? 'mixed' : sellerOrders[0]?.paymentStatus || 'pending',
      totalAmount: Number(group.totalAmount || 0),
      itemCount: sellerOrders.reduce((sum, item) => sum + item.itemCount, 0),
      isMultiSeller: sellerOrders.length > 1,
      sellerOrders,
    };
  });
};

/** Mirrors the buyer cancellation gate: one standalone order or every remaining seller order must be cancellable. */
export const canCancelBuyerOrderGroup = (group: BuyerOrderGroupViewModel): boolean => {
  const remaining = group.sellerOrders.filter(item => item.status.toLowerCase() !== 'cancelled');
  return remaining.length > 0 && remaining.every(item =>
    ['placed', 'accepted_by_seller'].includes(item.status.toLowerCase())
      && !['paid', 'payment_confirmed'].includes(item.paymentStatus.toLowerCase())
      && !item.hasDeliveryAssignment,
  );
};
