import React from 'react';
import { SellerActionButton } from './SellerActionButton';

type Props = {
  storeOpen: boolean;
  address?: string | null;
  locality?: string | null;
  availabilitySaving: boolean;
  isApproved: boolean;
  onToggleStore: () => void;
  onEditAddress: () => void;
  onOpenPayments: () => void;
};

export const SellerStoreSettingsWorkspace: React.FC<Props> = ({
  storeOpen, address, locality, availabilitySaving, isApproved,
  onToggleStore, onEditAddress, onOpenPayments,
}) => (
  <section className="max-w-3xl space-y-4" aria-labelledby="seller-store-settings-title">
    <header>
      <h2 id="seller-store-settings-title" className="text-lg font-black text-slate-950">Store settings</h2>
      <p className="mt-1 text-xs text-slate-500">Manage when customers can place new orders and keep your shop location accurate.</p>
    </header>
    <div className="rounded-2xl border border-slate-200 bg-white p-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h3 className="text-sm font-extrabold text-slate-900">Store availability</h3>
          <p className="mt-1 text-xs text-slate-500">Closing your store stops new orders. Existing orders can still be completed.</p>
          <p className="mt-2 text-xs font-bold">Current status: {storeOpen ? 'Open' : 'Closed'}</p>
        </div>
        <SellerActionButton type="button" onClick={onToggleStore} pending={availabilitySaving} pendingLabel="Updating store…" disabled={!isApproved} className="min-h-11 rounded-xl bg-slate-900 px-4 py-2 text-xs font-bold text-white">
          {storeOpen ? 'Close store' : 'Open store'}
        </SellerActionButton>
      </div>
    </div>
    <div className="rounded-2xl border border-slate-200 bg-white p-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h3 className="text-sm font-extrabold text-slate-900">Shop address</h3>
          <p className="mt-1 text-xs text-slate-600">{address || 'Address not available'}</p>
          <p className="mt-1 text-xs text-slate-500">{locality || 'Locality not available'}</p>
          <p className="mt-2 text-[11px] text-amber-700">Changing the address resets location verification and may pause delivery until Admin re-verifies it.</p>
        </div>
        <button type="button" onClick={onEditAddress} className="min-h-11 rounded-xl border border-slate-300 px-4 py-2 text-xs font-bold text-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">Update shop address</button>
      </div>
    </div>
    <div className="rounded-2xl border border-slate-200 bg-white p-4">
      <h3 className="text-sm font-extrabold text-slate-900">Payments and customer support</h3>
      <p className="mt-1 text-xs text-slate-500">Manage seller-direct UPI details and refund records under Payments & refunds. Customer complaints and buyer bargaining conversations are grouped under Store & support.</p>
      <button type="button" onClick={onOpenPayments} className="mt-3 min-h-10 rounded-lg bg-blue-700 px-3 py-2 text-xs font-bold text-white">Open payments & refunds</button>
    </div>
  </section>
);
