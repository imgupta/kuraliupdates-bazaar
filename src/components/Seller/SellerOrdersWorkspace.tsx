import { isSubmissionRevision, type SellerPaymentRecord as SellerPayment } from './SellerPaymentContext';
import { Button } from '../../shared/ui';
import React, { useEffect, useState } from 'react';
import { ShoppingBag } from 'lucide-react';
import { SellerActionButton as ActionButton } from './SellerActionButton';
import { API_BASE_URL } from '../../services/http/apiConfig';
import { OrderFinancialBreakdown } from '../shared/OrderFinancialBreakdown';
import { formatCurrency, formatDateTime } from '../../shared/formatters';
import { toSellerOrderViewModel } from '../../features/buyer-orders';

type SellerOrder = {
  orderId: string | number;
  status?: string;
  buyerName?: string;
  deliveryAddress?: string;
  paymentMethod?: string;
  placedAt?: string;
  totalAmount?: number | string;
  paymentStatus?: string;
  fulfilmentMode?: string;
  deliveryAgentId?: string;
  combinedDeliveryBatchId?: string;
  items?: Array<{ itemId?: string; productId?: string; title?: string; quantity?: number; unitPrice?: number | string; totalPrice?: number | string }>;
};

type Props = {
  incomingOrders: SellerOrder[];
  completedOrders: SellerOrder[];
  filteredOrders: SellerOrder[];
  sellerPayments: SellerPayment[] | null;
  orderSearch: string;
  orderStatusFilter: string;
  canAdvanceOrders: boolean;
  orderActionBusy: string | null;
  paymentActionBusy: string | null;
  onSearchChange: (value: string) => void;
  onStatusChange: (value: string) => void;
  onAdvanceOrder: (order: SellerOrder) => void;
  onDecidePayment: (payment: SellerPayment, confirm: boolean) => void;
  orderAdjustments: any[];
  adjustmentActionBusy: string | null;
  onMarkUnavailable: (order: SellerOrder, items: Array<{ itemId: string; unavailableQuantity: number }>, reason: string) => Promise<boolean>;
  onRevealRefund: (batchId: string) => Promise<any>;
  onStartRefund: (batchId: string, destinationVersion: string) => void;
  onCompleteRefund: (batchId: string, reference: string) => void;
  onFailRefund: (batchId: string, reason: string) => void;
};

const money = (value: unknown) => formatCurrency(value);
const dateLabel = (value?: string) => formatDateTime(value);

