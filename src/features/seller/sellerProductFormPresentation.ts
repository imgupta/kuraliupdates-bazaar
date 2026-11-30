export type SellerPriceInput = string | number;

export function getSellerProductDisplayPrice(
  sellerPrice: SellerPriceInput,
  additionalDiscountPercent: SellerPriceInput,
): number {
  return Math.round(Number(sellerPrice) * (1 - Number(additionalDiscountPercent || 0) / 100));
}
