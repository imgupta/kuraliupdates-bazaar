import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft, Bike, Clock, CheckCircle2, ShieldCheck, Phone, Package,
  Store, MapPin, ChevronDown, Headset, Sparkles,
} from 'lucide-react';
import { useApp } from '../../../context/AppContext';
import { buyerApi } from '../../../services/domains/buyerApi';
import { API_BASE_URL } from '../../../services/http/apiConfig';
import { LiveOrderMap } from '../../../components/shared/LiveOrderMap';
import { BuyerSellerPaymentPanel } from './BuyerSellerPaymentPanel';
import { BuyerOrderIssuePanel } from './BuyerOrderIssuePanel';
import { BuyerReturnPanel } from './BuyerReturnPanel';
import { BuyerOrderAdjustmentPanel } from './BuyerOrderAdjustmentPanel';
import { OrderFinancialBreakdown } from '../../../components/shared/OrderFinancialBreakdown';
import { toBuyerOrderGroupViewModels } from '../model/orderGroupViewModel';
import { Badge, Button, EmptyState, IconButton, PageHeader } from '../../../shared/ui';

interface OrderTrackingPageProps {
  orderId: string;
  onClose: () => void;
  onSwitchOrder: (orderId: string) => void;
}

const STEPS = [
  { key: 'placed', label: 'Order placed', detail: 'We have received your order.' },
  { key: 'accepted_by_seller', label: 'Confirmed by store', detail: 'The store is preparing your items.' },
  { key: 'ready_for_pickup', label: 'Packed and ready', detail: 'Your order is ready for pickup.' },
  { key: 'assigned_to_delivery', label: 'Delivery partner assigned', detail: 'Your delivery partner is heading to the store.' },
  { key: 'picked_up', label: 'Picked up', detail: 'Your order has been collected.' },
  { key: 'out_for_delivery', label: 'On the way', detail: 'Your order is on its way to you.' },
  { key: 'delivered', label: 'Delivered', detail: 'Your order has been delivered.' },
] as const;

const statusCopy: Record<string, { title: string; message: string }> = {
  placed: { title: 'Order placed successfully', message: 'We have sent your order to the store.' },
  accepted_by_seller: { title: 'The store is preparing your order', message: 'We will update you as soon as it is ready.' },
  ready_for_pickup: { title: 'Your order is packed', message: 'Your order is ready for the delivery partner.' },
  assigned_to_delivery: { title: 'Delivery partner assigned', message: 'Your delivery partner is heading to the store.' },
  picked_up: { title: 'Your order has been picked up', message: 'Your delivery partner is on the way.' },
  out_for_delivery: { title: 'Your order is on the way', message: 'You will receive your order shortly.' },
  delivered: { title: 'Order delivered', message: 'We hope you enjoy your order.' },
  cancelled: { title: 'Order cancelled', message: 'This order has been cancelled.' },
};

const safeSponsorUrl = (value?: string) => {
  if (!value) return null;
  try {
    const url = new URL(value);
    return url.protocol === 'https:' || url.protocol === 'http:' ? url.toString() : null;
  } catch {
    return null;
  }
};