export const SellerOrdersWorkspace: React.FC<Props> = ({
  incomingOrders, completedOrders, filteredOrders, sellerPayments,
  orderSearch, orderStatusFilter, canAdvanceOrders, orderActionBusy, paymentActionBusy,
  onSearchChange, onStatusChange, onAdvanceOrder, onDecidePayment,
  orderAdjustments, adjustmentActionBusy, onMarkUnavailable, onRevealRefund, onStartRefund, onCompleteRefund, onFailRefund,
}) => {
  const [unavailableQuantities, setUnavailableQuantities] = useState<Record<string, Record<string,string>>>({});
  const [unavailableReasons, setUnavailableReasons] = useState<Record<string,string>>({});
  const [refundReferences, setRefundReferences] = useState<Record<string,string>>({});
  const [refundFailureReasons, setRefundFailureReasons] = useState<Record<string,string>>({});
  const [confirmedNoTransfer, setConfirmedNoTransfer] = useState<Record<string,boolean>>({});
  const [revealedDestinations, setRevealedDestinations] = useState<Record<string,any>>({});
  const [revealingBatchId, setRevealingBatchId] = useState<string | null>(null);
  const [orderCharges,setOrderCharges]=useState<Record<string,any[]>>({});
  useEffect(()=>{let cancelled=false;const token='';
    fetch(API_BASE_URL+'/sellers/me/billing',{headers:{},cache:'no-store'})
      .then(async response=>{if(!response.ok)throw new Error('Billing unavailable');return response.json();})
      .then(data=>{if(cancelled)return;const grouped:Record<string,any[]>={};(data.orderCharges||[]).forEach((charge:any)=>{const key=String(charge.ORDER_ID);(grouped[key] ||= []).push(charge);});setOrderCharges(grouped);})
      .catch(()=>{if(!cancelled)setOrderCharges({});});
    return()=>{cancelled=true;};
  },[]);
  useEffect(() => {
    setRevealedDestinations(current => Object.fromEntries(Object.entries(current).filter(([batchId, details]) => {
      const latest = orderAdjustments.find(adjustment => adjustment.batchId === batchId);
      return latest && ['REFUND_READY','REFUND_PENDING'].includes(latest.status)
        && String((details as any).destinationVersion) === String(latest.destinationVersion);
    })));
  }, [orderAdjustments]);
  const revealDestination = async (batchId: string) => {
    if (revealingBatchId) return;
    setRevealingBatchId(batchId);
    try { const details = await onRevealRefund(batchId); setRevealedDestinations(current => ({...current,[batchId]:details})); }
    finally { setRevealingBatchId(null); }
  };
  const filtering = Boolean(orderSearch.trim()) || orderStatusFilter !== 'ALL';
  const searchInput = React.useRef<HTMLInputElement>(null);
  const active = filteredOrders.filter(order =>
    !['DELIVERED', 'COMPLETED', 'CANCELLED'].includes(String(order.status || '').toUpperCase()),
  ).slice().sort((a, b) => {
    const priority = (status?: string) => ({ ACCEPTED_BY_SELLER: 0, PLACED: 1, READY_FOR_PICKUP: 2 }[String(status || '').toUpperCase()] ?? 3);
    return priority(a.status) - priority(b.status) || new Date(b.placedAt || 0).getTime() - new Date(a.placedAt || 0).getTime();
  });
  const completed = filteredOrders.filter(order =>
    ['DELIVERED', 'COMPLETED'].includes(String(order.status || '').toUpperCase()),
  );
  const cancelled = filteredOrders.filter(order => String(order.status || '').toUpperCase() === 'CANCELLED');

  return (
    <div className="space-y-5" aria-labelledby="seller-orders-title">
      <header className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 id="seller-orders-title" className="text-lg font-black text-slate-950">Orders</h1>
          <p className="mt-1 text-xs text-slate-500">Review new orders, prepare accepted orders and check completed deliveries.</p>
        </div>
        <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-bold text-slate-700">{incomingOrders.length} active · {completedOrders.length} completed</span>
      </header>

      <section className="grid gap-2 rounded-2xl border border-slate-200 bg-white p-3 sm:grid-cols-[minmax(0,1fr)_220px]">
        <label className="min-w-0">
          <span className="mb-1 block text-[11px] font-bold text-slate-600">Search orders</span>
          <input
            ref={searchInput}
            type="search"
            value={orderSearch}
            onChange={event => onSearchChange(event.target.value)}
            placeholder="Search order ID, buyer or address"
            className="min-h-11 w-full rounded-xl border border-slate-300 px-3 text-base sm:text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
          />
        </label>
        <label>
          <span className="mb-1 block text-[11px] font-bold text-slate-600">Filter by status</span>
          <select value={orderStatusFilter} onChange={event => onStatusChange(event.target.value)} className="min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-base sm:text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">
            <option value="ALL">All statuses</option>
            <option value="PLACED">Needs acceptance</option>
            <option value="ACCEPTED_BY_SELLER">Accepted · preparing</option>
            <option value="READY_FOR_PICKUP">Ready for pickup</option>
            <option value="DELIVERED">Delivered</option>
            <option value="COMPLETED">Completed</option>
            <option value="CANCELLED">Cancelled</option>
          </select>
        </label>
        <div className="flex min-h-11 flex-wrap items-center justify-between gap-1 sm:col-span-2">
          <span role="status" aria-atomic="true" className="text-sm font-semibold text-slate-700">
            {filtering && !filteredOrders.length ? 'No orders match these filters.' :
              `${filteredOrders.length} ${filteredOrders.length === 1 ? 'order' : 'orders'}${filtering ? ' found' : ' total'}`}
          </span>
          {filtering && <Button type="button" variant="secondary" onClick={() => {
            onSearchChange('');
            onStatusChange('ALL');
            searchInput.current?.focus();
          }}>Clear filters</Button>}
        </div>
      </section>

      {(!filtering || active.length > 0) && <section className="space-y-3">
        <h2 className="text-sm font-extrabold text-slate-800">Active orders ({active.length})</h2>
        {active.length === 0 ? (
          <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center">
            <ShoppingBag aria-hidden="true" className="mx-auto mb-3 h-10 w-10 text-slate-300" />
            <p className="text-sm font-bold">No pending orders. New orders will appear here.</p>
          </div>
        ) : active.map(order => {
          const status = String(order.status || '').toUpperCase();
          const next = status === 'PLACED' ? 'Accept Order'
            : status === 'ACCEPTED_BY_SELLER' ? 'Mark Ready for Pickup'
            : status === 'PICKED_UP' ? 'Cancel after rider pickup' : null;
          const payment = sellerPayments?.find(item => String(item.orderId) === String(order.orderId));
          const orderView = toSellerOrderViewModel({
            id: order.orderId,
            sellerName: 'Your store',
            status,
            paymentStatus: payment?.paymentStatus || order.paymentStatus,
            fulfilmentMode: order.fulfilmentMode,
            items: order.items,
            totalAmount: order.totalAmount,
            deliveryAgentId: order.deliveryAgentId,
            combinedDeliveryBatchId: order.combinedDeliveryBatchId,
          });
          return (
            <article key={order.orderId} className="min-w-0 space-y-4 overflow-hidden rounded-2xl border border-slate-200 bg-white p-3 sm:p-4">
              <header className="flex min-w-0 flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="break-all font-mono text-xs font-bold text-blue-700">#{order.orderId}</span>
                    <span className="rounded-full bg-slate-100 px-2 py-1 text-[10px] font-bold uppercase">{orderView.status.replaceAll('_', ' ')}</span>
                  </div>
                  <p className="mt-2 break-words text-sm font-bold text-slate-900">{order.buyerName || 'Buyer'}</p>
                  <p className="mt-1 break-words text-xs text-slate-600">{order.deliveryAddress || 'Delivery address unavailable'}</p>
                  <p className="mt-1 text-[11px] text-slate-500">{orderView.itemCount} item(s) · {orderView.fulfilmentMode.replaceAll('_', ' ')} · {order.paymentMethod || 'Payment method unavailable'} · {dateLabel(order.placedAt)}</p>
                </div>
                <div className="flex min-w-0 flex-col gap-2 sm:items-end">
                  <span className="text-lg font-black tabular-nums">{money(orderView.totalAmount)}</span>
                  {next && <ActionButton type="button" onClick={() => onAdvanceOrder(order)} pending={orderActionBusy === String(order.orderId)} disabled={!canAdvanceOrders || !!orderActionBusy} pendingLabel="Updating order…" className="min-h-10 w-full rounded-xl bg-blue-700 px-4 py-2 text-xs font-bold text-white sm:w-auto">{next}</ActionButton>}
                </div>
              </header>

              <section className="min-w-0 rounded-xl border border-slate-200 p-3" aria-label="Order products and quantities">
                <h3 className="text-xs font-extrabold text-slate-900">Products & quantities</h3>
                {(order.items || []).length === 0 ? (
                  <p className="mt-2 text-xs text-slate-500">Product details are not available in this order response. Refresh or contact support before changing fulfilment.</p>
                ) : (
                  <div className="mt-2 divide-y divide-slate-100">
                    {(order.items || []).map((item, index) => (
                      <div key={item.itemId || item.productId || index} className="grid min-w-0 gap-2 py-2 text-xs sm:grid-cols-[minmax(0,1fr)_auto] sm:items-center">
                        <div className="min-w-0">
                          <p className="break-words font-semibold text-slate-800">{item.title || item.productId || 'Product'}</p>
                          <p className="mt-1 text-slate-600">Ordered {item.quantity ?? '—'} · {money(item.totalPrice ?? Number(item.unitPrice || 0) * Number(item.quantity || 0))}</p>
                        </div>
                        {status === 'ACCEPTED_BY_SELLER' && item.itemId && (
                          <label className="flex items-center justify-between gap-2 text-slate-700 sm:justify-end">
                            <span>Unavailable quantity</span>
                            <input aria-label={`Unavailable quantity for ${item.title || item.productId || 'product'}`} type="number" min="0" max={Number(item.quantity || 0)} step="1" value={unavailableQuantities[String(order.orderId)]?.[item.itemId] ?? '0'} onChange={event => setUnavailableQuantities(current => ({...current,[String(order.orderId)]:{...(current[String(order.orderId)]||{}),[item.itemId!]:event.target.value}}))} className="min-h-9 w-20 rounded-lg border border-slate-300 bg-white px-2 text-sm" />
                          </label>
                        )}
                      </div>
                    ))}
                  </div>
                )}
                <div className="mt-2 flex justify-between gap-3 border-t border-slate-200 pt-3 text-xs font-extrabold">
                  <span>Current seller-order total</span><span className="tabular-nums">{money(orderView.totalAmount)}</span>
                </div>
              </section>

              <section className="min-w-0 rounded-xl border border-indigo-100 bg-indigo-50/60 p-3" aria-label="KuraliUpdates seller charges">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h3 className="text-xs font-extrabold text-slate-900">KuraliUpdates seller charges</h3>
                  <strong className="text-xs tabular-nums">{money((orderCharges[String(order.orderId)] || []).reduce((sum:number, charge:any) => sum + Number(charge.AMOUNT || 0), 0))}</strong>
                </div>
                {(orderCharges[String(order.orderId)] || []).length === 0 ? (
                  <p className="mt-1 text-[11px] leading-relaxed text-slate-600">No seller charge has been accrued for this order yet. Commission and configured platform fees are recorded after eligible delivery and payment completion.</p>
                ) : (orderCharges[String(order.orderId)] || []).map((charge:any) => (
                  <div key={charge.LEDGER_ID} className="mt-2 flex min-w-0 flex-wrap items-start justify-between gap-2 border-t border-indigo-100 pt-2 text-xs">
                    <div className="min-w-0"><p className="break-words font-bold">{String(charge.ENTRY_TYPE || '').replaceAll('_', ' ')}</p><p className="mt-1 break-words text-[11px] text-slate-600">{charge.DESCRIPTION} · Basis {money(charge.BASIS_AMOUNT)}{charge.RATE != null ? ' · Rate ' + charge.RATE + '%' : ''}</p></div>
                    <strong className="tabular-nums">{money(charge.AMOUNT)}</strong>
                  </div>
                ))}
                <p className="mt-2 text-[10px] leading-relaxed text-slate-500">Customer delivery fees and buyer-paid amounts are not seller charges.</p>
              </section>

              <section className="min-w-0" aria-label="Order financial breakdown">
                <OrderFinancialBreakdown orderId={String(order.orderId)} view="seller" />
              </section>

              {payment ? (
                <section className="min-w-0 space-y-2 rounded-xl border border-amber-200 bg-amber-50/70 p-3" aria-label="Seller-direct UPI payment acceptance">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h3 className="text-xs font-extrabold text-slate-900">Payment confirmation</h3>
                    <span className="rounded-full bg-white px-2 py-1 text-[10px] font-bold text-slate-700">{String(payment.paymentStatus || 'UNKNOWN').replaceAll('_', ' ')}</span>
                  </div>
                  <p className="break-words text-xs text-slate-700">Seller-direct UPI · Amount: <strong>{money(payment.expectedAmount)}</strong> · UTR: <strong>{payment.utrReference || 'Not submitted'}</strong></p>
                  {payment.paymentStatus === 'AWAITING_SELLER_CONFIRMATION' && !isSubmissionRevision(payment.submissionRevision) ? (
                    <p role="status">Payment review unavailable. Refresh before deciding.</p>
                  ) : payment.paymentStatus === 'AWAITING_SELLER_CONFIRMATION' ? (
                    <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                      <ActionButton type="button" disabled={!!paymentActionBusy} pending={paymentActionBusy === payment.paymentId} pendingLabel="Updating payment…" onClick={() => onDecidePayment(payment, true)} className="min-h-11 rounded-lg bg-emerald-700 px-3 py-2 text-xs font-bold text-white">Confirm payment received</ActionButton>
                      <ActionButton type="button" disabled={!!paymentActionBusy} onClick={() => onDecidePayment(payment, false)} className="min-h-11 rounded-lg border border-rose-200 bg-white px-3 py-2 text-xs font-bold text-rose-700">Reject UTR reference</ActionButton>
                    </div>
                  ) : (
                    <p className="text-[11px] text-slate-600">{payment.paymentStatus === 'PAYMENT_CONFIRMED' ? 'Payment has been confirmed by the seller.' : 'No seller confirmation action is currently required.'}</p>
                  )}
                </section>
              ) : String(order.paymentMethod || '').toUpperCase().includes('COD') ? (
                <section className="min-w-0 rounded-xl border border-emerald-200 bg-emerald-50 p-3" aria-label="Cash on delivery payment">
                  <h3 className="text-xs font-extrabold text-emerald-900">Payment collection · Cash on delivery</h3>
                  <p className="mt-1 text-xs leading-relaxed text-emerald-800">Collect {money(order.totalAmount)} directly from the customer at handover. No UPI reference is awaiting confirmation for this order.</p>
                </section>
              ) : (
                <section className="min-w-0 rounded-xl border border-slate-200 bg-slate-50 p-3" aria-label="Payment status">
                  <h3 className="text-xs font-extrabold text-slate-800">Payment status</h3>
                  <p className="mt-1 text-xs text-slate-600">{order.paymentMethod || 'Payment method not available'} · {sellerPayments === null ? 'Payment status unavailable. Refresh before deciding.' : 'No seller payment confirmation is currently awaiting action.'}</p>
                </section>
              )}

              {status === 'ACCEPTED_BY_SELLER' && (order.items || []).length > 0 && (
                <section className="min-w-0 space-y-2 rounded-xl border border-amber-200 bg-amber-50 p-3" aria-label="Report unavailable products">
                  <h3 className="text-xs font-extrabold text-amber-950">Report unavailable products</h3>
                  <p className="text-[11px] leading-relaxed text-amber-900">Enter unavailable quantities for one or more products. Buyer approval is not required. The server recalculates the payable/refund amount. This does not change catalogue stock; update Products separately if physical stock is also incorrect.</p>
                  <label className="block text-xs font-semibold text-slate-700">Reason
                    <input value={unavailableReasons[String(order.orderId)] || ''} onChange={event => setUnavailableReasons(current => ({...current,[String(order.orderId)]:event.target.value}))} maxLength={500} className="mt-1 min-h-10 w-full rounded-lg border bg-white px-3" placeholder="e.g. Stock not available" />
                  </label>
                  <button type="button" disabled={adjustmentActionBusy === String(order.orderId) || !(order.items || []).some(item => Number(unavailableQuantities[String(order.orderId)]?.[item.itemId || ''] || 0) > 0) || !(unavailableReasons[String(order.orderId)] || '').trim()} onClick={async () => { const saved = await onMarkUnavailable(order,(order.items || []).filter(item => item.itemId && Number(unavailableQuantities[String(order.orderId)]?.[item.itemId] || 0) > 0).map(item => ({itemId:item.itemId!,unavailableQuantity:Number(unavailableQuantities[String(order.orderId)]?.[item.itemId!] || 0)})),unavailableReasons[String(order.orderId)] || ''); if (saved) { setUnavailableQuantities(current => ({...current,[String(order.orderId)]:{}})); setUnavailableReasons(current => ({...current,[String(order.orderId)]:''})); } }} className="min-h-10 w-full rounded-lg bg-amber-800 px-3 py-2 text-xs font-bold text-white disabled:opacity-50">{adjustmentActionBusy === String(order.orderId) ? 'Saving unavailable items…' : 'Confirm unavailable items'}</button>
                </section>
              )}
            </article>
          );
        })}
      </section>}

      {orderAdjustments.length > 0 && <section className="space-y-3 border-t border-slate-200 pt-4">
        <div><h2 className="text-sm font-extrabold text-slate-800">Item availability & refunds ({orderAdjustments.length})</h2><p className="mt-1 text-xs text-slate-500">This queue stays visible even if an order was cancelled because every item was unavailable.</p></div>
        {orderAdjustments.map(adjustment => {
                const destination = revealedDestinations[adjustment.batchId] || {};
                return <article key={adjustment.batchId} className="space-y-2 rounded-xl border border-violet-200 bg-violet-50/60 p-3" aria-label="Unavailable item refund status">
                  <div className="flex flex-wrap items-center justify-between gap-2"><span className="text-xs font-extrabold text-slate-900">Order #{adjustment.orderId} · unavailable items · {adjustment.batchId}</span><span className="rounded-full bg-white px-2 py-1 text-[10px] font-bold">{String(adjustment.status).replaceAll('_',' ')}</span></div>
                  <p className="text-xs text-slate-700">Adjusted payable: <strong>{money(adjustment.adjustedTotalAmount)}</strong> · Refund amount: <strong>{money(adjustment.refundAmount)}</strong></p>
                  <p className="text-[11px] text-slate-600">Unavailable item value: {money(adjustment.itemValueRemoved)} · Delivery fee/final balance removed: {money(adjustment.deliveryFeeRefund)}</p>
                  {(adjustment.items || []).map((line:any) => <p key={line.itemId} className="text-[11px] text-slate-600">{line.title || line.productId || `Item ${line.itemId}`} · unavailable qty {line.unavailableQuantity}</p>)}
                  {adjustment.status === 'REFUND_DETAILS_REQUIRED' && <p className="text-xs text-amber-800">Waiting for the buyer to provide UPI, GPay or bank details. Buyer approval is not required; this is only a refund-destination request.</p>}
                  {adjustment.status === 'REFUND_READY' && <div className="space-y-2"><p className="text-xs font-bold text-slate-800">Refund destination · {adjustment.destinationType}</p><p className="break-all text-xs text-slate-700">{adjustment.destinationMasked || 'Buyer destination received'}</p>{Object.keys(destination).length === 0 ? <button type="button" disabled={!!revealingBatchId} onClick={() => void revealDestination(adjustment.batchId)} className="min-h-10 w-full rounded-lg border border-violet-300 bg-white px-3 py-2 text-xs font-bold text-violet-800 disabled:opacity-50">{revealingBatchId === adjustment.batchId ? 'Opening securely…' : 'View refund destination'}</button> : <div className="rounded-lg border border-violet-200 bg-white p-3 text-xs text-slate-800"><p className="font-bold">{destination.type || adjustment.destinationType}</p><p className="mt-1 break-all">{destination.upiId || destination.mobileNumber || (destination.accountNumber ? `A/C ${destination.accountNumber} · ${destination.ifsc} · ${destination.accountHolderName}` : 'Destination details unavailable')}</p></div>}<p className="text-[11px] text-amber-800">Send the refund outside KuraliUpdates. Verify the recipient and amount in your bank/UPI app before proceeding.</p><button type="button" disabled={!!adjustmentActionBusy || Object.keys(destination).length === 0} onClick={() => onStartRefund(adjustment.batchId, destination.destinationVersion)} className="min-h-10 w-full rounded-lg bg-violet-800 px-3 py-2 text-xs font-bold text-white disabled:opacity-50">{adjustmentActionBusy === adjustment.batchId ? 'Updating…' : 'I am starting the external refund'}</button></div>}
                  {adjustment.status === 'REFUND_PENDING' && <div className="space-y-2"><p className="text-xs text-amber-800">Execute the transfer externally. Record the actual transaction reference only after the bank/UPI app confirms success.</p><p className="text-xs text-slate-700">{destination.upiId || destination.mobileNumber || (destination.accountNumber ? `A/C ${destination.accountNumber} · ${destination.ifsc} · ${destination.accountHolderName}` : adjustment.destinationMasked || 'Refund destination')}</p>{Object.keys(destination).length === 0 && <button type="button" disabled={!!revealingBatchId} onClick={() => void revealDestination(adjustment.batchId)} className="min-h-9 rounded-lg border px-3 text-xs font-bold">View refund destination</button>}<label className="block text-xs font-semibold">Transaction reference<input value={refundReferences[adjustment.batchId] || ''} onChange={event => setRefundReferences(current => ({...current,[adjustment.batchId]:event.target.value}))} maxLength={150} className="mt-1 min-h-10 w-full rounded-lg border bg-white px-3"/></label><button type="button" disabled={!!adjustmentActionBusy || (refundReferences[adjustment.batchId] || '').trim().length < 6} onClick={() => onCompleteRefund(adjustment.batchId,refundReferences[adjustment.batchId] || '')} className="min-h-10 w-full rounded-lg bg-emerald-700 px-3 py-2 text-xs font-bold text-white disabled:opacity-50">Record refund completed</button><label className="flex items-start gap-2 text-[11px] text-slate-700"><input type="checkbox" checked={confirmedNoTransfer[adjustment.batchId] || false} onChange={event => setConfirmedNoTransfer(current => ({...current,[adjustment.batchId]:event.target.checked}))}/>I have checked with the bank/UPI app and confirm no transfer completed.</label><label className="block text-xs">Failure reason<input value={refundFailureReasons[adjustment.batchId] || ''} onChange={event => setRefundFailureReasons(current => ({...current,[adjustment.batchId]:event.target.value}))} maxLength={500} className="mt-1 min-h-10 w-full rounded-lg border bg-white px-3"/></label><button type="button" disabled={!!adjustmentActionBusy || !confirmedNoTransfer[adjustment.batchId] || !(refundFailureReasons[adjustment.batchId] || '').trim()} onClick={() => onFailRefund(adjustment.batchId,refundFailureReasons[adjustment.batchId] || '')} className="min-h-10 w-full rounded-lg border border-rose-300 bg-white px-3 py-2 text-xs font-bold text-rose-700 disabled:opacity-50">Mark transfer failed (only if no money was sent)</button></div>}
                  {adjustment.status === 'REFUND_REPORTED' && <p className="text-xs text-emerald-800">Seller reported refund completion · Reference {adjustment.refundReference}. This is not independently verified by KuraliUpdates.</p>}
                  {adjustment.status === 'NO_REFUND_REQUIRED' && <p className="text-xs text-emerald-800">No refund is due. The payable amount has been adjusted.</p>}
                </article>;
              })}
      </section>}

      {(!filtering || completed.length > 0) && <section className="space-y-3 border-t border-slate-200 pt-4">
        <h2 className="text-sm font-extrabold text-slate-800">Completed orders ({completed.length})</h2>
        {completed.length === 0 ? <p className="rounded-2xl border border-slate-200 bg-white p-6 text-center text-sm text-slate-500">Completed orders will appear here.</p> : completed.map(order => (
          <article key={order.orderId} className="flex min-w-0 flex-col justify-between gap-3 overflow-hidden rounded-2xl border border-slate-200 bg-white p-4 md:flex-row md:items-center">
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <span className="font-mono text-xs font-bold text-emerald-700">#{order.orderId}</span>
                <span className="rounded-full bg-emerald-50 px-2 py-0.5 text-[10px] font-bold uppercase text-emerald-700">{String(order.status || '').replaceAll('_', ' ')}</span>
              </div>
              <p className="mt-2 break-words text-xs font-bold">{order.buyerName || 'Buyer'} · {order.deliveryAddress || 'Delivery address unavailable'}</p>
              <p className="mt-1 text-[11px] text-slate-500">{order.paymentMethod || 'Payment method unavailable'} · {dateLabel(order.placedAt)}</p>
            </div>
            <span className="whitespace-nowrap text-sm font-black tabular-nums">{money(order.totalAmount)}</span>
          </article>
        ))}
      </section>}

      {cancelled.length > 0 && (
        <section className="space-y-3 border-t border-slate-200 pt-4">
          <h2 className="text-sm font-extrabold text-slate-800">Cancelled orders ({cancelled.length})</h2>
          {cancelled.map(order => (
            <article key={order.orderId} className="min-w-0 space-y-3 overflow-hidden rounded-2xl border border-slate-200 bg-slate-50 p-4">
              <div className="min-w-0">
                <div className="flex items-center gap-2"><span className="font-mono text-xs font-bold text-slate-600">#{order.orderId}</span><span className="rounded-full bg-white px-2 py-0.5 text-[10px] font-bold uppercase text-slate-600">Cancelled</span></div>
                <p className="mt-2 break-words text-xs font-bold">{order.buyerName || 'Buyer'} · {order.deliveryAddress || 'Delivery address unavailable'}</p>
                <p className="mt-1 text-[11px] text-slate-500">{dateLabel(order.placedAt)}</p>
              </div>
              <div className="flex items-center justify-between gap-3"><span className="text-sm font-black tabular-nums">{money(order.totalAmount)}</span></div>
              <OrderFinancialBreakdown orderId={String(order.orderId)} view="seller" />
            </article>
          ))}
        </section>
      )}
    </div>
  );
};
