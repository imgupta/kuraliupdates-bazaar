import type { Dispatch, SetStateAction } from 'react';
import type { CartItem, DeliveryAgent, Order, OrderStatus } from '../../../types';
import type { UserProfile } from '../../../entities/userProfile';
import { buyerOrdersApi, OrderPlacementApiError } from '../../../services/domains/buyerOrdersApi';
import { deliveryApi } from '../../../services/domains/deliveryApi';
import { groupCheckoutOrders } from '../../../entities/orderGrouping';
import { buildCheckoutOrderDraft, type CheckoutOrderData } from '../../../entities/checkoutOrderDraft';

type OrderDeliveryOperationsOptions = {
  deliveryAgents: DeliveryAgent[];
  setDeliveryAgents: Dispatch<SetStateAction<DeliveryAgent[]>>;
  orders: Order[];
  setOrders: Dispatch<SetStateAction<Order[]>>;
  user: UserProfile;
  cart: CartItem[];
  cartCalculations: {
    itemSubtotal: number;
    totalBillDiscount: number;
    couponDiscount: number;
    deliveryFee: number;
    isFreeDelivery: boolean;
    finalTotal: number;
  };
  clearCart: () => void;
  setTrackingOrderId: Dispatch<SetStateAction<string | null>>;
  syncWithBackend: () => Promise<void>;
  showToast: (message: string, type?: 'success' | 'info' | 'error') => void;
};

