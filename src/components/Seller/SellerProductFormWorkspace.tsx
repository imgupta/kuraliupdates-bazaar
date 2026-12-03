import React from 'react';
import { PRODUCT_CATEGORIES } from '../../data/initialData';
import { SellerActionButton } from './SellerActionButton';
import { SellerProductPricePreview } from './SellerProductPricePreview';

export type SellerProductFormValues = {
  title: string; category: string; mrp: string; sellerPrice: string; additionalDiscount: string;
  stock: string; unit: string; image: string; description: string;
};

type Props = {
  form: SellerProductFormValues; editing: boolean; saving: boolean; isApproved: boolean;
  onChange: (patch: Partial<SellerProductFormValues>) => void;
  onSubmit: React.FormEventHandler<HTMLFormElement>; onCancel: () => void;
};

export const SellerProductFormWorkspace: React.FC<Props> = ({ form, editing, saving, isApproved, onChange, onSubmit, onCancel }) => (
  <section className="w-full max-w-3xl space-y-4 rounded-3xl border border-slate-200 bg-white p-4 sm:p-6" aria-labelledby="seller-product-form-title">
    <header><h2 id="seller-product-form-title" className="text-base font-extrabold text-slate-950">{editing ? 'Edit product' : 'Add a product'}</h2><p className="mt-1 text-xs leading-relaxed text-slate-600">Add the details customers need, set your price and keep stock up to date.</p></header>
    <form onSubmit={onSubmit} className="space-y-4 text-sm">
      <fieldset className="min-w-0 space-y-3 rounded-2xl border border-slate-200 p-3 sm:p-4">
        <legend className="px-1 text-sm font-extrabold text-slate-900">1. Product details</legend>
        <label className="block text-xs font-semibold text-slate-800">Product name / brand *<input value={form.title} onChange={event => onChange({ title: event.target.value })} placeholder="e.g. Amul Taaza Milk" className="mt-1 min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-sm" required /></label>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <label className="block text-xs font-semibold text-slate-800">Product category<select value={form.category} onChange={event => onChange({ category: event.target.value })} className="mt-1 min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-sm">{PRODUCT_CATEGORIES.map(category => <option key={category}>{category}</option>)}</select></label>
          <label className="block text-xs font-semibold text-slate-800">Pack size / selling unit<input value={form.unit} onChange={event => onChange({ unit: event.target.value })} placeholder="e.g. 1 kg, 500 ml, 1 piece" className="mt-1 min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-sm" /></label>
        </div>
        <label className="block text-xs font-semibold text-slate-800">Product image URL (optional)<input type="url" value={form.image} onChange={event => onChange({ image: event.target.value })} placeholder="https://…" className="mt-1 min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-sm" /></label>
        <label className="block text-xs font-semibold text-slate-800">Product description (optional)<textarea rows={3} value={form.description} onChange={event => onChange({ description: event.target.value })} placeholder="Add product details customers should know" className="mt-1 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 py-3 text-sm" /></label>
      </fieldset>
      <fieldset className="min-w-0 space-y-3 rounded-2xl border border-slate-200 p-3 sm:p-4">
        <legend className="px-1 text-sm font-extrabold text-slate-900">2. Selling price</legend>
        <p className="text-xs leading-relaxed text-slate-600">Enter the MRP printed on the pack, then your store price. Any extra discount is applied to your store price.</p>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
          <label className="block text-xs font-semibold text-slate-800">MRP (₹) *<input type="number" inputMode="decimal" min="0.01" step="0.01" value={form.mrp} onChange={event => onChange({ mrp: event.target.value })} placeholder="Printed MRP" className="mt-1 min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-sm" required /></label>
          <label className="block text-xs font-semibold text-slate-800">Your store price (₹) *<input type="number" inputMode="decimal" min="0.01" step="0.01" value={form.sellerPrice} onChange={event => onChange({ sellerPrice: event.target.value })} placeholder="Your price before extra discount" className="mt-1 min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-sm" required /></label>
          <label className="block text-xs font-semibold text-slate-800">Extra discount (%)<input type="number" inputMode="decimal" min="0" max="100" step="0.01" value={form.additionalDiscount} onChange={event => onChange({ additionalDiscount: event.target.value })} placeholder="0 if none" className="mt-1 min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-sm" /></label>
        </div>
        <SellerProductPricePreview mrp={form.mrp} sellerPrice={form.sellerPrice} additionalDiscountPercent={form.additionalDiscount} />
      </fieldset>
      <fieldset className="min-w-0 space-y-3 rounded-2xl border border-slate-200 p-3 sm:p-4">
        <legend className="px-1 text-sm font-extrabold text-slate-900">3. Available stock</legend>
        <label className="block text-xs font-semibold text-slate-800">Quantity available<input id="seller-product-stock" type="number" inputMode="numeric" min="0" step="1" value={form.stock} onChange={event => onChange({ stock: event.target.value })} aria-describedby="seller-product-stock-help" className="mt-1 min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-sm" /><span id="seller-product-stock-help" className="mt-1 block font-normal leading-relaxed text-slate-600">Enter how many units you physically have ready to sell. Use 0 when none are available. Unit: {form.unit.trim() || 'piece'}.</span></label>
      </fieldset>
      <div className="flex flex-col gap-2 sm:flex-row">
        <SellerActionButton type="submit" pending={saving} pendingLabel="Saving product…" disabled={!isApproved} className="min-h-11 min-w-0 flex-1 rounded-xl bg-blue-700 px-4 py-3 font-bold text-white">{editing ? 'Save product changes' : 'Publish product'}</SellerActionButton>
        {editing && <button type="button" onClick={onCancel} className="min-h-11 rounded-xl border border-slate-300 px-4 py-3 font-bold text-slate-800">Cancel</button>}
      </div>
    </form>
  </section>
);
