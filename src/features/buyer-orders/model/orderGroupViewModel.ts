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
  /** Current amount payable across non-cancelled seller orders only. */
  totalAmount: number;
  /** Original checkout snapshot total before seller cancellations. */
  originalTotalAmount: number;
  /** Persisted totals of cancelled seller orders, excluded from current payable. */
  cancelledOrderTotal: number;
  itemCount: number;
  isMultiSeller: boolean;
  cancellationEligible: boolean;
  sellerOrders: BuyerSellerOrderViewModel[];
}

const isCancelledSellerOrder = (item: BuyerSellerOrderViewModel): boolean =>
  ['cancelled', 'canceled'].includes(item.status.trim().toLowerCase());

const canCancelSellerOrderSet = (sellerOrders: BuyerSellerOrderViewModel[]): boolean => {
  const remaining = sellerOrders.filter(item => !isCancelledSellerOrder(item));
  return remaining.length > 0 && remaining.every(item =>
    ['placed', 'accepted_by_seller'].includes(item.status.toLowerCase())
      && !['paid', 'payment_confirmed'].includes(item.paymentStatus.toLowerCase())
      && !item.hasDeliveryAssignment,
  );
};

/** One display model for a buyer checkout, retaining each seller order's independent state. */
export const toBuyerOrderGroupViewModels = (orders: Order[]): BuyerOrderGroupViewModel[] => {
  // AppContext stores an already grouped buyer order; API order history may
  // instead return raw seller suborders. Flatten once so both sources project
  // to the exact same seller-level rows without nesting a checkout as a child.
  const allSellerOrders = orders.flatMap(order =>
    Array.isArray(order.checkoutGroupOrders) && order.checkoutGroupOrders.length > 0
      ? order.checkoutGroupOrders
      : [order],
  );
  return groupCheckoutOrders(allSellerOrders).map(group => {
    const children = Array.isArray(group.checkoutGroupOrders) && group.checkoutGroupOrders.length
      ? group.checkoutGroupOrders
      : [group];
    const sellerOrders = children.map(child => ({
      ...toSellerOrderViewModel(child),
      sourceOrder: child,
    }));
    // Store-pickup orders remain separate cards, but buyer cancellation is
    // still checkout-wide. Evaluate eligibility against every sibling order.
    const cancellationChildren = group.checkoutGroupId
      ? allSellerOrders.filter(order => order.checkoutGroupId === group.checkoutGroupId)
      : children;
    const cancellationEligible = canCancelSellerOrderSet(cancellationChildren.map(toSellerOrderViewModel));
    const paymentStates = new Set(sellerOrders.map(item => item.paymentStatus));
    const activeSellerOrders = sellerOrders.filter(item => !isCancelledSellerOrder(item));
    const cancelledSellerOrders = sellerOrders.filter(isCancelledSellerOrder);
    const originalTotalAmount = sellerOrders.reduce((sum, item) => sum + item.totalAmount, 0);
    const cancelledOrderTotal = cancelledSellerOrders.reduce((sum, item) => sum + item.totalAmount, 0);
    const revisedPayableTotal = activeSellerOrders.reduce((sum, item) => sum + item.totalAmount, 0);
    return {
      id: group.id,
      sourceOrder: group,
      checkoutGroupId: group.checkoutGroupId,
      status: String(group.status || 'placed'),
      paymentStatus: paymentStates.size > 1 ? 'mixed' : sellerOrders[0]?.paymentStatus || 'pending',
      // A seller cancellation does not mutate the stored financial snapshot.
      // The Buyer-facing payable is therefore the sum of remaining child totals;
      // each child's existing delivery-fee allocation remains unchanged.
      totalAmount: revisedPayableTotal,
      originalTotalAmount,
      cancelledOrderTotal,
      itemCount: activeSellerOrders.reduce((sum, item) => sum + item.itemCount, 0),
      isMultiSeller: sellerOrders.length > 1,
      cancellationEligible,
      sellerOrders,
    };
  });
};

/** Mirrors the server's all-or-nothing buyer cancellation gate, including store-pickup siblings. */
export const canCancelBuyerOrderGroup = (group: BuyerOrderGroupViewModel): boolean => group.cancellationEligible;
