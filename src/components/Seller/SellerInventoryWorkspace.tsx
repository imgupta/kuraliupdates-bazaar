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
  busy?: boolean;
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
  products, totalProducts, search, stockFilter, isApproved, busy, removalBusy, lowStockCount, outOfStockCount,
  onSearchChange, onStockFilterChange, onAddProduct, onEditProduct, onRemoveProduct,
}) => {
  const searchInput = React.useRef<HTMLInputElement>(null);
  const showStock = (level: StockFilter) => {
    onSearchChange('');
    onStockFilterChange(level);
  };
  return (
  <section className="min-w-0 space-y-4" aria-labelledby="seller-inventory-title">
    <header className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
      <div>
        <h1 id="seller-inventory-title" className="text-lg font-black text-slate-950">Products & inventory</h1>
        <p className="mt-1 text-xs text-slate-500">Select a stock count to see all matching products.</p>
      </div>
      <button type="button" disabled={!isApproved || busy} onClick={onAddProduct} className="min-h-11 rounded-xl bg-blue-700 px-4 py-2 text-xs font-bold text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 disabled:opacity-50">Add product</button>
    </header>

    <div role="group" aria-label="Show all products at a stock level" className="grid grid-cols-2 gap-2">
      <button type="button" onClick={() => showStock('LOW')} aria-pressed={stockFilter === 'LOW'} className={['rounded-xl border p-2.5 text-left motion-safe:transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600', stockFilter === 'LOW' ? 'border-amber-400 bg-amber-50' : 'border-slate-200 bg-white'].join(' ')}>
        <span className="block text-lg font-black tabular-nums text-amber-700">{lowStockCount}</span>
        <span className="text-[11px] font-bold text-slate-700">Low stock (1–5)</span>
      </button>
      <button type="button" onClick={() => showStock('OUT')} aria-pressed={stockFilter === 'OUT'} className={['rounded-xl border p-2.5 text-left motion-safe:transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600', stockFilter === 'OUT' ? 'border-rose-400 bg-rose-50' : 'border-slate-200 bg-white'].join(' ')}>
        <span className="block text-lg font-black tabular-nums text-rose-700">{outOfStockCount}</span>
        <span className="text-[11px] font-bold text-slate-700">Out of stock</span>
      </button>
    </div>

    <div className="grid min-w-0 grid-cols-1 gap-2 rounded-2xl border border-slate-200 bg-white p-3 sm:grid-cols-[minmax(0,1fr)_220px]">
      <label className="min-w-0">
        <span className="mb-1 block text-[11px] font-bold text-slate-600">Search products</span>
        <input ref={searchInput} type="search" value={search} onChange={event => onSearchChange(event.target.value)} placeholder="Search product name, category or ID…" className="min-h-11 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-3 text-base focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600" />
      </label>
      <label>
        <span className="mb-1 block text-[11px] font-bold text-slate-600">Stock level</span>
        <select value={stockFilter} onChange={event => onStockFilterChange(event.target.value as StockFilter)} className="min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-base focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">
          <option value="ALL">All stock levels</option>
          <option value="IN_STOCK">In stock (6+)</option>
          <option value="LOW">Low stock (1–5)</option>
          <option value="OUT">Out of stock</option>
        </select>
      </label>
    </div>

    <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
      <span role="status" aria-live="polite">Showing {products.length} of {totalProducts} products</span>
      {(search || stockFilter !== 'ALL') && <button type="button" onClick={() => { showStock('ALL'); searchInput.current?.focus(); }} className="ku-ui-control px-2 font-bold text-blue-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">Clear filters</button>}
    </div>

    {products.length === 0 ? (
      <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center">
        <Package aria-hidden="true" className="mx-auto mb-3 h-12 w-12 text-slate-300" />
        <p className="text-sm font-bold text-slate-700">{totalProducts === 0 ? 'No products in your catalogue yet.' : 'No products match your search or stock filter.'}</p>
        {totalProducts === 0 && <button type="button" disabled={!isApproved || busy} onClick={onAddProduct} className="mt-4 min-h-11 rounded-xl bg-blue-700 px-4 py-2 text-xs font-bold text-white disabled:opacity-50">Add your first product</button>}
      </div>
    ) : (
      <div className="grid min-w-0 grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {products.map(product => (
          <article key={product.id} className="min-w-0 rounded-2xl border border-slate-200 bg-white p-3 shadow-sm">
            <div className="flex gap-3">
              <img src={product.image} alt={product.title} loading="lazy" width="64" height="64" className="h-16 w-16 shrink-0 rounded-xl border border-slate-100 object-cover" />
              <div className="min-w-0 flex-1">
                <span className="break-words rounded-md bg-slate-100 px-2 py-0.5 text-[10px] font-bold text-slate-600">{product.category}</span>
                <h2 className="mt-1 break-words text-sm font-bold text-slate-900">{product.title}</h2>
                <p className="break-words text-xs text-slate-600">Unit: {product.unit}</p>
                <div className="mt-2 flex flex-wrap items-baseline gap-2"><span className="text-sm font-black">{'₹' + product.sellerPrice}</span><span className="text-xs text-slate-400 line-through">{'₹' + product.mrp}</span></div>
              </div>
            </div>
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-3 text-xs">
              <span className={product.stock === 0 ? 'font-semibold text-rose-600' : product.stock <= 5 ? 'font-semibold text-amber-700' : 'font-semibold text-slate-600'}>
                {product.stock === 0 ? 'Out of stock' : product.stock <= 5 ? 'Low stock' : 'In stock'} · Qty {product.stock}
              </span>
              <div className="flex w-full gap-2">
                <button type="button" aria-label={'Edit ' + product.title} onClick={() => onEditProduct(product)} disabled={!isApproved || busy} className="ku-ui-control flex flex-1 items-center justify-center gap-2 rounded-lg bg-blue-50 px-2 font-bold text-blue-800 hover:bg-blue-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 disabled:opacity-40"><Pencil aria-hidden="true" className="h-4 w-4" /> Edit</button>
                <SellerActionButton type="button" aria-label={'Remove ' + product.title} onClick={() => onRemoveProduct(product.id)} disabled={!isApproved || busy || !!removalBusy} pending={removalBusy === product.id} pendingLabel="Removing…" className="ku-ui-control flex-1 rounded-lg border border-rose-200 px-2 font-bold text-rose-800 hover:bg-rose-50"><span className="flex items-center justify-center gap-2"><Trash2 aria-hidden="true" className="h-4 w-4" />Remove</span></SellerActionButton>
              </div>
            </div>
          </article>
        ))}
      </div>
    )}
  </section>
);
};
