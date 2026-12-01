import React from 'react';
import { CheckCircle2, PackageCheck, ArrowRight } from 'lucide-react';
import type { Order } from '../../../types';
import { toBuyerOrderGroupViewModels } from '../model/orderGroupViewModel';
import { Badge, Button, Card, Money, PageHeader } from '../../../shared/ui';

type Props = {
  order: Order;
  onTrack: (orderId: string) => void;
  onContinue: () => void;
};

/** Buyer confirmation uses the same grouped checkout/suborder model as history and tracking. */
export const BuyerOrderConfirmation: React.FC<Props> = ({ order, onTrack, onContinue }) => {
  const sourceOrders = Array.isArray(order.checkoutGroupOrders) && order.checkoutGroupOrders.length > 0
    ? order.checkoutGroupOrders
    : [order];
  const groups = toBuyerOrderGroupViewModels(sourceOrders);
  const sellerOrders = groups.flatMap(group => group.sellerOrders);
  if (sellerOrders.length === 0) return null;
  const totalAmount = groups.reduce((sum, group) => sum + group.totalAmount, 0);
  const itemCount = groups.reduce((sum, group) => sum + group.itemCount, 0);
  const checkoutReference = order.checkoutGroupId || groups[0]?.checkoutGroupId || order.id;
  const trackingId = groups[0]?.id || order.id;

  return (
    <main className="min-h-[calc(100dvh-1rem)] bg-slate-50 px-3 py-6 pb-28 sm:px-5" aria-labelledby="buyer-order-confirmation-title">
      <div className="mx-auto max-w-2xl space-y-5">
        <Card className="border-emerald-200 bg-emerald-50/70 text-center">
          <CheckCircle2 aria-hidden="true" className="mx-auto h-12 w-12 text-emerald-700" />
          <h1 id="buyer-order-confirmation-title" className="mt-3 text-xl font-black text-emerald-950">Order placed successfully</h1>
          <p className="mt-2 text-sm text-emerald-900">Your checkout is confirmed. Each store will update its own order status as it prepares your items.</p>
          <p className="mt-3 text-xs font-bold text-emerald-800">Checkout reference · {checkoutReference}</p>
        </Card>

        <Card>
          <PageHeader eyebrow="Order summary" title={sellerOrders.length > 1 ? `One checkout · ${sellerOrders.length} stores` : 'Your order'} description="Seller orders are listed separately so you can follow each store's fulfilment progress." />
          <div className="mt-4 flex items-center justify-between gap-3 border-b border-slate-100 pb-3">
            <span className="text-xs font-semibold text-slate-600">{itemCount} item(s) · {sellerOrders.length} seller order(s)</span>
            <strong className="text-lg font-black tabular-nums text-slate-950"><Money value={totalAmount} /></strong>
          </div>
          <div className="divide-y divide-slate-100">
            {sellerOrders.map(sellerOrder => (
              <section key={sellerOrder.orderId} className="flex min-w-0 items-start justify-between gap-3 py-4">
                <div className="min-w-0">
                  <p className="break-words text-sm font-extrabold text-slate-900">{sellerOrder.sellerName}</p>
                  <p className="mt-1 text-[11px] text-slate-500">Seller order #{sellerOrder.orderId} · {sellerOrder.itemCount} item(s)</p>
                  <p className="mt-1 text-[11px] text-slate-500">{sellerOrder.fulfilmentMode.replaceAll('_', ' ')} · Payment {sellerOrder.paymentStatus.replaceAll('_', ' ')}</p>
                  <div className="mt-2"><Badge tone={sellerOrder.status.toLowerCase() === 'cancelled' ? 'danger' : sellerOrder.status.toLowerCase() === 'delivered' ? 'success' : 'info'}>{sellerOrder.status.replaceAll('_', ' ')}</Badge></div>
                </div>
                <strong className="shrink-0 text-sm font-black tabular-nums text-slate-900"><Money value={sellerOrder.totalAmount} /></strong>
              </section>
            ))}
          </div>
          <div className="mt-3 flex flex-col gap-2 sm:flex-row">
            <Button type="button" onClick={() => onTrack(trackingId)} className="min-h-12 flex-1">
              <PackageCheck className="h-4 w-4" /> Track order <ArrowRight className="h-4 w-4" />
            </Button>
            <Button type="button" variant="secondary" onClick={onContinue} className="min-h-12 flex-1">Continue shopping</Button>
          </div>
        </Card>
      </div>
    </main>
  );
};
