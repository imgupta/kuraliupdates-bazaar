import React, { useCallback, useEffect, useState } from 'react';
import { buyerApi } from '../../../services/domains/buyerApi';
import type { BuyerRefundDestinationRequest } from '../../../services/apiTypes';
import { useApp } from '../../../context/AppContext';

type DestinationType = 'UPI' | 'GPAY' | 'BANK';

export const BuyerOrderAdjustmentPanel: React.FC<{ orderId: string }> = ({ orderId }) => {
  const { showToast } = useApp();
  const [cases, setCases] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState<string | null>(null);
  const [type, setType] = useState<DestinationType>('UPI');
  const [upiId, setUpiId] = useState('');
  const [mobileNumber, setMobileNumber] = useState('');
  const [accountHolderName, setAccountHolderName] = useState('');
  const [accountNumber, setAccountNumber] = useState('');
  const [ifsc, setIfsc] = useState('');

  const load = useCallback(async () => {
    try {
      setCases(await buyerApi.getOrderItemAdjustments(orderId));
    } catch (error: any) {
      console.warn('Unable to load buyer item adjustment status:', error?.message || 'request failed');
    } finally {
      setLoading(false);
    }
  }, [orderId]);

  useEffect(() => { void load(); }, [load]);

  useEffect(() => {
    let active = true;
    let timer: number | undefined;
    const poll = async () => {
      await load();
      if (active) timer = window.setTimeout(() => { void poll(); }, 15000);
    };
    timer = window.setTimeout(() => { void poll(); }, 15000);
    return () => {
      active = false;
      if (timer !== undefined) window.clearTimeout(timer);
    };
  }, [load]);

  const submit = async (batchId: string) => {
    if (busy) return;
    const payload: BuyerRefundDestinationRequest = type === 'UPI'
      ? { type: 'UPI', upiId: upiId.trim() }
      : type === 'GPAY'
        ? { type: 'GPAY', mobileNumber: mobileNumber.trim() }
        : {
            type: 'BANK',
            accountHolderName: accountHolderName.trim(),
            accountNumber: accountNumber.trim(),
            ifsc: ifsc.trim().toUpperCase(),
          };
    setBusy(batchId);
    try {
      await buyerApi.submitOrderRefundDestination(batchId, payload);
      await load();
      setUpiId(''); setMobileNumber(''); setAccountHolderName(''); setAccountNumber(''); setIfsc('');
      showToast('Refund details submitted securely to the seller.', 'success');
    } catch (error: any) {
      await load();
      showToast(error?.message || 'Unable to submit refund details.', 'error');
    } finally { setBusy(null); }
  };

  if (loading || cases.length === 0) return null;
  return <section className="space-y-3 rounded-2xl border border-violet-200 bg-white p-4 shadow-sm lg:col-span-12" aria-label="Unavailable items and refund updates">
    <div><h2 className="text-sm font-black text-slate-900">Unavailable items & refund updates</h2><p className="mt-1 text-xs text-slate-600">The seller may remove unavailable quantities without waiting for your approval. Any refund is sent directly by the seller; KuraliUpdates does not hold or transfer your money.</p></div>
    {cases.map((item:any) => <article key={item.batchId} className="space-y-3 rounded-xl border border-slate-200 p-3">
      <div className="flex flex-wrap items-center justify-between gap-2"><span className="font-mono text-xs font-bold text-slate-800">Order #{item.orderId}</span><span className="rounded-full bg-violet-50 px-2.5 py-1 text-[10px] font-extrabold text-violet-800">{String(item.status || '').replaceAll('_',' ')}</span></div>
      {(item.items || []).map((line:any) => <p key={line.itemId} className="text-xs text-slate-700">{line.title || line.productId || `Item ${line.itemId}`} · unavailable quantity {line.unavailableQuantity}</p>)}
      <div className="flex flex-wrap justify-between gap-2 border-t border-slate-100 pt-2 text-xs"><span>Updated payable</span><strong>₹{Number(item.adjustedTotalAmount || 0).toFixed(2)}</strong></div>
      {Number(item.itemValueRemoved || 0) > 0 && <div className="flex flex-wrap justify-between gap-2 text-xs"><span>Unavailable item value</span><strong>₹{Number(item.itemValueRemoved).toFixed(2)}</strong></div>}
      {item.buyerPlatformFeeRefund > 0 && <div className="flex flex-wrap justify-between gap-2 text-xs"><span>Buyer platform fee removed</span><strong>₹{Number(item.buyerPlatformFeeRefund).toFixed(2)}</strong></div>}
      {Number(item.deliveryFeeRefund || 0) > 0 && <div className="flex flex-wrap justify-between gap-2 text-xs"><span>Delivery fee removed</span><strong>₹{Number(item.deliveryFeeRefund).toFixed(2)}</strong></div>}
      {Number(item.refundAmount || 0) > 0 && <div className="flex flex-wrap justify-between gap-2 text-xs"><span>Refund due</span><strong>₹{Number(item.refundAmount).toFixed(2)}</strong></div>}
      {['REFUND_DETAILS_REQUIRED','REFUND_READY'].includes(item.status) && <div className="space-y-2 rounded-lg bg-amber-50 p-3">
        <p className="text-xs font-bold text-amber-950">{item.status === 'REFUND_READY' ? 'Review or update where the seller should send your refund' : 'Share where the seller should send your refund'}</p>
        <label className="block text-xs font-semibold">Refund method<select value={type} onChange={event=>setType(event.target.value as DestinationType)} className="mt-1 min-h-10 w-full rounded-lg border bg-white px-3"><option value="UPI">UPI ID</option><option value="GPAY">GPay-linked mobile number</option><option value="BANK">Bank account</option></select></label>
        {type === 'UPI' && <label className="block text-xs font-semibold">UPI ID<input value={upiId} onChange={event=>setUpiId(event.target.value)} autoComplete="off" maxLength={128} placeholder="name@bank" className="mt-1 min-h-10 w-full rounded-lg border bg-white px-3"/></label>}
        {type === 'GPAY' && <label className="block text-xs font-semibold">GPay-linked mobile number<input value={mobileNumber} onChange={event=>setMobileNumber(event.target.value.replace(/\D/g,'').slice(0,10))} inputMode="numeric" autoComplete="tel" maxLength={10} placeholder="10-digit mobile number" className="mt-1 min-h-10 w-full rounded-lg border bg-white px-3"/></label>}
        {type === 'BANK' && <div className="space-y-2"><label className="block text-xs font-semibold">Account holder name<input value={accountHolderName} onChange={event=>setAccountHolderName(event.target.value)} autoComplete="name" maxLength={150} className="mt-1 min-h-10 w-full rounded-lg border bg-white px-3"/></label><label className="block text-xs font-semibold">Account number<input value={accountNumber} onChange={event=>setAccountNumber(event.target.value.replace(/\D/g,'').slice(0,34))} inputMode="numeric" autoComplete="off" maxLength={34} className="mt-1 min-h-10 w-full rounded-lg border bg-white px-3"/></label><label className="block text-xs font-semibold">IFSC<input value={ifsc} onChange={event=>setIfsc(event.target.value.toUpperCase().slice(0,11))} autoComplete="off" maxLength={11} className="mt-1 min-h-10 w-full rounded-lg border bg-white px-3"/></label></div>}
        <p className="text-[11px] text-amber-900">Details are encrypted before storage and masked in your order history. Check the destination carefully; the seller sends the refund outside the platform.</p>
        <button type="button" disabled={!!busy || (type==='UPI' && !upiId.trim()) || (type==='GPAY' && mobileNumber.length!==10) || (type==='BANK' && (!accountHolderName.trim() || accountNumber.length<6 || ifsc.length!==11))} onClick={()=>void submit(item.batchId)} className="min-h-10 w-full rounded-lg bg-violet-800 px-3 py-2 text-xs font-bold text-white disabled:opacity-50">{busy===item.batchId?'Submitting…':'Submit refund details'}</button>
      </div>}
      {item.status === 'REFUND_READY' && <p className="rounded-lg bg-blue-50 p-3 text-xs text-blue-900">Refund details received ({item.destinationMasked || 'destination on file'}). You may update them until the seller starts the transfer.</p>}
      {item.status === 'REFUND_PENDING' && <p className="rounded-lg bg-amber-50 p-3 text-xs text-amber-900">The seller has started the external refund process. The transaction reference will appear here when recorded.</p>}
      {item.status === 'REFUND_REPORTED' && <p className="rounded-lg bg-emerald-50 p-3 text-xs text-emerald-900">The seller reports that the refund was sent. Reference: {item.refundReference}. This is seller-reported and is not independently verified by KuraliUpdates.</p>}
      {item.status === 'NO_REFUND_REQUIRED' && <p className="rounded-lg bg-emerald-50 p-3 text-xs text-emerald-900">No refund was required because payment had not been collected. The amount payable has been adjusted.</p>}
    </article>)}
  </section>;
};
