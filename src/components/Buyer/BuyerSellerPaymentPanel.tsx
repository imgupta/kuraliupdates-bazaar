import React, { useEffect, useState } from 'react';
import { CheckCircle2, Clock, Copy, RefreshCw, ShieldCheck } from 'lucide-react';
import { buyerPaymentsApi } from '../../services/domains/buyerPaymentsApi';
import { getBuyerPaymentErrorMessage, loadBuyerSellerPayments } from '../../features/buyer/buyerPaymentPanelActions';

type SellerPayment = {
  paymentId: string;
  orderId: string;
  expectedAmount: number;
  upiId: string;
  payeeName: string;
  paymentStatus: string;
  upiIntentUri?: string | null;
  utrReference?: string;
  expiresAt?: string;
  refundStatus?: string;
  refundReason?: string;
  refundReference?: string;
};

const statusLabel = (value?: string) => String(value || 'UNKNOWN').replaceAll('_', ' ').toLowerCase();

export const BuyerSellerPaymentPanel: React.FC<{ orderId: string; checkoutGroupId?: string }> = ({ orderId, checkoutGroupId }) => {
  const [payments, setPayments] = useState<SellerPayment[]>([]);
  const [utr, setUtr] = useState<Record<string, string>>({});
  const [refundReason, setRefundReason] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const result = await loadBuyerSellerPayments(buyerPaymentsApi, orderId, checkoutGroupId);
      setPayments(result as SellerPayment[]);
    } catch (loadError: unknown) {
      setError(getBuyerPaymentErrorMessage(loadError));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, [orderId, checkoutGroupId]);

  const submit = async (payment: SellerPayment) => {
    const reference = (utr[payment.orderId] || '').trim();
    if (!reference) return;
    setBusy(payment.orderId);
    try {
      await buyerPaymentsApi.submitUtr(payment.orderId, reference);
      setUtr(previous => ({ ...previous, [payment.orderId]: '' }));
      await load();
    } catch (submitError: unknown) {
      setError(getBuyerPaymentErrorMessage(submitError));
    } finally {
      setBusy(null);
    }
  };

  const refund = async (payment: SellerPayment) => {
    const reason = (refundReason[payment.orderId] || '').trim();
    if (!reason) return;
    setBusy(payment.orderId);
    try {
      await buyerPaymentsApi.requestRefund(payment.orderId, reason);
      await load();
    } catch (refundError: unknown) {
      setError(refundError instanceof Error ? refundError.message : 'Unable to request seller refund.');
    } finally {
      setBusy(null);
    }
  };

  if (loading && payments.length === 0) {
    return (
      <section className="rounded-2xl border border-slate-200 bg-white p-4" aria-labelledby="seller-payment-title">
        <h3 id="seller-payment-title" className="text-sm font-extrabold text-slate-900">Seller payment status</h3>
        <p role="status" aria-live="polite" className="mt-2 text-xs text-slate-600">Loading seller payment details…</p>
      </section>
    );
  }

  if (payments.length === 0 && !error) {
    return (
      <section className="rounded-2xl border border-slate-200 bg-white p-4" aria-labelledby="seller-payment-title">
        <h3 id="seller-payment-title" className="text-sm font-extrabold text-slate-900">Seller payment status</h3>
        <p className="mt-2 text-xs text-slate-600">No separate seller-direct UPI payment is required for this order.</p>
      </section>
    );
  }

  return (
    <section className="rounded-2xl border border-amber-200 bg-white p-4 space-y-3" aria-labelledby="seller-payment-title">
      <div className="flex items-center justify-between gap-2">
        <div>
          <h3 id="seller-payment-title" className="text-sm font-extrabold text-slate-900">Pay each store directly</h3>
          <p className="text-[11px] text-slate-600">KuraliUpdates does not collect or hold these payments.</p>
        </div>
        <button type="button" onClick={() => void load()} disabled={loading}
          aria-label="Refresh seller payment status" className="flex min-h-11 min-w-11 items-center justify-center rounded-lg border disabled:opacity-50">
          <RefreshCw className="h-4 w-4" aria-hidden="true" />
        </button>
      </div>
      {loading && <p role="status" aria-live="polite" className="text-xs text-slate-600">Refreshing payment status…</p>}
      {error && (
        <div role="alert" aria-live="assertive" className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-rose-50 p-3 text-xs text-rose-700">
          <span>{error}</span>
          <button type="button" onClick={() => void load()} disabled={loading}
            className="min-h-11 rounded-lg border border-rose-300 px-3 font-bold disabled:opacity-50">Try again</button>
        </div>
      )}
      {payments.map(payment => (
        <div key={payment.paymentId} className="rounded-xl border border-slate-200 p-3 space-y-3">
          <div className="flex items-start justify-between gap-2">
            <div>
              <p className="text-xs font-bold text-slate-900">Seller order #{payment.orderId}</p>
              <p className="text-[11px] text-slate-600">Payee: {payment.payeeName}</p>
            </div>
            <span className="rounded-full bg-slate-100 px-2 py-1 text-[10px] font-bold">{statusLabel(payment.paymentStatus)}</span>
          </div>
          <div className="grid grid-cols-1 gap-3 rounded-lg bg-slate-50 p-3 sm:grid-cols-2">
            <div>
              <p className="text-[10px] text-slate-500">Exact seller payable</p>
              <p className="text-lg font-black">₹{Number(payment.expectedAmount || 0).toFixed(2)}</p>
            </div>
            <div className="min-w-0 sm:text-right">
              <p className="text-[10px] text-slate-500">Verified seller UPI ID</p>
              <p className="break-all text-xs font-bold">{payment.upiId}</p>
              <button type="button" onClick={() => void navigator.clipboard?.writeText(payment.upiId)}
                className="mt-1 inline-flex min-h-11 items-center gap-2 text-xs font-bold text-blue-700">
                <Copy className="h-4 w-4" aria-hidden="true" /> Copy UPI ID
              </button>
            </div>
          </div>
          {payment.upiIntentUri && ['AWAITING_PAYMENT', 'PAYMENT_REJECTED'].includes(payment.paymentStatus) && (
            <div className="space-y-2">
              <button type="button" onClick={() => {
                if (payment.upiIntentUri?.startsWith('upi://pay?')) window.location.assign(payment.upiIntentUri);
              }} className="min-h-11 w-full rounded-lg bg-emerald-600 px-3 py-3 text-xs font-extrabold text-white">
                Pay ₹{Number(payment.expectedAmount || 0).toFixed(2)} using UPI app
              </button>
              <p className="text-[11px] leading-relaxed text-slate-500">Opens an installed UPI app with seller and amount prefilled. Return here and submit the UTR; payment is not confirmed until the seller verifies receipt.</p>
            </div>
          )}
          {['AWAITING_PAYMENT', 'PAYMENT_REJECTED'].includes(payment.paymentStatus) && (
            <div className="space-y-2">
              <label className="block text-xs font-semibold" htmlFor={`seller-utr-${payment.orderId}`}>After paying the seller in your UPI app, enter the UTR/reference</label>
              <input id={`seller-utr-${payment.orderId}`} value={utr[payment.orderId] || ''}
                onChange={event => setUtr(previous => ({ ...previous, [payment.orderId]: event.target.value }))}
                maxLength={64} placeholder="UPI transaction reference" className="min-h-11 w-full rounded-lg border px-3 text-sm" />
              <button type="button" disabled={!utr[payment.orderId]?.trim() || busy === payment.orderId}
                onClick={() => void submit(payment)} className="min-h-11 rounded-lg bg-slate-900 px-4 text-xs font-bold text-white disabled:opacity-40">
                {busy === payment.orderId ? 'Submitting…' : 'Submit payment reference'}
              </button>
            </div>
          )}
          {payment.paymentStatus === 'AWAITING_SELLER_CONFIRMATION' && (
            <p className="flex items-center gap-2 text-xs text-amber-800"><Clock className="h-4 w-4" aria-hidden="true" />Reference {payment.utrReference} submitted. Waiting for seller confirmation.</p>
          )}
          {payment.paymentStatus === 'PAYMENT_CONFIRMED' && (
            <p className="flex items-center gap-2 text-xs font-bold text-emerald-700"><CheckCircle2 className="h-4 w-4" aria-hidden="true" />Seller confirmed payment.</p>
          )}
          {payment.paymentStatus === 'PAYMENT_EXPIRED' && <p className="text-xs text-rose-700">Payment request expired. Contact the seller before making another payment.</p>}
          {payment.refundStatus && payment.refundStatus !== 'NOT_REQUESTED' && (
            <p className="text-xs text-slate-700">Seller-funded refund: <strong>{statusLabel(payment.refundStatus)}</strong>{payment.refundReference ? ` · Ref ${payment.refundReference}` : ''}</p>
          )}
          {payment.paymentStatus === 'PAYMENT_CONFIRMED' && ['NOT_REQUESTED', 'REJECTED_BY_SELLER'].includes(payment.refundStatus || 'NOT_REQUESTED') && (
            <div className="space-y-2">
              <label className="block text-xs font-semibold" htmlFor={`seller-refund-${payment.orderId}`}>Reason for refund request</label>
              <input id={`seller-refund-${payment.orderId}`} value={refundReason[payment.orderId] || ''}
                onChange={event => setRefundReason(previous => ({ ...previous, [payment.orderId]: event.target.value }))}
                placeholder="Describe the issue" maxLength={500} className="min-h-11 w-full rounded-lg border px-3 text-sm" />
              <button type="button" disabled={!refundReason[payment.orderId]?.trim() || busy === payment.orderId}
                onClick={() => void refund(payment)} className="min-h-11 rounded-lg border border-amber-300 px-4 text-xs font-bold text-amber-800 disabled:opacity-40">
                Request refund from seller
              </button>
            </div>
          )}
          <p className="text-[11px] leading-relaxed text-slate-500"><ShieldCheck className="mr-1 inline h-3 w-3" aria-hidden="true" />UPI app return and UTR submission are not proof of payment. The seller must confirm the payment.</p>
        </div>
      ))}
    </section>
  );
};
