import React from 'react';
import { MapPin } from 'lucide-react';
import type { Order } from '../../../types';
import type { BuyerOrderGroupViewModel } from '../model/orderGroupViewModel';
import { formatINR } from '../../../shared/formatters/money';
import { Badge, Button } from '../../../shared/ui';

export const BuyerOrderGroupCard: React.FC<{
  group: BuyerOrderGroupViewModel;
  current?: boolean;
  cancellingOrderId: string | null;
  onTrack: (id: string) => void;
  onCancel: (order: Order) => void;
}> = ({group,current,cancellingOrderId,onTrack,onCancel}) => {
  const sourceOrder = group.sourceOrder;
  const hasCancelledSellerOrders = group.sellerOrders.some(item => ['cancelled', 'canceled'].includes(item.status.trim().toLowerCase()));
  const cancellableOrder = group.cancellationEligible
    ? group.sellerOrders.find(item => !['cancelled', 'canceled'].includes(item.status.trim().toLowerCase()))?.sourceOrder
    : undefined;
  return <article className="space-y-3 rounded-2xl border border-slate-200 p-4">
    <div className="flex flex-wrap items-start justify-between gap-3">
      <div><p className="text-sm font-black">{group.isMultiSeller ? 'Multi-store checkout' : group.sellerOrders[0]?.sellerName || 'Order'}</p><p className="mt-1 text-xs text-slate-500">#{group.id} · {sourceOrder.placedAt || 'Date unavailable'}</p></div>
      <Badge tone={group.status.toLowerCase() === 'cancelled' ? 'danger' : group.status.toLowerCase() === 'delivered' ? 'success' : 'warning'}>{group.status.replace(/_/g, ' ')}</Badge>
    </div>
    <div className="flex flex-wrap items-center justify-between gap-2 border-y border-slate-100 py-2 text-xs"><span className="text-slate-600">{group.itemCount} item(s) · {group.sellerOrders.length} seller order(s)</span><span className="text-right"><span className="block text-[10px] font-semibold uppercase tracking-wide text-slate-500">{hasCancelledSellerOrders ? 'Revised payable' : 'Payable total'}</span><strong className="text-sm tabular-nums text-slate-950">{formatINR(group.revisedPayableTotal)}</strong></span></div>
    {hasCancelledSellerOrders && <p className="rounded-lg bg-amber-50 px-3 py-2 text-[11px] leading-relaxed text-amber-900">Cancelled seller orders excluded from revised payable: {formatINR(group.cancelledOrderTotal)}. Original checkout total: {formatINR(group.originalTotalAmount)}. Stored order snapshots and delivery-fee allocations remain unchanged; this is not a refund calculation.</p>}
    <div className="space-y-2">{group.sellerOrders.map(item=><div key={item.orderId} className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-slate-50 px-3 py-2.5"><div className="min-w-0"><p className="truncate text-xs font-bold text-slate-800">{item.sellerName}</p><p className="mt-0.5 text-[10px] text-slate-500">Order #{item.orderId} · {item.itemCount} item(s) · {['cancelled', 'canceled'].includes(item.status.trim().toLowerCase()) ? `Excluded from payable ${formatINR(item.totalAmount)}` : `Payable ${formatINR(item.totalAmount)}`} · Payment {item.paymentStatus.replace(/_/g,' ')}</p></div><Badge tone={['cancelled', 'canceled'].includes(item.status.trim().toLowerCase()) ? 'danger' : item.status.toLowerCase() === 'delivered' ? 'success' : 'neutral'}>{item.status.replace(/_/g, ' ')}</Badge></div>)}</div>
    <div className="flex flex-wrap gap-2">{current&&<Button type="button" onClick={()=>onTrack(group.id)} className="min-h-11 gap-1.5 rounded-xl bg-slate-950 px-3 py-2 text-[11px] font-black text-white"><MapPin className="h-3.5 w-3.5"/>Track order</Button>}{cancellableOrder&&<Button type="button" variant="danger" onClick={()=>onCancel(cancellableOrder)} disabled={cancellingOrderId!==null} className="min-h-11 gap-1.5 rounded-xl border border-rose-200 bg-white px-3 py-2 text-[11px] font-black text-rose-700 hover:bg-rose-50">{cancellingOrderId===cancellableOrder.id?'Cancelling…':group.checkoutGroupId ? 'Cancel all eligible orders' : 'Cancel order'}</Button>}</div>
    {group.checkoutGroupId && !cancellableOrder && group.sellerOrders.some(item => item.status.toLowerCase() !== 'cancelled') && <p className="text-[11px] leading-relaxed text-slate-500">Checkout cancellation is unavailable because at least one remaining seller order has started fulfilment, has confirmed payment, or has a delivery assignment. Check the seller-order statuses above.</p>}
  </article>;
};
