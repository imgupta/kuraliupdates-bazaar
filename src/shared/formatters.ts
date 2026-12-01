export type CurrencyFormatOptions = {
  locale?: string;
  currency?: string;
  minimumFractionDigits?: number;
  maximumFractionDigits?: number;
};

const toFiniteNumber = (value: unknown): number => {
  if (typeof value === 'number') return Number.isFinite(value) ? value : 0;
  if (typeof value !== 'string' || value.trim() === '') return 0;
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : 0;
};

/** Format money consistently for the Indian marketplace UI. */
export const formatCurrency = (
  value: unknown,
  options: CurrencyFormatOptions = {},
): string => {
  const currency = options.currency || 'INR';
  return new Intl.NumberFormat(options.locale || 'en-IN', {
    style: 'currency',
    currency,
    minimumFractionDigits: options.minimumFractionDigits ?? 2,
    maximumFractionDigits: options.maximumFractionDigits ?? 2,
  }).format(toFiniteNumber(value));
};

export type DateTimeFormatOptions = Intl.DateTimeFormatOptions & {
  locale?: string;
};

/** Format a date/time consistently and safely for UI display. */
export const formatDateTime = (
  value: string | number | Date | null | undefined,
  options: DateTimeFormatOptions = {},
): string => {
  if (value === null || value === undefined || value === '') return 'Date unavailable';
  const date = value instanceof Date ? new Date(value.getTime()) : new Date(value);
  if (!Number.isFinite(date.getTime())) return 'Date unavailable';

  const { locale = 'en-IN', ...dateOptions } = options;
  return new Intl.DateTimeFormat(locale, {
    dateStyle: 'medium',
    timeStyle: 'short',
    ...dateOptions,
  }).format(date);
};
