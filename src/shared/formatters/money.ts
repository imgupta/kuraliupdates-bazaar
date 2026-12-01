/** Shared Indian Rupee formatter for Buyer and Seller presentation. */
const INR_FORMATTER = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', minimumFractionDigits: 2, maximumFractionDigits: 2 });
export const formatINR = (value: number | string | null | undefined): string => {
  const amount = Number(value ?? 0);
  return INR_FORMATTER.format(Number.isFinite(amount) ? amount : 0);
};
