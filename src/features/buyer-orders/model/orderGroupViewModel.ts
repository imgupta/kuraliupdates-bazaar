import type { Order } from '../../../types';
import { groupCheckoutOrders } from '../../../entities/orderGrouping';

export interface BuyerSellerOrderViewModel {
  orderId: string;
  sourceOrder: Order;
  sellerId: string;
  sellerName: string;
  status: string;
  paymentStatus: string;
  fulfilmentMode: string;
  itemCount: number;
  totalAmount: number;
}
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
export const toBuyerOrderGroupViewModels = (orders: Order[]): BuyerOrderGroupViewModel[] =>
  groupCheckoutOrders(orders).map(group => {
    const children = Array.isArray(group.checkoutGroupOrders) && group.checkoutGroupOrders.length
      ? group.checkoutGroupOrders
      : [group];
    const sellerOrders = children.map(child => ({
      orderId: child.id,
      sourceOrder: child,
      sellerId: child.sellerId || '',
      sellerName: child.sellerName || 'Local store',
      status: String(child.status || 'placed'),
      paymentStatus: String(child.paymentStatus || 'pending'),
      fulfilmentMode: String(child.fulfilmentMode || 'DELIVERY'),
      itemCount: (child.items || []).reduce((sum, item) => sum + Math.max(0, Number(item.quantity) || 0), 0),
      totalAmount: Number(child.totalAmount || 0),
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
