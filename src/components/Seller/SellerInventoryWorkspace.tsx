import React from 'react';
import { Package, Pencil, Trash2 } from 'lucide-react';
import type { Product } from '../../types';
import { SellerActionButton } from './SellerActionButton';

type StockFilter = 'ALL' | 'IN_STOCK' | 'LOW' | 'OUT';

type Props = {
  products: Product[];
  totalProducts: number;
  search: string;
  stockFilter: StockFilter;
  isApproved: boolean;
  removalBusy: string | null;
  lowStockCount: number;
  outOfStockCount: number;
  onSearchChange: (value: string) => void;
  onStockFilterChange: (value: StockFilter) => void;
  onAddProduct: () => void;
  onEditProduct: (product: Product) => void;
  onRemoveProduct: (productId: string) => void;
};

export const SellerInventoryWorkspace: React.FC<Props> = ({
  products, totalProducts, search, stockFilter, isApproved, removalBusy, lowStockCount, outOfStockCount,
  onSearchChange, onStockFilterChange, onAddProduct, onEditProduct, onRemoveProduct,
}) => (
  <section className="min-w-0 space-y-4" aria-labelledby="seller-inventory-title">
    <header className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
      <div>
        <h1 id="seller-inventory-title" className="text-lg font-black text-slate-950">Products & inventory</h1>
        <p className="mt-1 text-xs text-slate-500">Keep product details, prices and available stock accurate.</p>
      </div>
      <button type="button" disabled={!isApproved} onClick={onAddProduct} className="min-h-11 rounded-xl bg-blue-700 px-4 py-2 text-xs font-bold text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 disabled:opacity-50">Add product</button>
    </header>

    <div className="grid grid-cols-2 gap-2">
      <button type="button" onClick={() => onStockFilterChange('LOW')} aria-pressed={stockFilter === 'LOW'} className={['rounded-xl border p-3 text-left transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600', stockFilter === 'LOW' ? 'border-amber-400 bg-amber-50' : 'border-slate-200 bg-white'].join(' ')}>
        <span className="block text-lg font-black tabular-nums text-amber-700">{lowStockCount}</span>
        <span className="text-[11px] font-bold text-slate-700">Low stock (1–5)</span>
      </button>
      <button type="button" onClick={() => onStockFilterChange('OUT')} aria-pressed={stockFilter === 'OUT'} className={['rounded-xl border p-3 text-left transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600', stockFilter === 'OUT' ? 'border-rose-400 bg-rose-50' : 'border-slate-200 bg-white'].join(' ')}>
        <span className="block text-lg font-black tabular-nums text-rose-700">{outOfStockCount}</span>
        <span className="text-[11px] font-bold text-slate-700">Out of stock</span>
      </button>
    </div>

    <div className="grid min-w-0 grid-cols-1 gap-2 rounded-2xl border border-slate-200 bg-white p-3 sm:grid-cols-[minmax(0,1fr)_220px]">
      <label className="min-w-0">
        <span className="mb-1 block text-[11px] font-bold text-slate-600">Search products</span>
        <input type="search" value={search} onChange={event => onSearchChange(event.target.value)} placeholder="Search product name, category or ID…" className="min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600" />
      </label>
      <label>
        <span className="mb-1 block text-[11px] font-bold text-slate-600">Stock level</span>
        <select value={stockFilter} onChange={event => onStockFilterChange(event.target.value as StockFilter)} className="min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">
          <option value="ALL">All stock levels</option>
          <option value="IN_STOCK">In stock</option>
          <option value="LOW">Low stock (1–5)</option>
          <option value="OUT">Out of stock</option>
        </select>
      </label>
    </div>

    <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
      <span>Showing {products.length} of {totalProducts} products</span>
      {(search || stockFilter !== 'ALL') && <button type="button" onClick={() => { onSearchChange(''); onStockFilterChange('ALL'); }} className="font-bold text-blue-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">Clear filters</button>}
    </div>

    {products.length === 0 ? (
      <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center">
        <Package aria-hidden="true" className="mx-auto mb-3 h-12 w-12 text-slate-300" />
        <p className="text-sm font-bold text-slate-700">{totalProducts === 0 ? 'No products in your catalogue yet.' : 'No products match your search or stock filter.'}</p>
        {totalProducts === 0 && <button type="button" disabled={!isApproved} onClick={onAddProduct} className="mt-4 min-h-10 rounded-xl bg-blue-700 px-4 py-2 text-xs font-bold text-white disabled:opacity-50">Add your first product</button>}
        {(search || stockFilter !== 'ALL') && <button type="button" onClick={() => { onSearchChange(''); onStockFilterChange('ALL'); }} className="mt-4 block w-full text-xs font-bold text-blue-700">Clear filters</button>}
      </div>
    ) : (
      <div className="grid min-w-0 grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {products.map(product => (
          <article key={product.id} className="min-w-0 rounded-2xl border border-slate-200 bg-white p-3 shadow-sm">
            <div className="flex gap-3">
              <img src={product.image} alt={product.title} loading="lazy" width="64" height="64" className="h-16 w-16 shrink-0 rounded-xl border border-slate-100 object-cover" />
              <div className="min-w-0 flex-1">
                <span className="rounded-md bg-slate-100 px-2 py-0.5 text-[10px] font-bold text-slate-600">{product.category}</span>
                <h2 className="mt-1 break-words text-xs font-bold text-slate-900">{product.title}</h2>
                <p className="text-[11px] text-slate-500">Unit: {product.unit}</p>
                <div className="mt-2 flex items-baseline gap-2"><span className="text-sm font-black">{'₹' + product.sellerPrice}</span><span className="text-xs text-slate-400 line-through">{'₹' + product.mrp}</span></div>
              </div>
            </div>
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-3 text-xs">
              <span className={product.stock === 0 ? 'font-semibold text-rose-600' : product.stock <= 5 ? 'font-semibold text-amber-700' : 'font-semibold text-slate-600'}>
                {product.stock === 0 ? 'Out of stock' : product.stock <= 5 ? 'Low stock' : 'In stock'} · Qty {product.stock}
              </span>
              <div className="flex gap-1">
                <button type="button" aria-label={'Edit ' + product.title} onClick={() => onEditProduct(product)} disabled={!isApproved} className="rounded-lg p-2 text-blue-600 hover:bg-blue-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 disabled:opacity-40"><Pencil aria-hidden="true" className="h-4 w-4" /></button>
                <SellerActionButton type="button" aria-label={'Remove ' + product.title} onClick={() => onRemoveProduct(product.id)} disabled={!isApproved || (!!removalBusy && removalBusy !== product.id)} pending={removalBusy === product.id} pendingLabel="Removing…" className="rounded-lg p-2 text-rose-600 hover:bg-rose-50"><Trash2 aria-hidden="true" className="h-4 w-4" /></SellerActionButton>
              </div>
            </div>
          </article>
        ))}
      </div>
    )}
  </section>
);
