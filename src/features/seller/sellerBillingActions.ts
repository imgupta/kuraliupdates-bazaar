export type BillingAmount = number | string | null | undefined;

export interface SellerBillingCharge {
  LEDGER_ID?: string | number;
  ORDER_ID?: string | number | null;
  ENTRY_TYPE?: string;
  BASIS_AMOUNT?: BillingAmount;
  RATE?: BillingAmount;
  AMOUNT?: BillingAmount;
  DESCRIPTION?: string;
  CREATED_AT?: string | null;
}

export interface SellerBillingTopup {
  TOPUP_ID: string;
  AMOUNT: BillingAmount;
  PAYMENT_METHOD: string;
  PAYMENT_REFERENCE: string;
  STATUS: string;
  REVIEW_NOTE?: string | null;
  SUBMITTED_AT?: string | null;
}

export interface SellerBillingInvoice {
  INVOICE_ID: string;
  PERIOD_START: string;
  PERIOD_END: string;
  DUE_DATE: string;
  STATUS: string;
  DOCUMENT_TYPE?: 'COMMERCIAL_STATEMENT' | 'STATUTORY_TAX_INVOICE' | string;
  TAX_STATUS?: 'NOT_ASSESSED' | 'CONFIGURED' | 'REVIEW_REQUIRED' | string;
  STATUTORY_ENABLED?: number | boolean;
  ISSUER_TYPE?: string;
  TOTAL_AMOUNT: BillingAmount;
  PAID_AMOUNT: BillingAmount;
  CREDIT_NOTE_AMOUNT?: BillingAmount;
  DEBIT_NOTE_AMOUNT?: BillingAmount;
  OUTSTANDING_AMOUNT: BillingAmount;
}

export interface SellerBillingLedgerEntry {
  ENTRY_ID: string;
  ENTRY_TYPE: string;
  AMOUNT: BillingAmount;
  REFERENCE_ID?: string | null;
  DESCRIPTION?: string | null;
  CREATED_AT?: string | null;
}

export interface SellerBillingData {
  prepaidBalance: BillingAmount;
  prepaidReceived: BillingAmount;
  prepaidConsumed: BillingAmount;
  availableCredit: BillingAmount;
  outstandingAmount: BillingAmount;
  commissionNet: BillingAmount;
  subscriptionOutstanding: BillingAmount;
  grossDue: BillingAmount;
  orderCharges: SellerBillingCharge[];
  topups: SellerBillingTopup[];
  prepaidLedger: SellerBillingLedgerEntry[];
  platformFeeStatus: string;
  notice: string;
  invoices: SellerBillingInvoice[];
}

export interface SellerTopupPayload {
  amount: number;
  method: string;
  reference: string;
  note: string;
}

export interface SellerBillingActions {
  loadBilling: () => Promise<SellerBillingData>;
  submitTopup: (payload: SellerTopupPayload) => Promise<{ message?: string }>;
  downloadInvoice: (invoiceId: string) => Promise<Blob>;
}

type FetchLike = (input: string, init?: RequestInit) => Promise<Response>;
type HeadersFactory = () => Record<string, string>;

function responseErrorMessage(body: unknown, fallback: string): string {
  if (body && typeof body === 'object') {
    const record = body as Record<string, unknown>;
    if (typeof record.message === 'string' && record.message.trim()) return record.message;
    if (typeof record.detail === 'string' && record.detail.trim()) return record.detail;
  }
  return fallback;
}

async function readJson<T>(response: Response): Promise<T> {
  const raw = await response.text();
  let body: unknown = {};
  try {
    body = raw ? JSON.parse(raw) as unknown : {};
  } catch {
    body = {};
  }
  if (!response.ok) throw new Error(responseErrorMessage(body, 'Request failed (' + response.status + ')'));
  return body as T;
}

export function createSellerBillingActions(
  fetcher: FetchLike,
  apiBaseUrl: string,
  getHeaders: HeadersFactory,
): SellerBillingActions {
  return {
    async loadBilling() {
      const response = await fetcher(apiBaseUrl + '/sellers/me/billing', {
        headers: getHeaders(),
        cache: 'no-store',
      });
      return readJson<SellerBillingData>(response);
    },
    async submitTopup(payload) {
      const response = await fetcher(apiBaseUrl + '/sellers/me/prepaid-topups', {
        method: 'POST',
        headers: { ...getHeaders(), 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      });
      return readJson<{ message?: string }>(response);
    },
    async downloadInvoice(invoiceId) {
      const response = await fetcher(apiBaseUrl + '/sellers/me/billing/invoices/' + encodeURIComponent(invoiceId) + '/pdf', {
        headers: getHeaders(),
      });
      if (!response.ok) {
        const raw = await response.text();
        let body: unknown = {};
        try {
          body = raw ? JSON.parse(raw) as unknown : {};
        } catch {
          body = {};
        }
        throw new Error(responseErrorMessage(body, 'Unable to download invoice PDF'));
      }
      return response.blob();
    },
  };
}

export function formatSellerBillingMoney(value: BillingAmount): string {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(Number(value || 0));
}

export function sellerBillingStatusTone(status: string): string {
  if (status === 'VERIFIED' || status === 'PAID') return 'border-emerald-200 bg-emerald-50 text-emerald-800';
  if (status === 'REJECTED' || status === 'OVERDUE') return 'border-rose-200 bg-rose-50 text-rose-800';
  if (status === 'PENDING' || status === 'PARTIALLY_PAID') return 'border-amber-200 bg-amber-50 text-amber-900';
  return 'border-slate-200 bg-slate-50 text-slate-700';
}
