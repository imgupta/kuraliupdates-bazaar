import { Button } from '../../shared/ui';
import React from 'react';
import type { Product } from '../../types';
import type { SellerWorkspaceTab } from './SellerWorkspaceNavigation';

type SellerOrder = {
  orderId?: string | number;
  status?: string;
  buyerName?: string;
};

type Props = {
  ordersUnavailable?: boolean;
  preparing: SellerOrder[];
  awaitingAcceptance: SellerOrder[];
  awaitingPickup: SellerOrder[];
  inventoryUnavailable?: boolean;
  inventoryBusy?: boolean;
  onStockFilter?: (filter: 'LOW' | 'OUT') => void;
  lowStockProducts: Product[];
  outOfStockProducts: Product[];
  onNavigate: (tab: SellerWorkspaceTab) => void;
  onEditProduct: (product: Product) => void;
  onFilterOrders: (status: 'ALL' | 'PLACED' | 'ACCEPTED_BY_SELLER' | 'READY_FOR_PICKUP', search?: string) => void;
};

const AttentionCard: React.FC<{
  label: string;
  count: number;
  detail: string;
  tone: 'blue' | 'amber' | 'rose' | 'slate';
  onClick: () => void;
}> = ({ label, count, detail, tone, onClick }) => {
  const tones = {
    blue: 'border-blue-200 bg-blue-50 text-blue-950',
    amber: 'border-amber-200 bg-amber-50 text-amber-950',
    rose: 'border-rose-200 bg-rose-50 text-rose-950',
    slate: 'border-slate-200 bg-white text-slate-950',
  };
  return (
    <button
      type="button"
      onClick={onClick}
      className={['grid min-w-0 min-h-16 grid-cols-[minmax(0,1fr)_auto] items-center gap-x-1 rounded-2xl border p-2.5 text-left shadow-sm motion-safe:transition motion-safe:hover:-translate-y-0.5 hover:shadow-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600', tones[tone]].join(' ')}
    >
      <span className="break-words text-xs font-bold">{label}</span>
      <strong className="row-span-2 text-xl font-black tabular-nums">{count}</strong>
      <span className="text-xs leading-snug break-words">{detail}</span>
    </button>
  );
};

