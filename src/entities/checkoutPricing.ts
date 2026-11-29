import type { CartItem } from '../types';

export type CheckoutCartCalculations = {
  subtotal: number;
  billDiscount: number;
  couponDiscount: number;
  itemSubtotal: number;
  deliveryFee: number;
  finalTotal: number;
};

export const checkoutUnitPrice = (item: CartItem): number => item.negotiatedPrice
  ?? Number((item.product.sellerPrice * (1 - (item.product.additionalDiscountPercent || 0) / 100)).toFixed(2));

export const checkoutItemSubtotal = (items: CartItem[]): number =>
  items.reduce((sum, item) => sum + (item.negotiatedPrice
    ?? item.product.sellerPrice * (1 - (item.product.additionalDiscountPercent || 0) / 100)) * item.quantity, 0);

export const checkoutReferenceSavings = (items: CartItem[]): number =>
  items.reduce((sum, item) => sum + Math.max(0, item.product.mrp - checkoutUnitPrice(item)) * item.quantity, 0);

export const buyNowDeliveryFee = (items: CartItem[], subtotal: number): number => {
  const seller = items[0]?.product;
  return seller && subtotal >= Number(seller.minOrderForFreeDelivery ?? 499)
    ? 0
    : Number(seller?.baseDeliveryFee ?? 35);
};

export const checkoutSellerIds = (items: CartItem[]): string[] =>
  [...new Set(items.map(item => item.product.sellerId))].filter(Boolean).sort();

export const checkoutPickupTotal = (
  isolatedBuyNow: boolean,
  itemSubtotal: number,
  calculations: CheckoutCartCalculations,
): number => isolatedBuyNow
  ? itemSubtotal
  : Math.max(0, calculations.subtotal - calculations.billDiscount - calculations.couponDiscount);