export const useOrderDeliveryOperations = ({
  deliveryAgents, setDeliveryAgents, orders, setOrders, user,
  cart, cartCalculations, clearCart, setTrackingOrderId, syncWithBackend, showToast,
}: OrderDeliveryOperationsOptions) => {
  const createOrder = async (orderData: CheckoutOrderData): Promise<Order | null> => {
    const checkoutItems = orderData.items ?? cart;
    if (checkoutItems.length === 0) return null;
    const isIsolatedCheckout = orderData.items !== undefined;
    const newOrder = buildCheckoutOrderDraft({
      orderData,
      checkoutItems,
      user,
      cartCalculations,
      isolatedCheckout: isIsolatedCheckout,
    });

    let response: any;
    try {
      response = await buyerOrdersApi.placeOrder(newOrder, orderData.expectedQuote);
    } catch (error) {
      if (error instanceof OrderPlacementApiError && error.recover) {
        const prior = await error.recover().catch(() => null);
        if (prior && window.confirm(
          `Order reference ${prior.reference} was already placed. Cancel to check Order History. Start a separate purchase? You will review the price again before placing it.`
        ) && prior.startNew()) {
          showToast('Review the current price before placing a separate order.', 'info');
          return null;
        }
      }
      const checkoutError = error as Error & { correlationId?: string; status?: number | null };
      const reference = checkoutError.correlationId && checkoutError.correlationId !== 'network'
        ? ` (Ref: ${checkoutError.correlationId})`
        : '';
      showToast(`${checkoutError.message || 'Unable to place order. Please check Order History before retrying.'}${reference}`, 'error');
      return null;
    }
    const serverOrderEntries = Array.isArray(response?.orders) ? response.orders.filter((entry: any) => entry?.order) : [];
    const serverOrders = serverOrderEntries.map((entry: any) => entry.order);
    const serverOrder = response?.order || serverOrders[0];
    if (!serverOrder?.orderId) {
      showToast('The server response did not confirm an order. Your cart has been kept; check Order History before retrying.', 'error');
      return null;
    }

    const isStorePickupCheckout = String(orderData.fulfilmentMode || 'DELIVERY').toUpperCase() === 'STORE_PICKUP';
    const confirmed: Order = {
      ...newOrder,
      id: serverOrder.orderId,
      subtotal: Number(serverOrder.subtotal ?? newOrder.subtotal),
      itemSubtotal: Number(serverOrder.subtotal ?? newOrder.itemSubtotal),
      billDiscountAmount: Number(serverOrder.billDiscountAmount ?? 0),
      couponDiscountAmount: Number(serverOrder.couponDiscountAmount ?? 0),
      deliveryFee: Number(serverOrder.deliveryFee ?? 0),
      isFreeDelivery: Number(serverOrder.isFreeDelivery) === 1,
      totalAmount: Number(serverOrder.totalAmount ?? newOrder.totalAmount),
      paymentStatus: String(serverOrder.paymentStatus || 'PENDING_COD').toLowerCase() as Order['paymentStatus'],
      status: String(serverOrder.status || 'PLACED').toLowerCase() as OrderStatus,
      fulfilmentMode: serverOrder.fulfilmentMode || orderData.fulfilmentMode || 'DELIVERY',
      estimatedDeliveryMins: serverOrder.estimatedDeliveryMins,
      estimatedDeliveryTime: serverOrder.estimatedDeliveryMins ? `${serverOrder.estimatedDeliveryMins} mins` : undefined,
      checkoutGroupId: serverOrder.checkoutGroupId,
      deliveryOtp: isStorePickupCheckout ? response?.deliveryOtp || serverOrder.deliveryOtp || '' : '',
    };
    const confirmedOrders: Order[] = serverOrders.length > 0
      ? serverOrderEntries.map((placement: any) => ({
          ...confirmed,
          id: placement.order.orderId,
          status: String(placement.order.status || 'PLACED').toLowerCase() as OrderStatus,
          deliveryOtp: isStorePickupCheckout ? placement.deliveryOtp || '' : '',
          sellerId: placement.order.sellerId || confirmed.sellerId,
          sellerName: placement.order.sellerName || confirmed.sellerName,
          sellerAddress: placement.order.sellerAddress || '',
          sellerLocality: placement.order.sellerLocality || confirmed.sellerLocality,
          subtotal: Number(placement.order.subtotal ?? 0),
          itemSubtotal: Number(placement.order.subtotal ?? 0),
          billDiscountAmount: Number(placement.order.billDiscountAmount ?? 0),
          couponDiscountAmount: Number(placement.order.couponDiscountAmount ?? 0),
          deliveryFee: Number(placement.order.deliveryFee ?? 0),
          totalAmount: Number(placement.order.totalAmount ?? 0),
          fulfilmentMode: placement.order.fulfilmentMode || orderData.fulfilmentMode || 'DELIVERY',
          estimatedDeliveryMins: placement.order.estimatedDeliveryMins,
          estimatedDeliveryTime: placement.order.estimatedDeliveryMins ? `${placement.order.estimatedDeliveryMins} mins` : undefined,
          checkoutGroupId: placement.order.checkoutGroupId,
          items: (placement.order.items || []).map((line: any) => ({ ...line })),
        }))
      : [confirmed];
    const groupedBuyerOrders = groupCheckoutOrders(confirmedOrders);
    // Delivery checkouts become one buyer-facing group. Store-pickup seller
    // orders remain independent, but all of them must survive in local history.
    const independentPickupCheckout = isStorePickupCheckout && confirmedOrders.length > 1;
    const buyerOrder = groupedBuyerOrders[0] || confirmed;
    const ordersForContext = independentPickupCheckout ? groupedBuyerOrders : [buyerOrder];
    const confirmationOrder: Order = independentPickupCheckout ? {
      ...buyerOrder,
      checkoutGroupOrders: confirmedOrders,
      checkoutGroupOrderIds: confirmedOrders.map(order => order.id),
      sellerIds: [...new Set(confirmedOrders.map(order => order.sellerId).filter(Boolean))],
      sellerNames: [...new Set(confirmedOrders.map(order => order.sellerName).filter(Boolean))],
      sellerName: [...new Set(confirmedOrders.map(order => order.sellerName).filter(Boolean))].join(', '),
      items: confirmedOrders.flatMap(order => order.items || []),
      subtotal: confirmedOrders.reduce((sum, order) => sum + Number(order.subtotal || 0), 0),
      itemSubtotal: confirmedOrders.reduce((sum, order) => sum + Number(order.itemSubtotal ?? order.subtotal ?? 0), 0),
      billDiscountAmount: confirmedOrders.reduce((sum, order) => sum + Number(order.billDiscountAmount || 0), 0),
      couponDiscountAmount: confirmedOrders.reduce((sum, order) => sum + Number(order.couponDiscountAmount || 0), 0),
      deliveryFee: 0,
      totalAmount: confirmedOrders.reduce((sum, order) => sum + Number(order.totalAmount || 0), 0),
      fulfilmentMode: 'STORE_PICKUP',
      deliveryOtp: '',
    } : buyerOrder;
    const replacedIds = new Set(confirmedOrders.map(order => order.id));
    setOrders(prev => [...ordersForContext, ...prev.filter(order =>
      !replacedIds.has(order.id) && (!buyerOrder.checkoutGroupId || order.checkoutGroupId !== buyerOrder.checkoutGroupId)
    )]);
    if (!isIsolatedCheckout) clearCart();
    setTrackingOrderId(buyerOrder.id);
    showToast(confirmedOrders.length > 1
      ? `One KuraliUpdates order placed across ${confirmedOrders.length} stores!`
      : `Order #${confirmed.id} placed successfully!`, 'success');
    return confirmationOrder;
  };

  const updateOrderStatus = (orderId: string, status: OrderStatus, note?: string) => {
    setOrders(prev =>
      prev.map(ord => {
        if (ord.id !== orderId) return ord;
        return {
          ...ord,
          status,
          statusUpdates: [
            ...ord.statusUpdates,
            {
              status,
              timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
              note: note || `Order updated to ${status}.`,
            },
          ],
        };
      })
    );
    showToast(`Order status updated to ${status.toUpperCase()}`, 'info');
  };

  // Delivery Actions
  const claimDeliveryJob = async (orderId: string, agentId: string): Promise<void> => {
    const agent = deliveryAgents.find(a => a.id === agentId);
    // The server owns assignment and lifecycle state. Update the local projection
    // only after the claim endpoint confirms success; HTTP conflicts throw.
    await deliveryApi.claimDeliveryJob(orderId, agentId);

    setOrders(prev =>
      prev.map(ord => {
        if (ord.id !== orderId) return ord;
        return {
          ...ord,
          deliveryAgentId: agentId,
          deliveryAgentName: agent?.name || 'Kurali Express Partner',
          deliveryAgentPhone: agent?.phone || '',
          status: 'assigned_to_delivery',
          statusUpdates: [
            ...ord.statusUpdates,
            {
              status: 'assigned_to_delivery',
              timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
              note: `Claimed by delivery rider ${agent?.name || ''}. En route to buyer.`,
            },
          ],
        };
      })
    );
    showToast('Delivery order claimed successfully.', 'success');
    await syncWithBackend();
  };

  const completeDelivery = async (orderId: string, otp: string): Promise<{ success: boolean; message: string }> => {
    // Oracle owns the delivery transition, COD payment finality and rider payout.
    // Do not estimate or optimistically mutate those values in browser state.
    const verification = await deliveryApi.verifyDeliveryOtp(orderId, otp.trim());
    if (!verification.success) {
      return { success: false, message: verification.message || 'Unable to verify delivery OTP.' };
    }

    return {
      success: true,
      message: verification.message || 'Delivery completed successfully.',
    };
  };


  return { createOrder, updateOrderStatus, claimDeliveryJob, completeDelivery };
};
