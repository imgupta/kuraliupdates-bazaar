import React, { useEffect, useState } from 'react';
import { API_BASE_URL } from '../../services/http/apiConfig';

type FinancialSummary = {
  orderId: string;
  snapshotVersion?: number;
  productSubtotal: number;
  billDiscount: number;
  couponDiscount: number;
  deliveryFee: number;
  buyerPlatformFee: number;
  productGst: number;
  buyerServiceGst: number;
  buyerPayable: number;
  sellerProductSaleValue?: number;
  sellerChargesTotal?: number;
  taxStatus: string;
  commissionBasisAmount?: number | null;
  commissionBasisStatus?: string;
  commissionPricingModel?: string | null;
  commissionRate?: number | null;
  sellerPlatformFeeActive?: number;
  sellerCharges?: Array<{
    chargeId: string;
    chargeType: string;
    basisAmount?: number | null;
    rate?: number | null;
    amount: number;
    description?: string;
  }>;
};

type Props = { orderId: string; view: 'buyer' | 'seller' };

const money = (value: unknown) => '₹' + Number(value || 0).toFixed(2);
const statusLabel = (value?: string) => value === 'TAX_EXCLUSIVE'
  ? 'Tax-exclusive basis configured'
  : value === 'NOT_APPLICABLE' ? 'Not applicable'
  : value === 'CONFIGURED' ? 'Configured'
  : value === 'REVIEW_REQUIRED' ? 'Needs review' : 'Not configured';

export const OrderFinancialBreakdown: React.FC<Props> = ({ orderId, view }) => {
  const [summary, setSummary] = useState<FinancialSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setUnavailable(false);
    setSummary(null);
    const token = localStorage.getItem('kurali_auth_token');
    if (!token || !orderId) {
      setLoading(false);
      setUnavailable(true);
      return () => { active = false; };
    }
    const endpoint = view === 'buyer'
      ? `/buyers/orders/${encodeURIComponent(orderId)}/financial-summary`
      : `/sellers/me/orders/${encodeURIComponent(orderId)}/financial-summary`;
    fetch(API_BASE_URL + endpoint, {
      headers: { Accept: 'application/json', Authorization: 'Bearer ' + token },
      cache: 'no-store',
    }).then(async response => {
      if (!response.ok) throw new Error('Financial summary unavailable');
      return response.json();
    }).then(data => {
      if (active) setSummary(data as FinancialSummary);
    }).catch(() => {
      if (active) setUnavailable(true);
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [orderId, view]);

  if (loading) return <div role="status" className="rounded-xl border border-slate-200 bg-white p-3 text-xs text-slate-500">Loading order financial breakdown…</div>;
  if (unavailable || !summary) return <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs text-slate-500">A saved financial snapshot is not available for this order. Older orders may predate the financial snapshot feature.</div>;

  const taxConfigured = summary.taxStatus === 'CONFIGURED';
  const sellerCharges = summary.sellerCharges || [];

  return (
    <section aria-label="Order financial breakdown" className="w-full min-w-0 max-w-full overflow-hidden rounded-xl border border-slate-200 bg-white p-3 text-xs">
      <h3 className="font-extrabold text-slate-900">{view === 'buyer' ? 'Order price & tax breakdown' : 'Sales & KuraliUpdates charges'}</h3>
      <p className="mt-1 text-[11px] text-slate-500">Saved at order placement · Snapshot v{summary.snapshotVersion ?? '—'}</p>
      <div className="mt-3 space-y-2">
        <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">Product value</span><strong className="max-w-full text-right tabular-nums"> {money(summary.productSubtotal)}</strong></div>
        {Number(summary.billDiscount || 0) > 0 && <div className="flex justify-between gap-3 text-emerald-700"><span>Store discount</span><strong className="min-w-0 break-words text-right">−{money(summary.billDiscount)}</strong></div>}
        {Number(summary.couponDiscount || 0) > 0 && <div className="flex justify-between gap-3 text-emerald-700"><span>Coupon discount</span><strong className="min-w-0 break-words text-right">−{money(summary.couponDiscount)}</strong></div>}
        <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">Product GST</span><span className="text-right"><strong className="min-w-0 break-words text-right">{taxConfigured ? money(summary.productGst) : 'Not configured'}</strong><span className="block text-[10px] text-slate-500">Seller product supply</span></span></div>
        <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">Delivery fee</span><strong className="max-w-full text-right tabular-nums"> {money(summary.deliveryFee)}</strong></div>
        <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">Buyer platform fee</span><strong className="min-w-0 break-words text-right">{Number(summary.buyerPlatformFee || 0) === 0 && !taxConfigured ? '₹0.00 · Not configured' : money(summary.buyerPlatformFee)}</strong></div>
        <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">GST on buyer services</span><strong className="min-w-0 break-words text-right">{taxConfigured ? money(summary.buyerServiceGst) : 'Not configured'}</strong></div>
        <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3 border-t border-slate-200 pt-2 text-sm font-black text-slate-950"><span>{view === 'seller' ? 'Customer order total (incl. delivery)' : 'Buyer payable'}</span><strong className="max-w-full text-right tabular-nums"> {money(summary.buyerPayable)}</strong></div>
      </div>
      {view === 'seller' && (
        <div className="mt-3 border-t border-slate-200 pt-3">
          <h4 className="font-extrabold text-slate-900">Payable to KuraliUpdates</h4>
          <p className="mt-1 text-[10px] leading-relaxed text-slate-500">Customer product payments remain seller-direct. These are separate seller-side charges, not deductions from customer payments. Payment and settlement status is shown in Billing & prepaid.</p>
          <div className="mt-2 space-y-2">
            <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">Product sales after discounts (before product GST)</span><strong className="max-w-full text-right tabular-nums"> {money(summary.sellerProductSaleValue)}</strong></div>
            <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">Commission basis</span><strong className="min-w-0 break-words text-right">{summary.commissionBasisStatus === 'TAX_EXCLUSIVE' ? money(summary.commissionBasisAmount) : 'Pending approved tax basis'}</strong></div>
            <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">Commission rate captured</span><strong className="min-w-0 break-words text-right">{summary.commissionRate == null ? 'Not available' : String(summary.commissionRate) + '%'}</strong></div>
            {sellerCharges.length === 0 ? <p className="text-slate-500">No commission or seller platform-fee ledger entry has been posted for this order yet.</p> : sellerCharges.map((charge, index) => (
              <div key={charge.chargeId || index} className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">{charge.description || charge.chargeType.replaceAll('_', ' ')}</span><strong className="max-w-full text-right tabular-nums"> {money(charge.amount)}</strong></div>
            ))}
            <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">GST on KU commission</span><strong className="min-w-0 break-words text-right">Not configured</strong></div>
            <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">KU commission revenue excluding GST</span><strong className="min-w-0 break-words text-right">Pending approved tax basis</strong></div>
            <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3 border-t border-slate-200 pt-2"><span className="font-bold text-slate-700">Total charges posted to KuraliUpdates</span><strong className="max-w-full text-right tabular-nums"> {money(summary.sellerChargesTotal)}</strong></div>
            <div className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-start gap-3"><span className="min-w-0 break-words text-slate-600">Tax treatment</span><strong className="min-w-0 break-words text-right">{statusLabel(summary.commissionBasisStatus || summary.taxStatus)}</strong></div>
          </div>
        </div>
      )}
      {!taxConfigured && <p className="mt-3 rounded-lg bg-amber-50 p-2 text-[10px] leading-relaxed text-amber-900">GST rules are not configured and approved for this order snapshot. No GST rate has been assumed or added by this display.</p>}
    </section>
  );
};
