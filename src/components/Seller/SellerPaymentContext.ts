import {createContext} from 'react';

export type SellerPaymentRecord = {
  paymentId: string;
  orderId: string;
  paymentStatus: string;
  expectedAmount: number;
  utrReference?: string;
  submissionRevision?: string | null;
  buyerEmail?: string;
  refundStatus?: string;
  refundReason?: string;
};

export const isSubmissionRevision = (value: unknown): value is string =>
  typeof value === 'string' && /^[0-9a-f]{64}$/.test(value);

export const SellerPaymentContext = createContext<{
  payments: SellerPaymentRecord[] | null;
  pending: string | null;
  refreshing: boolean;
  refresh: () => Promise<void>;
  decide: (payment: SellerPaymentRecord, confirm: boolean) => Promise<void>;
  refund: (id: string, action: 'INITIATE'|'COMPLETE'|'REJECT', reference?: string) => Promise<boolean>;
} | null>(null);
