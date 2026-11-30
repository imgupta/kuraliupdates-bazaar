export interface BuyerSellerPaymentReader {
  getCheckoutPayments: (checkoutGroupId: string) => Promise<unknown>;
  getOrderPayment: (orderId: string) => Promise<unknown>;
}

export async function loadBuyerSellerPayments(
  api: BuyerSellerPaymentReader,
  orderId: string,
  checkoutGroupId?: string,
): Promise<unknown[]> {
  try {
    const result = checkoutGroupId
      ? await api.getCheckoutPayments(checkoutGroupId)
      : [await api.getOrderPayment(orderId)];
    return Array.isArray(result) ? result : [];
  } catch (error: unknown) {
    if (error instanceof Error && error.message.includes('404')) return [];
    throw error;
  }
}

export function getBuyerPaymentErrorMessage(error: unknown): string {
  return error instanceof Error && error.message
    ? error.message
    : 'Unable to load seller payment details. Please try again.';
}
