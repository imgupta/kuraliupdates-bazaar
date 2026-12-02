import React from 'react';
import { Percent, Trash2 } from 'lucide-react';
import { SellerActionButton } from './SellerActionButton';

type DiscountRule = {
  ruleId: string | number;
  minBillAmount: number | string;
  discountPercentage?: number | string | null;
  flatDiscount?: number | string | null;
  description?: string | null;
};

type Props = {
  discounts: DiscountRule[];
  discountMin: string;
  discountType: 'percentage' | 'flat';
  discountValue: string;
  discountDescription: string;
  discountActionBusy: string | null;
  isApproved: boolean;
  onDiscountMinChange: (value: string) => void;
  onDiscountTypeChange: (value: 'percentage' | 'flat') => void;
  onDiscountValueChange: (value: string) => void;
  onDiscountDescriptionChange: (value: string) => void;
  onAddDiscount: React.FormEventHandler<HTMLFormElement>;
  onRemoveDiscount: (ruleId: string | number) => void;
};

export const SellerDiscountsWorkspace: React.FC<Props> = ({
  discounts, discountMin, discountType, discountValue, discountDescription, discountActionBusy, isApproved,
  onDiscountMinChange, onDiscountTypeChange, onDiscountValueChange, onDiscountDescriptionChange,
  onAddDiscount, onRemoveDiscount,
}) => (
  <section className="max-w-xl space-y-5 rounded-3xl border border-slate-200 bg-white p-6" aria-labelledby="seller-discounts-title">
    <header className="flex items-center gap-3">
      <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-amber-50"><Percent className="h-5 w-5 text-amber-600" /></div>
      <div><h2 id="seller-discounts-title" className="text-sm font-extrabold">Bill Discount Configuration</h2><p className="text-xs text-slate-500">These rules are stored against your seller account.</p></div>
    </header>
    <form onSubmit={onAddDiscount} className="grid grid-cols-1 gap-3 sm:grid-cols-2">
      <label className="block text-xs font-semibold text-slate-700">Minimum bill amount (₹)
        <input type="number" min="0" step="1" value={discountMin} onChange={event => onDiscountMinChange(event.target.value)} placeholder="e.g. 500" className="mt-1 w-full rounded-xl border bg-slate-50 px-3 py-2 text-xs" />
      </label>
      <label className="block text-xs font-semibold text-slate-700">Discount type
        <select value={discountType} onChange={event => onDiscountTypeChange(event.target.value as 'percentage' | 'flat')} className="mt-1 w-full rounded-xl border bg-slate-50 px-3 py-2 text-xs"><option value="percentage">Percentage OFF</option><option value="flat">Flat ₹ OFF</option></select>
      </label>
      <label className="block text-xs font-semibold text-slate-700">Discount value ({discountType === 'percentage' ? '%' : '₹'})
        <input type="number" min="0.01" step="0.01" value={discountValue} onChange={event => onDiscountValueChange(event.target.value)} placeholder={discountType === 'percentage' ? 'e.g. 5' : 'e.g. 50'} className="mt-1 w-full rounded-xl border bg-slate-50 px-3 py-2 text-xs" />
      </label>
      <label className="block text-xs font-semibold text-slate-700">Description (optional)
        <input value={discountDescription} onChange={event => onDiscountDescriptionChange(event.target.value)} placeholder="e.g. Weekend offer" className="mt-1 w-full rounded-xl border bg-slate-50 px-3 py-2 text-xs" />
      </label>
      <SellerActionButton type="submit" pending={discountActionBusy === 'create'} disabled={!isApproved || !!discountActionBusy} pendingLabel="Adding discount…" className="py-2.5 text-xs font-bold sm:col-span-2">Add Discount Rule</SellerActionButton>
    </form>
    <div className="space-y-2">
      {discounts.length === 0 ? <p className="rounded-xl bg-slate-50 p-3 text-xs text-slate-400">No discount rules configured.</p> : discounts.map(rule => (
        <div key={rule.ruleId} className="flex items-center justify-between rounded-xl border bg-slate-50 p-3">
          <div><p className="text-xs font-bold">Orders above ₹{Number(rule.minBillAmount).toFixed(0)} → {rule.discountPercentage != null ? `${rule.discountPercentage}% OFF` : `₹${rule.flatDiscount} OFF`}</p><p className="text-[11px] text-slate-500">{rule.description}</p></div>
          <SellerActionButton type="button" onClick={() => onRemoveDiscount(rule.ruleId)} disabled={!!discountActionBusy && discountActionBusy !== String(rule.ruleId)} pending={discountActionBusy === String(rule.ruleId)} pendingLabel="Removing…" className="rounded-lg p-2 text-rose-600 hover:bg-rose-50"><Trash2 className="h-4 w-4" /></SellerActionButton>
        </div>
      ))}
    </div>
  </section>
);
