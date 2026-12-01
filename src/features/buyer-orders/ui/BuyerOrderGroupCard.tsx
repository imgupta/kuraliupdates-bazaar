import React from 'react';
import { MapPin } from 'lucide-react';
import type { Order } from '../../../types';
import type { BuyerOrderGroupViewModel } from '../model/orderGroupViewModel';
import { formatINR } from '../../../shared/formatters/money';

export const BuyerOrderGroupCard: React.FC<{
  group: BuyerOrderGroupViewModel;
  current?: boolean;
  cancellingOrderId: string | null;
  onTrack: (id: string) => void;
  onCancel: (order: Order) => void;
}> = ({group,current,cancellingOrderId,onTrack,onCancel}) => {
  const sourceOrder = group.sourceOrder;
  const cancellable = ['placed','accepted_by_seller'].includes(group.status.toLowerCase())
    && group.sellerOrders.every(item => ['placed','accepted_by_seller'].includes(item.status.toLowerCase()))
    && group.sellerOrders.every(item => !['paid','payment_confirmed'].includes(item.paymentStatus.toLowerCase()));
  return <article className="space-y-3 rounded-2xl border border-slate-200 p-4">
    <div className="flex flex-wrap items-start justify-between gap-3">
      <div><p className="text-sm font-black">{group.isMultiSeller ? 'Multi-store checkout' : group.sellerOrders[0]?.sellerName || 'Order'}</p><p className="mt-1 text-xs text-slate-500">#{group.id} · {sourceOrder.placedAt || 'Date unavailable'}</p></div>
      <span className="rounded-full bg-amber-100 px-2.5 py-1 text-[10px] font-black uppercase text-amber-900">{group.status.replace(/_/g,' ')}</span>
    </div>
    <div className="flex flex-wrap items-center justify-between gap-2 border-y border-slate-100 py-2 text-xs"><span className="text-slate-600">{group.itemCount} item(s) · {group.sellerOrders.length} seller order(s)</span><strong className="text-sm tabular-nums text-slate-950">{formatINR(group.totalAmount)}</strong></div>
    <div className="space-y-2">{group.sellerOrders.map(item=><div key={item.orderId} className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-slate-50 px-3 py-2.5"><div className="min-w-0"><p className="truncate text-xs font-bold text-slate-800">{item.sellerName}</p><p className="mt-0.5 text-[10px] text-slate-500">Order #{item.orderId} · {item.itemCount} item(s) · Payment {item.paymentStatus.replace(/_/g,' ')}</p></div><span className="rounded-full bg-white px-2 py-1 text-[10px] font-bold text-slate-700">{item.status.replace(/_/g,' ')}</span></div>)}</div>
    <div className="flex flex-wrap gap-2">{current&&<button type="button" onClick={()=>onTrack(group.id)} className="inline-flex min-h-11 items-center gap-1.5 rounded-xl bg-slate-950 px-3 py-2 text-[11px] font-black text-white"><MapPin className="h-3.5 w-3.5"/>Track order</button>}{cancellable&&<button type="button" onClick={()=>onCancel(sourceOrder)} disabled={cancellingOrderId!==null} className="inline-flex min-h-11 items-center gap-1.5 rounded-xl border border-rose-200 bg-white px-3 py-2 text-[11px] font-black text-rose-700 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-60">{cancellingOrderId===sourceOrder.id?'Cancelling…':'Cancel checkout'}</button>}</div>
  </article>;
};
