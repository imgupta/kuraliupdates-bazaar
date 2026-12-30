import type { CartItem, Order } from '../types';
import type { UserProfile } from './userProfile';

export type CheckoutOrderData = {
  expectedQuote?: import('../services/domains/buyerOrdersApi').CheckoutQuote;
  buyerName?: string;
  buyerPhone?: string;
  deliveryAddress: string;
  deliveryLocality?: string;
  deliveryPhone?: string;
  customerNotes?: string;
  paymentMethod: 'COD' | 'UPI' | 'StorePay' | 'Card' | 'NetBanking';
  fulfilmentMode?: 'DELIVERY' | 'STORE_PICKUP';
  deliveryLatitude?: number;
  deliveryLongitude?: number;
  deliveryPlaceId?: string;
  items?: CartItem[];
};

export type CheckoutOrderTotals = {
  itemSubtotal: number;
  totalBillDiscount: number;
  couponDiscount: number;
  deliveryFee: number;
  isFreeDelivery: boolean;
  finalTotal: number;
};

/** Build the local order snapshot sent to the server; the server remains authoritative for totals and status. */
export const buildCheckoutOrderDraft = ({
  orderData,
  checkoutItems,
  user,
  cartCalculations,
  isolatedCheckout,
}: {
  orderData: CheckoutOrderData;
  checkoutItems: CartItem[];
  user: UserProfile;
  cartCalculations: CheckoutOrderTotals;
  isolatedCheckout: boolean;
}): Order => {
  const sellerIds = Array.from(new Set(checkoutItems.map(item => item.product.sellerId)));
  const checkoutSubtotal = checkoutItems.reduce((sum, item) => {
    const unitPrice = item.negotiatedPrice ?? Number((item.product.sellerPrice * (1 - (item.product.additionalDiscountPercent || 0) / 100)).toFixed(2));
    return sum + unitPrice * item.quantity;
  }, 0);

  return {
    id: '',
    buyerName: orderData.buyerName || user.name || 'Local Shopper',
    buyerEmail: user.email || '',
    buyerPhone: orderData.deliveryPhone || orderData.buyerPhone || user.phone || '',
    deliveryAddress: orderData.deliveryAddress,
    deliveryLocality: orderData.deliveryLocality || user.locality || 'Main Bazaar',
    sellerId: sellerIds[0],
    sellerName: checkoutItems[0].product.sellerName,
    sellerLocality: checkoutItems[0].product.sellerLocality,
    sellerIds,
    sellerNames: Array.from(new Set(checkoutItems.map(item => item.product.sellerName))),
    items: checkoutItems.map(item => ({ ...item })),
    subtotal: isolatedCheckout ? checkoutSubtotal : cartCalculations.itemSubtotal,
    itemSubtotal: isolatedCheckout ? checkoutSubtotal : cartCalculations.itemSubtotal,
    billDiscountAmount: isolatedCheckout ? 0 : cartCalculations.totalBillDiscount,
    billDiscount: isolatedCheckout ? 0 : cartCalculations.totalBillDiscount,
    couponDiscountAmount: isolatedCheckout ? 0 : cartCalculations.couponDiscount,
    couponDiscount: isolatedCheckout ? 0 : cartCalculations.couponDiscount,
    deliveryFee: isolatedCheckout ? 0 : cartCalculations.deliveryFee,
    isFreeDelivery: isolatedCheckout ? false : cartCalculations.isFreeDelivery,
    totalAmount: isolatedCheckout ? checkoutSubtotal : cartCalculations.finalTotal,
    paymentMethod: orderData.paymentMethod,
    fulfilmentMode: orderData.fulfilmentMode || 'DELIVERY',
    paymentStatus: 'pending',
    status: 'placed',
    deliveryOtp: '',
    placedAt: new Date().toISOString(),
    estimatedDeliveryTime: undefined,
    distanceKm: 1.4,
    deliveryLatitude: orderData.deliveryLatitude,
    deliveryLongitude: orderData.deliveryLongitude,
    deliveryPlaceId: orderData.deliveryPlaceId,
    statusUpdates: [{ status: 'placed', timestamp: new Date().toISOString(), note: 'Order placed by buyer.' }],
    customerNotes: orderData.customerNotes,
  };
};
