import React from 'react';
import { Store, PlusCircle, RefreshCw } from 'lucide-react';
import { SellerActionButton } from './SellerActionButton';

type Props = {
  storeName: string; status: string; ownerName: string; locality: string;
  isApproved: boolean; storeOpen: boolean; productCount: number | null; inventoryBusy?: boolean; orderCount: number | '—';
  rating: number | string; sellerId?: string | number | null; refreshing: boolean;
  alertsEnabled: boolean; desktopAlertsEnabled: boolean;
  onRefresh: () => void; onAddInventory: () => void; onManageStore: () => void; onEnableAlerts: () => void;
};

export const SellerPortalHeader: React.FC<Props> = ({
  storeName, status, ownerName, locality, isApproved, storeOpen, productCount, inventoryBusy, orderCount,
  rating, sellerId, refreshing, alertsEnabled, desktopAlertsEnabled, onRefresh, onAddInventory,
  onManageStore, onEnableAlerts,
}) => (
  <header className="rounded-3xl bg-gradient-to-r from-blue-700 via-indigo-700 to-blue-800 p-4 text-white shadow-xl sm:p-8">
    <div className="flex min-w-0 flex-col items-start justify-between gap-4 md:flex-row md:items-center">
      <div className="flex min-w-0 items-center gap-3 sm:gap-4">
        <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-white/10 sm:h-16 sm:w-16"><Store aria-hidden="true" className="h-7 w-7 text-blue-200 sm:h-8 sm:w-8" /></div>
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2"><h1 className="break-words text-xl font-black sm:text-2xl">{storeName}</h1><span className="rounded-full border border-white/20 bg-white/10 px-2.5 py-0.5 text-[10px] font-extrabold uppercase">{status}</span></div>
          <p className="mt-1 break-words text-xs text-blue-100">Owner: <strong>{ownerName}</strong> • Locality: <strong>{locality}</strong></p>
          {isApproved ? <div className="mt-3 flex flex-wrap items-center gap-2"><span className={`rounded-full px-3 py-1 text-[11px] font-extrabold ${storeOpen ? 'bg-emerald-400/20 text-emerald-100' : 'bg-rose-500/20 text-rose-100'}`}>Store {storeOpen ? 'Open' : 'Closed'}</span><span className="text-[10px] text-blue-100">Manage availability and shop details in Store & support.</span></div> : <p className="mt-2 text-xs text-amber-200">Inventory publishing is enabled only after Admin approval.</p>}
        </div>
      </div>
      <div className="flex w-full min-w-0 flex-wrap gap-2 md:w-auto">
        <SellerActionButton type="button" onClick={onRefresh} pending={refreshing} pendingLabel="Refreshing…" className="flex min-h-11 min-w-0 flex-1 basis-[calc(50%-0.25rem)] items-center justify-center gap-1.5 rounded-xl bg-blue-800/60 px-3 py-2.5 text-xs font-bold sm:basis-auto sm:flex-none"><RefreshCw aria-hidden="true" className="h-4 w-4" />Refresh</SellerActionButton>
        <button type="button" onClick={onAddInventory} disabled={!isApproved || inventoryBusy || productCount === null} className="flex min-h-11 min-w-0 flex-1 basis-[calc(50%-0.25rem)] items-center justify-center gap-1.5 rounded-xl bg-white px-3 py-2.5 text-xs font-bold text-blue-800 disabled:opacity-50 sm:basis-auto sm:flex-none"><PlusCircle aria-hidden="true" className="h-4 w-4" />Add Inventory</button>
        <button type="button" onClick={onManageStore} className="min-h-11 min-w-0 flex-1 basis-full rounded-xl bg-blue-800/60 px-3 py-2.5 text-xs font-bold sm:basis-auto sm:flex-none">Manage store</button>
        <button type="button" onClick={onEnableAlerts} aria-pressed={alertsEnabled && desktopAlertsEnabled} className="min-h-11 min-w-0 flex-1 basis-full rounded-xl border border-white/30 bg-white/10 px-3 py-2.5 text-xs font-bold sm:basis-auto sm:flex-none">{alertsEnabled ? (desktopAlertsEnabled ? 'Sound & desktop alerts enabled' : 'Sound alerts enabled') : 'Enable sound & desktop alerts'}</button>
      </div>
    </div>
    <div className="mt-6 grid grid-cols-2 gap-3 border-t border-white/10 pt-6 sm:grid-cols-4">
      <div className="rounded-2xl bg-white/10 p-3"><span className="block text-[10px] font-bold uppercase text-blue-200">Listed Products</span><span className="break-words text-base font-black">{productCount ?? 'Unavailable'}</span></div>
      <div className="rounded-2xl bg-white/10 p-3"><span className="block text-[10px] font-bold uppercase text-blue-200">Total Orders</span><span className="text-xl font-black">{orderCount}</span></div>
      <div className="rounded-2xl bg-white/10 p-3"><span className="block text-[10px] font-bold uppercase text-blue-200">Rating</span><span className="text-xl font-black">★ {rating}</span></div>
      <div className="rounded-2xl bg-white/10 p-3"><span className="block text-[10px] font-bold uppercase text-blue-200">Store ID</span><span className="mt-1 block break-all text-sm font-black">{sellerId || '—'}</span></div>
    </div>
  </header>
);