export const SellerOverviewWorkspace: React.FC<Props> = ({
  ordersUnavailable, preparing, awaitingAcceptance, awaitingPickup, lowStockProducts, outOfStockProducts,
  onNavigate, onEditProduct, onFilterOrders, inventoryUnavailable, inventoryBusy, onStockFilter,
}) => {
  const needsAttention = awaitingAcceptance.length + preparing.length + awaitingPickup.length
    + lowStockProducts.length + outOfStockProducts.length;
  const actionOrders = [...awaitingAcceptance, ...preparing].slice(0, 5);
  const inventoryAttention = [...outOfStockProducts, ...lowStockProducts].slice(0, 5);

  return (
    <section className="space-y-4" aria-labelledby="seller-home-title">
      <div className="flex flex-wrap items-end justify-between gap-2">
        <div>
          <h1 id="seller-home-title" className="text-lg font-black text-slate-950">Your store today</h1>
          <p className="mt-1 text-xs text-slate-500">The work that needs your attention, in one place.</p>
        </div>
        <span className="rounded-full bg-slate-100 px-3 py-1 text-[11px] font-bold text-slate-700">
          {ordersUnavailable ? 'Orders unavailable' : inventoryUnavailable ? 'Inventory unavailable' : needsAttention === 0 ? 'All caught up' : needsAttention + ' items need attention'}
        </span>
      </div>

      <div className="grid grid-cols-2 gap-2 lg:grid-cols-5">
        {!ordersUnavailable && <>
        <div className="col-span-2 grid lg:col-span-1">
          <AttentionCard label="Needs acceptance" count={awaitingAcceptance.length} detail="Review new orders" tone="blue" onClick={() => onFilterOrders('PLACED')} />
        </div>
        <AttentionCard label="Preparing" count={preparing.length} detail="Mark ready" tone="amber" onClick={() => onFilterOrders('ACCEPTED_BY_SELLER')} />
        <AttentionCard label="Ready for pickup" count={awaitingPickup.length} detail="View handoffs" tone="slate" onClick={() => onFilterOrders('READY_FOR_PICKUP')} />
        </>}
        {inventoryUnavailable ? (
          <Button type="button" variant="secondary" className="col-span-2" onClick={() => onNavigate('inventory')}>Check inventory</Button>
        ) : <>
          <AttentionCard label="Low stock" count={lowStockProducts.length} detail="Check stock" tone="slate" onClick={() => onStockFilter ? onStockFilter('LOW') : onNavigate('inventory')} />
          <AttentionCard label="Out of stock" count={outOfStockProducts.length} detail="Restock" tone="rose" onClick={() => onStockFilter ? onStockFilter('OUT') : onNavigate('inventory')} />
        </>}
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        {!ordersUnavailable && <section className="min-w-0 overflow-hidden rounded-2xl border border-slate-200 bg-white p-4" aria-labelledby="seller-order-queue-title">
          <div className="flex min-w-0 flex-wrap items-center justify-between gap-2">
            <div className="min-w-0">
              <h2 id="seller-order-queue-title" className="text-sm font-extrabold">Action queue</h2>
            </div>
            <Button type="button" variant="quiet" onClick={() => onFilterOrders('ALL')}>All orders</Button>
          </div>
          {actionOrders.map(order => (
            <div key={order.orderId} className="mt-3 flex items-center justify-between gap-3 border-t border-slate-100 pt-3">
              <div className="min-w-0">
                <p className="truncate text-xs font-extrabold">Order #{order.orderId}</p>
                <p className="mt-1 break-words text-xs text-slate-600">{order.buyerName || 'Buyer'} · {String(order.status).toUpperCase() === 'PLACED' ? 'Needs acceptance' : 'Preparing'}</p>
              </div>
              <Button type="button" aria-label={`Review order ${order.orderId}`}
                onClick={() => onFilterOrders('ALL', String(order.orderId ?? ''))}>Review</Button>
            </div>
          ))}
          {actionOrders.length === 0 && <p className="mt-4 rounded-xl bg-slate-50 p-4 text-xs text-slate-500">No orders need action right now.</p>}
        </section>}

        <section className="min-w-0 overflow-hidden rounded-2xl border border-slate-200 bg-white p-4" aria-labelledby="seller-inventory-attention-title">
          <h2 id="seller-inventory-attention-title" className="text-sm font-extrabold">Inventory attention</h2>
          <p className="mt-1 text-xs text-slate-500">Products that may need replenishment.</p>
          {inventoryUnavailable ? <p role="status" className="mt-3 text-sm">Refresh inventory to check stock.</p> : inventoryAttention.map(product => (
            <div key={product.id} className="mt-3 flex min-w-0 items-center justify-between gap-2 border-t border-slate-100 pt-3">
              <div className="min-w-0 flex-1">
                <p className="truncate text-xs font-bold" title={product.title}>{product.title}</p>
                <p className="text-[11px] text-slate-500">Stock: {product.stock} {product.unit}</p>
              </div>
              <button type="button" aria-label={`Update ${product.title}`} disabled={inventoryBusy} onClick={() => onEditProduct(product)} className="min-h-11 rounded-lg border px-3 py-2 text-[11px] font-bold focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">Update</button>
            </div>
          ))}
          {!inventoryUnavailable && inventoryAttention.length === 0 && <p className="mt-4 rounded-xl bg-emerald-50 p-4 text-xs text-emerald-800">No low-stock products detected.</p>}
        </section>
      </div>

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <button type="button" onClick={() => onNavigate('inventory')} className="rounded-xl border bg-white p-4 text-left text-xs font-bold focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">Manage products<span className="mt-1 block font-normal text-slate-500">Prices, descriptions and stock</span></button>
        <button type="button" onClick={() => onNavigate('returns')} className="rounded-xl border bg-white p-4 text-left text-xs font-bold focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">Returns & refunds<span className="mt-1 block font-normal text-slate-500">Physical pickup, seller receipt and original-mode refunds</span></button>
        <button type="button" onClick={() => onNavigate('complaints')} className="rounded-xl border bg-white p-4 text-left text-xs font-bold focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">Customer complaints<span className="mt-1 block font-normal text-slate-500">Review reported order issues and respond</span></button>
        <button type="button" onClick={() => onNavigate('payments')} className="rounded-xl border bg-white p-4 text-left text-xs font-bold focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">UPI & payment settings<span className="mt-1 block font-normal text-slate-500">Direct payment destination</span></button>
      </div>
    </section>
  );
};