export const OrderTrackingPage: React.FC<OrderTrackingPageProps> = ({ orderId, onClose, onSwitchOrder }) => {
  const { orders, user, products, addToCart, syncWithBackend, showToast } = useApp();
  const order = orders.find(o => o.id === orderId || (o.fulfilmentMode !== 'STORE_PICKUP' && o.checkoutGroupId === orderId));
  const [trackingSnapshot, setTrackingSnapshot] = useState<any>(null);
  const [pickupOtp, setPickupOtp] = useState('');
  const [pickupSubmitting, setPickupSubmitting] = useState(false);
  useEffect(() => { setPickupOtp(''); }, [orderId]);
  const [detailsOpen, setDetailsOpen] = useState(false);
  const trackingOrderId = order?.trackingOrderId || orderId;
  const orderItems = Array.isArray(order?.items) ? order.items : [];
  const orderGroup = useMemo(() => {
    if (!order) return null;
    const sourceOrders = Array.isArray(order.checkoutGroupOrders) && order.checkoutGroupOrders.length > 0
      ? order.checkoutGroupOrders
      : [order];
    return toBuyerOrderGroupViewModels(sourceOrders)[0] || null;
  }, [order]);
  const hasCancelledSellerOrders = Boolean(orderGroup?.sellerOrders.some(item => ['cancelled', 'canceled'].includes(item.status.trim().toLowerCase())));
  const activeOrders = useMemo(() => {
    const email = user.email?.trim().toLowerCase();
    const phone = user.phone?.replace(/\D/g, '');
    const terminalStatuses = new Set(['delivered', 'completed', 'cancelled', 'canceled', 'rejected', 'failed', 'refunded', 'returned', 'closed']);
    const seen = new Set<string>();
    return orders
      .filter(candidate => {
        const emailMatches = Boolean(email && candidate.buyerEmail?.trim().toLowerCase() === email);
        const candidatePhone = candidate.buyerPhone?.replace(/\D/g, '');
        const phoneMatches = Boolean(phone && candidatePhone && candidatePhone.slice(-10) === phone.slice(-10));
        const status = String(candidate.status || 'placed').trim().replace(/[\s-]+/g, '_').toLowerCase();
        const groupKey = candidate.checkoutGroupId && candidate.fulfilmentMode !== 'STORE_PICKUP' ? candidate.checkoutGroupId : candidate.id;
        if (!(emailMatches || phoneMatches) || terminalStatuses.has(status) || seen.has(groupKey)) return false;
        seen.add(groupKey);
        return true;
      })
      .sort((a, b) => new Date(b.placedAt).getTime() - new Date(a.placedAt).getTime());
  }, [orders, user.email, user.phone]);
  const carouselRef = useRef<HTMLDivElement>(null);
  const selectedOrderIndex = activeOrders.findIndex(candidate => candidate.id === orderId || (candidate.fulfilmentMode !== 'STORE_PICKUP' && candidate.checkoutGroupId === orderId));
  const switchTrackedOrder = (nextOrderId: string) => {
    if (nextOrderId === orderId || (order?.fulfilmentMode !== 'STORE_PICKUP' && nextOrderId === order?.checkoutGroupId)) return;
    // Never let a previous order's rider/GPS snapshot flash under the newly selected order.
    setTrackingSnapshot(null);
    setPickupOtp('');
    setDetailsOpen(false);
    onSwitchOrder(nextOrderId);
  };
  const handleOrderCarouselScroll = (event: React.UIEvent<HTMLDivElement>) => {
    const container = event.currentTarget;
    const firstCard = container.querySelector<HTMLElement>('[data-order-carousel-card="true"]');
    if (!firstCard) return;
    const cardStep = firstCard.getBoundingClientRect().width + 12;
    const index = Math.max(0, Math.min(activeOrders.length - 1, Math.round(container.scrollLeft / cardStep)));
    const nextOrder = activeOrders[index];
    if (nextOrder) {
      const nextId = nextOrder.fulfilmentMode !== 'STORE_PICKUP' && nextOrder.checkoutGroupId ? nextOrder.checkoutGroupId : nextOrder.id;
      if (nextId !== orderId) switchTrackedOrder(nextId);
    }
  };
  const scrollToOrder = (index: number) => {
    const container = carouselRef.current;
    const card = container?.querySelectorAll<HTMLElement>('[data-order-carousel-card="true"]')[index];
    if (container && card) container.scrollTo({ left: card.offsetLeft - container.offsetLeft, behavior: 'smooth' });
  };
  // The tracking endpoint is the authoritative live status. AppContext can lag
  // behind seller actions, so prefer its refreshed status over the cached order.
  const orderStatus = String(trackingSnapshot?.status || order?.status || 'placed').toLowerCase();
  const isStorePickup = order?.fulfilmentMode === 'STORE_PICKUP';
  const isDelivered = orderStatus === 'delivered';
  const isCancelled = orderStatus === 'cancelled';
  const isDeliveryOtpStage = ['picked_up', 'out_for_delivery'].includes(orderStatus);
  const riderName = trackingSnapshot?.agentName || order?.deliveryAgentName;
  const riderPhone = trackingSnapshot?.agentPhone || order?.deliveryAgentPhone;
  const riderVehicle = [trackingSnapshot?.agentVehicleType || order?.deliveryAgentVehicle, trackingSnapshot?.agentVehicleNumber].filter(Boolean).join(' · ') || order?.deliveryAgentVehicle;
  const hasRider = Boolean(riderName || riderPhone || trackingSnapshot?.agentId);
  const showMap = !isStorePickup && ['assigned_to_delivery', 'picked_up', 'out_for_delivery'].includes(orderStatus);
  const currentStepIndex = STEPS.findIndex(step => step.key === orderStatus);
  const copy = statusCopy[orderStatus] || { title: 'Order status update', message: 'We will keep you updated as your order progresses.' };

  useEffect(() => {
    if (!order || ['delivered', 'cancelled'].includes(orderStatus)) return;
    let active = true;
    let timer: number | undefined;
    const refresh = async () => {
      try {
        const snapshot = await buyerApi.getLiveTracking(trackingOrderId);
        if (active && snapshot) setTrackingSnapshot(snapshot);
      } catch {
        // A temporary tracking refresh failure must not interrupt the order screen.
      } finally {
        // Schedule after the request finishes so slow responses never overlap.
        if (active) timer = window.setTimeout(() => { void refresh(); }, 15000);
      }
    };
    void refresh();
    return () => {
      active = false;
      if (timer !== undefined) window.clearTimeout(timer);
    };
  }, [order, trackingOrderId, orderStatus]);

  const confirmPickup = async () => {
    if (!/^\d{4}$/.test(pickupOtp) || pickupSubmitting) return;
    setPickupSubmitting(true);
    try {
      const token = localStorage.getItem('kurali_auth_token');
      const response = await fetch(`${API_BASE_URL}/buyers/orders/${encodeURIComponent(trackingOrderId)}/confirm-pickup`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
        body: JSON.stringify({ otp: pickupOtp }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Pickup confirmation failed');
      showToast('Store pickup confirmed successfully.', 'success');
      setPickupOtp('');
      await syncWithBackend();
    } catch (error: any) {
      showToast(error?.message || 'Unable to confirm pickup.', 'error');
    } finally {
      setPickupSubmitting(false);
    }
  };

  const sponsor = useMemo(() => {
    const title = String(import.meta.env.VITE_TRACKING_SPONSOR_TITLE || '').trim();
    const description = String(import.meta.env.VITE_TRACKING_SPONSOR_DESCRIPTION || '').trim();
    const image = String(import.meta.env.VITE_TRACKING_SPONSOR_IMAGE || '').trim();
    const url = safeSponsorUrl(String(import.meta.env.VITE_TRACKING_SPONSOR_URL || '').trim());
    return title && description ? { title, description, image, url } : null;
  }, []);

  if (!order) return (
    <main className="min-h-screen bg-slate-50 px-3 py-4 sm:px-6 sm:py-6" aria-label="Order tracking">
      <div className="mx-auto w-full max-w-3xl"><EmptyState title="Order details are still loading" description={`We couldn't find order #${orderId} in the current order list. Refresh your orders and try again.`} action={<Button type="button" onClick={onClose}>Back to orders</Button>} /></div>
    </main>
  );

  const buyAgain = () => {
    let added = 0;
    let unavailable = 0;
    for (const item of orderItems) {
      const orderedProduct = item?.product || item || {};
      const productId = orderedProduct?.id || (item as any)?.productId;
      const currentProduct = products.find(product => product.id === productId);
      if (!currentProduct || currentProduct.stock <= 0 || currentProduct.isAvailable === false) {
        unavailable += 1;
        continue;
      }
      const quantity = Math.max(1, Number(item?.quantity) || 1);
      addToCart(currentProduct, Math.min(quantity, currentProduct.stock));
      added += 1;
    }
    showToast(added > 0
      ? `${added} item(s) added using current prices. ${unavailable ? `${unavailable} unavailable item(s) were skipped.` : ''}`
      : 'None of the items from this order are currently available.', added > 0 ? 'success' : 'info');
  };

  const etaText = trackingSnapshot?.estimatedDeliveryAt || trackingSnapshot?.estimatedDeliveryTime || trackingSnapshot?.eta;
  const otp = isDeliveryOtpStage && !isDelivered && typeof trackingSnapshot?.deliveryOtp === 'string' && /^\d{4}$/.test(trackingSnapshot.deliveryOtp)
    ? trackingSnapshot.deliveryOtp
    : null;

  return (
    <main className="min-h-screen bg-slate-50 px-3 py-4 sm:px-6 sm:py-6" aria-label="Order tracking">
      <section className="mx-auto flex min-h-[calc(100dvh-3rem)] w-full max-w-6xl flex-col overflow-hidden rounded-3xl border border-slate-200 bg-slate-50 shadow-sm">
        <header className="sticky top-0 z-20 flex shrink-0 items-center justify-between border-b border-slate-200 bg-white px-4 py-3 sm:px-6">
          <div className="flex min-w-0 items-center gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-amber-50 text-amber-700">
              <Store className="h-5 w-5" />
            </div>
            <div className="min-w-0">
              <p className="text-sm font-black tracking-tight text-slate-900">KuraliUpdates <span className="font-semibold text-slate-400">· Order tracking</span></p>
              <p className="truncate text-[11px] text-slate-500">Order #{order.id}</p>
            </div>
          </div>
          <IconButton type="button" onClick={onClose} label="Back to orders" className="shrink-0"><ArrowLeft className="h-5 w-5" /></IconButton>
        </header>

        <div className="grid min-h-0 flex-1 grid-cols-1 content-start gap-4 overflow-y-auto overscroll-contain p-3 sm:gap-5 sm:p-6 lg:grid-cols-12">
          <section className="rounded-2xl border border-emerald-100 bg-white p-4 shadow-sm sm:p-5 lg:col-span-8">
            <div className="flex items-start justify-between gap-3">
              <div className="min-w-0 flex-1"><PageHeader eyebrow="Current order status" title={copy.title} description={copy.message} /></div>
              <Badge tone={isCancelled ? 'danger' : isDelivered ? 'success' : 'warning'} className="shrink-0 uppercase">{orderStatus.replace(/_/g, ' ')}</Badge>
            </div>
            <div className="mt-4 flex items-center gap-3 rounded-xl bg-slate-50 px-3 py-3">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-white text-emerald-700 shadow-sm">
                {isDelivered ? <CheckCircle2 className="h-5 w-5" /> : <Clock className="h-5 w-5" />}
              </div>
              <div className="min-w-0">
                <p className="text-[10px] font-bold uppercase tracking-wider text-slate-400">Delivery estimate</p>
                <p className="text-sm font-extrabold text-slate-900">
                  {isDelivered ? 'Delivered' : etaText ? String(etaText) : isCancelled ? 'Not applicable' : orderStatus === 'placed' || orderStatus === 'accepted_by_seller' || orderStatus === 'ready_for_pickup' ? 'We’ll show an ETA once a delivery partner is assigned' : 'Your delivery is being coordinated'}
                </p>
              </div>
            </div>
          </section>

          {String(order.paymentMethod || '').toUpperCase() === 'UPI' && (
            <div className="lg:col-span-4">
              <BuyerSellerPaymentPanel orderId={trackingOrderId} checkoutGroupId={order.checkoutGroupId} />
            </div>
          )}
          <section className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm lg:col-span-8">
            <div className="mb-3 flex items-center justify-between">
              <h2 className="text-xs font-black uppercase tracking-wider text-slate-800">Order progress</h2>
              <span className="text-[10px] font-semibold text-slate-400">{currentStepIndex >= 0 ? `Step ${currentStepIndex + 1} of ${STEPS.length}` : 'Status update'}</span>
            </div>
            <ol className="space-y-3">
              {STEPS.map((step, index) => {
                const complete = !isCancelled && currentStepIndex >= index;
                const active = !isCancelled && currentStepIndex === index;
                return (
                  <li key={step.key} className="flex items-start gap-3">
                    <span className={`mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-full ${complete ? 'bg-emerald-600 text-white' : 'bg-slate-100 text-slate-400'}`}>
                      {complete ? <CheckCircle2 className="h-4 w-4" /> : <span className="text-[10px] font-bold">{index + 1}</span>}
                    </span>
                    <div className="min-w-0 flex-1">
                      <p className={`text-xs font-extrabold ${active ? 'text-emerald-800' : complete ? 'text-slate-800' : 'text-slate-400'}`}>{step.label}</p>
                      {active && <p className="mt-0.5 text-[11px] text-slate-500">{step.detail}</p>}
                    </div>
                    {active && <span className="rounded-full bg-emerald-50 px-2 py-1 text-[9px] font-extrabold uppercase text-emerald-700">Current</span>}
                  </li>
                );
              })}
            </ol>
            {Array.isArray(order.statusUpdates) && order.statusUpdates.length > 0 && (
              <div className="mt-4 border-t border-slate-100 pt-3">
                <p className="mb-2 text-[10px] font-bold uppercase tracking-wider text-slate-400">Recent updates</p>
                {order.statusUpdates.slice(-3).reverse().map((update: any, index: number) => (
                  <div key={`${update.status || 'update'}-${index}`} className="flex items-start justify-between gap-3 py-1.5 text-[11px]">
                    <span className="font-semibold capitalize text-slate-700">{String(update.status || 'Update').replace(/_/g, ' ')}{update.note ? ` · ${update.note}` : ''}</span>
                    <span className="shrink-0 text-slate-400">{update.timestamp || ''}</span>
                  </div>
                ))}
              </div>
            )}
          </section>

          {showMap && (
            <section className="space-y-2 lg:col-span-8">
              <div className="flex items-center justify-between px-1">
                <h2 className="text-xs font-black uppercase tracking-wider text-slate-800">Delivery map</h2>
                <span className="inline-flex items-center gap-1 text-[10px] font-semibold text-emerald-700"><MapPin className="h-3 w-3" /> OpenStreetMap supported</span>
              </div>
              <LiveOrderMap orderId={order.id} fallbackBuyer={{ latitude: order.deliveryLatitude, longitude: order.deliveryLongitude }}
                sellerAddress={order.sellerLocality} destinationAddress={order.deliveryAddress} orderStatus={order.status} trackingSnapshot={trackingSnapshot} />
            </section>
          )}

          {!isStorePickup && hasRider && !isDelivered && (
            <section className="flex items-center justify-between gap-3 rounded-2xl border border-slate-200 bg-white p-3 shadow-sm lg:col-span-4">
              <div className="flex min-w-0 items-center gap-3">
                <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-emerald-50 text-emerald-700"><Bike className="h-5 w-5" /></div>
                <div className="min-w-0">
                  <p className="text-[10px] font-bold uppercase tracking-wider text-slate-400">Your delivery partner</p>
                  <p className="truncate text-sm font-extrabold text-slate-900">{riderName || 'Delivery partner assigned'}</p>
                  <p className="text-[11px] text-slate-500">{riderVehicle || 'Vehicle details unavailable'}</p>
                </div>
              </div>
              {riderPhone && <a href={`tel:${riderPhone}`} aria-label="Call delivery partner"
                className="flex shrink-0 items-center gap-1.5 rounded-xl bg-emerald-700 px-3 py-2.5 text-xs font-extrabold text-white hover:bg-emerald-800">
                <Phone className="h-4 w-4" /> Call
              </a>}
            </section>
          )}

          {isDeliveryOtpStage && otp && (
            <section className="rounded-2xl border border-amber-200 bg-amber-50 p-4 lg:col-span-4">
              <div className="flex items-center gap-2 text-xs font-extrabold text-amber-900"><ShieldCheck className="h-4 w-4" /> Delivery handover code</div>
              <p className="mt-1 text-[11px] leading-relaxed text-amber-800">Share this code with your delivery partner only when your order is being handed to you.</p>
              <div className="mt-3 inline-flex rounded-xl border border-amber-200 bg-white px-5 py-2.5 font-mono text-2xl font-black tracking-[0.3em] text-amber-800">{otp}</div>
            </section>
          )}

          {isStorePickup && orderStatus === 'ready_for_pickup' && (
            <section className="space-y-2 rounded-2xl border border-emerald-200 bg-emerald-50 p-4 lg:col-span-4">
              <p className="text-xs font-extrabold text-emerald-900">Collecting your order from the store?</p>
              <p className="text-[11px] text-emerald-800">Enter the collection code provided by the store to confirm pickup.</p>
              <div className="flex gap-2">
                <input aria-label="Store pickup OTP" inputMode="numeric" maxLength={4} value={pickupOtp}
                  onChange={event => setPickupOtp(event.target.value.replace(/\D/g, '').slice(0, 4))}
                  placeholder="4-digit code" className="min-w-0 flex-1 rounded-xl border border-emerald-200 bg-white px-3 py-2 text-sm font-mono tracking-widest" />
                <button type="button" onClick={confirmPickup} disabled={pickupOtp.length !== 4 || pickupSubmitting}
                  className="rounded-xl bg-emerald-700 px-3 py-2 text-xs font-bold text-white disabled:opacity-50">
                  {pickupSubmitting ? 'Confirming…' : 'Confirm pickup'}
                </button>
              </div>
            </section>
          )}

          {orderGroup && orderGroup.sellerOrders.length > 1 && (
            <section className="space-y-2 rounded-2xl border border-blue-100 bg-blue-50 p-3 lg:col-span-4" aria-label="Seller orders in this checkout">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="text-xs font-black uppercase tracking-wider text-blue-900">One checkout · {orderGroup.sellerOrders.length} stores</h2>
                <span className="text-right text-[10px] font-bold text-blue-700">{orderGroup.itemCount} active items · {hasCancelledSellerOrders ? 'Revised payable' : 'Payable total'} ₹{orderGroup.revisedPayableTotal.toFixed(2)}</span>
              </div>
              {hasCancelledSellerOrders && <p className="rounded-lg bg-amber-50 px-3 py-2 text-[11px] leading-relaxed text-amber-900">Cancelled seller orders excluded from revised payable: ₹{orderGroup.cancelledOrderTotal.toFixed(2)}. Original checkout total: ₹{orderGroup.originalTotalAmount.toFixed(2)}. Stored snapshots and delivery-fee allocations remain unchanged; this is not a refund calculation.</p>}
              {orderGroup.sellerOrders.map((sellerOrder, index) => (
                <div key={sellerOrder.orderId} className="flex min-w-0 items-start justify-between gap-2 rounded-xl bg-white/80 px-3 py-2">
                  <div className="min-w-0">
                    <p className="break-words text-xs font-bold text-slate-800">{sellerOrder.sellerName}</p>
                    <p className="mt-0.5 text-[11px] text-slate-500">Seller order #{sellerOrder.orderId} · {sellerOrder.itemCount} item(s) · {sellerOrder.fulfilmentMode.replace(/_/g, ' ')}</p>
                    <p className="mt-0.5 text-[10px] text-slate-500">Payment: {sellerOrder.paymentStatus.replace(/_/g, ' ')} · {['cancelled', 'canceled'].includes(sellerOrder.status.trim().toLowerCase()) ? `Excluded ₹${sellerOrder.totalAmount.toFixed(2)}` : `Payable ₹${sellerOrder.totalAmount.toFixed(2)}`}</p>
                  </div>
                  <span className="shrink-0 rounded-full bg-blue-50 px-2 py-1 text-[10px] font-bold capitalize text-blue-800">{sellerOrder.status.replace(/_/g, ' ')}</span>
                </div>
              ))}
            </section>
          )}

          {sponsor && (
            <aside className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm lg:col-span-4" aria-label="Sponsored local business">
              <div className="flex items-center justify-between px-3 pt-3"><span className="text-[9px] font-black uppercase tracking-[0.16em] text-slate-400">Sponsored</span><Sparkles className="h-3.5 w-3.5 text-amber-500" /></div>
              <div className="flex items-center gap-3 p-3 pt-2">
                {sponsor.image && <img src={sponsor.image} alt="" loading="lazy" className="h-14 w-14 shrink-0 rounded-xl object-cover" />}
                <div className="min-w-0 flex-1"><p className="text-sm font-extrabold text-slate-900">{sponsor.title}</p><p className="mt-0.5 text-xs leading-relaxed text-slate-600">{sponsor.description}</p></div>
                {sponsor.url && <a href={sponsor.url} target="_blank" rel="noopener noreferrer" className="shrink-0 rounded-xl bg-slate-900 px-3 py-2 text-[11px] font-bold text-white">View</a>}
              </div>
            </aside>
          )}

          <section className="min-w-0 w-full overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm lg:col-span-4">
            <button type="button" onClick={() => setDetailsOpen(open => !open)} aria-expanded={detailsOpen}
              className="flex w-full items-center justify-between gap-3 p-4 text-left">
              <span><span className="block text-xs font-black text-slate-900">Order details</span><span className="mt-0.5 block text-[11px] text-slate-500">{orderItems.length} checkout items · {hasCancelledSellerOrders ? 'Revised payable' : 'Payable total'} ₹{(orderGroup?.revisedPayableTotal ?? order.totalAmount).toFixed(2)}</span></span>
              <ChevronDown className={`h-4 w-4 text-slate-500 transition-transform ${detailsOpen ? 'rotate-180' : ''}`} />
            </button>
            {detailsOpen && <div className="space-y-3 border-t border-slate-100 px-4 pb-4 pt-2">
              <div className="divide-y divide-slate-100">
                {orderItems.map((item: any, index: number) => {
                  const product = item?.product || item || {};
                  const quantity = Math.max(1, Number(item?.quantity) || 1);
                  const title = product?.title || item?.title || item?.productName || 'Order item';
                  const unitPrice = Number(item?.negotiatedPrice) || Number(product?.sellerPrice) || Number(item?.unitPrice) || (Number(item?.totalPrice) > 0 ? Number(item.totalPrice) / quantity : 0);
                  return <div key={item?.productId || item?.id || index} className="flex items-center justify-between gap-3 py-2">
                    <div className="flex min-w-0 items-center gap-2"><Package className="h-4 w-4 shrink-0 text-slate-400" /><span className="truncate text-xs font-semibold text-slate-800">{title} <span className="text-slate-400">× {quantity}</span></span></div>
                    <span className="shrink-0 text-xs font-bold text-slate-900">₹{Math.round(unitPrice * quantity)}</span>
                  </div>;
                })}
              </div>
              <div className="space-y-1 border-t border-slate-100 pt-2 text-xs">
                {hasCancelledSellerOrders && <p className="pb-1 text-[10px] font-bold uppercase tracking-wide text-slate-500">Original checkout breakdown</p>}
                <div className="flex justify-between text-slate-600"><span>Subtotal</span><span>₹{order.subtotal}</span></div>
                {order.billDiscountAmount > 0 && <div className="flex justify-between text-emerald-700"><span>Store discount</span><span>-₹{order.billDiscountAmount}</span></div>}
                {order.couponDiscountAmount > 0 && <div className="flex justify-between text-emerald-700"><span>Coupon ({order.couponCode})</span><span>-₹{order.couponDiscountAmount}</span></div>}
                <div className="flex justify-between text-slate-600"><span>Delivery fee</span><span>{order.isFreeDelivery ? 'FREE' : `₹${order.deliveryFee}`}</span></div>
                <div className="flex justify-between border-t border-slate-200 pt-2 text-sm font-black text-slate-900"><span>Original checkout total · {order.paymentMethod}</span><span>₹{orderGroup?.originalTotalAmount ?? order.totalAmount}</span></div>
                {hasCancelledSellerOrders && <><div className="flex justify-between text-amber-800"><span>Cancelled seller orders excluded</span><span>-₹{orderGroup?.cancelledOrderTotal.toFixed(2)}</span></div><div className="flex justify-between border-t border-slate-200 pt-2 text-sm font-black text-emerald-800"><span>Revised payable</span><span>₹{orderGroup?.revisedPayableTotal.toFixed(2)}</span></div><p className="rounded-lg bg-amber-50 p-2 text-[10px] leading-relaxed text-amber-900">This revised payable is a display total from active seller-order snapshots, not a refund calculation or payment adjustment.</p></>}
              </div>
              {(orderGroup?.sellerOrders || []).filter(sellerOrder => !['cancelled', 'canceled'].includes(sellerOrder.status.trim().toLowerCase())).map(sellerOrder => <div key={sellerOrder.orderId} className="space-y-1"><p className="text-[10px] font-bold uppercase tracking-wide text-slate-500">Active seller order #{sellerOrder.orderId} · {sellerOrder.sellerName}</p><OrderFinancialBreakdown orderId={sellerOrder.orderId} view="buyer" /></div>)}
                <div className="rounded-xl bg-slate-50 p-3"><p className="flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-wider text-slate-400"><MapPin className="h-3 w-3" /> Delivery address</p><p className="mt-1 text-xs font-semibold leading-relaxed text-slate-700">{order.deliveryAddress || 'Address not available'}</p></div>
            </div>}
          </section>

          {(orderGroup?.sellerOrders || []).map(sellerOrder => <BuyerOrderAdjustmentPanel key={sellerOrder.orderId} orderId={sellerOrder.orderId} />)}

          {(orderGroup?.sellerOrders || []).filter(sellerOrder => ['delivered', 'completed'].includes(sellerOrder.status.toLowerCase())).map(sellerOrder => (
            <div key={sellerOrder.orderId} className="lg:col-span-8 space-y-2">
              <p className="px-1 text-xs font-extrabold text-slate-800">Returns · {sellerOrder.sellerName} · order #{sellerOrder.orderId}</p>
              <BuyerReturnPanel orderId={sellerOrder.orderId} items={sellerOrder.sourceOrder?.items || []} />
            </div>
          ))}



          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm lg:col-span-12" aria-label="Help and support">
            <div className="flex items-center gap-2">
              <Headset className="h-4 w-4 text-amber-700" />
              <div>
                <h2 className="text-sm font-black text-slate-900">Help &amp; Support</h2>
                <p className="mt-0.5 text-[11px] text-slate-500">Having a problem with this order? Tell us what happened and our support team will review it.</p>
              </div>
            </div>
            <BuyerOrderIssuePanel key={order.id} orderIds={order.checkoutGroupOrderIds?.length ? order.checkoutGroupOrderIds : [trackingOrderId]} />
          </section>

          {activeOrders.length > 1 && (
            <section className="space-y-2 lg:col-span-12" aria-label="Switch between active orders">
              <div className="flex items-center justify-between px-1">
                <div>
                  <h2 className="text-xs font-black uppercase tracking-wider text-slate-800">Your active orders</h2>
                  <p className="mt-0.5 text-[10px] text-slate-500">Swipe to switch tracking between orders</p>
                </div>
                <span className="text-[10px] font-bold text-slate-500">{activeOrders.length} active</span>
              </div>
              <div ref={carouselRef} onScroll={handleOrderCarouselScroll}
                className="flex snap-x snap-mandatory gap-3 overflow-x-auto overscroll-x-contain pb-2 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden"
                aria-label="Active order carousel">
                {activeOrders.map(candidate => {
                  const selected = candidate.id === orderId || (candidate.fulfilmentMode !== 'STORE_PICKUP' && candidate.checkoutGroupId === orderId);
                  const candidateStatus = String(candidate.status || 'placed').replace(/_/g, ' ').toLowerCase();
                  const eta = candidate.estimatedDeliveryTime || (candidate.estimatedDeliveryMins ? String(candidate.estimatedDeliveryMins) + ' min' : null);
                  return (
                    <button key={candidate.fulfilmentMode !== 'STORE_PICKUP' && candidate.checkoutGroupId ? candidate.checkoutGroupId : candidate.id} type="button" data-order-carousel-card="true"
                      aria-current={selected ? 'true' : undefined}
                      aria-label={'Track order ' + candidate.id + ', ' + candidateStatus}
                      onClick={() => switchTrackedOrder(candidate.fulfilmentMode !== 'STORE_PICKUP' && candidate.checkoutGroupId ? candidate.checkoutGroupId : candidate.id)}
                      className={'w-[78%] max-w-[17rem] shrink-0 snap-start rounded-2xl border p-3 text-left transition focus:outline-none focus:ring-2 focus:ring-emerald-500 sm:w-64 ' + (selected ? 'border-emerald-500 bg-emerald-50 shadow-sm' : 'border-slate-200 bg-white hover:border-slate-300')}>
                      <div className="flex items-center justify-between gap-2">
                        <span className="truncate text-xs font-black text-slate-900">Order #{candidate.id}</span>
                        <span className={'shrink-0 rounded-full px-2 py-1 text-[9px] font-extrabold capitalize ' + (selected ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-100 text-slate-600')}>{candidateStatus}</span>
                      </div>
                      <p className="mt-2 truncate text-[11px] font-semibold text-slate-700">{candidate.sellerName || 'KuraliUpdates order'}</p>
                      <div className="mt-2 flex items-center justify-between gap-2">
                        <span className="text-[10px] text-slate-500">{Array.isArray(candidate.items) ? candidate.items.length : 0} items · ₹{candidate.totalAmount}</span>
                        <span className="text-[10px] font-extrabold text-slate-800">{eta || 'View status'} <span aria-hidden="true">›</span></span>
                      </div>
                      {selected && <p className="mt-2 text-[9px] font-extrabold uppercase tracking-wider text-emerald-700">Currently tracking</p>}
                    </button>
                  );
                })}
              </div>
              <div className="flex items-center justify-center gap-2" aria-label="Choose active order">
                {activeOrders.map((candidate, index) => (
                  <button key={candidate.fulfilmentMode !== 'STORE_PICKUP' && candidate.checkoutGroupId ? candidate.checkoutGroupId : candidate.id} type="button"
                    onClick={() => scrollToOrder(index)}
                    aria-label={'Show order ' + (index + 1) + ' of ' + activeOrders.length}
                    aria-current={index === selectedOrderIndex ? 'true' : undefined}
                    className={'h-2 rounded-full transition-all focus:outline-none focus:ring-2 focus:ring-emerald-500 focus:ring-offset-2 ' + (index === selectedOrderIndex ? 'w-5 bg-emerald-600' : 'w-2 bg-slate-300 hover:bg-slate-400')} />
                ))}
              </div>
            </section>
          )}
        </div>

        <footer className="flex shrink-0 items-center justify-between gap-2 border-t border-slate-200 bg-white px-4 py-3 sm:px-6">
          <span className="min-w-0 truncate text-[10px] font-medium text-slate-500">Order #{order.id}</span>
          <div className="flex shrink-0 items-center gap-2">
            {isDelivered && <Button type="button" variant="secondary" onClick={buyAgain} className="border-amber-300 bg-amber-50 text-xs text-amber-900 hover:bg-amber-100">Buy again</Button>}
            <Button type="button" onClick={onClose} className="text-xs">Back to orders</Button>
          </div>
        </footer>
      </section>
    </main>
  );
};