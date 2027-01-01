import React, { useEffect, useMemo, useState } from 'react';
import { ShoppingBag, Home, Search, X, Truck } from 'lucide-react';
import { OnlineShopHome } from './OnlineShopHome';
import { DailyHelpHome } from '../../../components/Buyer/DailyHelpHome';
import { Product } from '../../../types';
import { matchesBuyerSearch } from '../../../utils/buyerSearch';
import { useApp } from '../../../context/AppContext';
import { Button } from '../../../shared/ui';
import { formatINR } from '../../../shared/formatters/money';

interface BuyerHomeProps {
  searchQuery: string;
  setSearchQuery: (query: string) => void;
  selectedCategory: string;
  setSelectedCategory: (cat: string) => void;
  onOpenTracking: (orderId: string) => void;
  onBuyNow: (product: Product) => void;
  isCheckoutOpen?: boolean;
  initialMode?: 'shop' | 'daily-help';
  onModeChange?: (mode: 'shop' | 'daily-help') => void;
}

export const BuyerHome: React.FC<BuyerHomeProps> = (props) => {
  const [mode, setMode] = useState<'shop' | 'daily-help'>(props.initialMode || 'shop');
  useEffect(() => { if (props.initialMode) setMode(props.initialMode); }, [props.initialMode]);
  const { orders, user, cart, cartCalculations, setIsCartOpen, products } = useApp();
  const activeOrders = useMemo(() => {
    const email = user.email?.trim().toLowerCase();
    const phone = user.phone?.replace(/\D/g, '');
    return orders
      .filter(order => {
        const emailMatches = Boolean(email && order.buyerEmail?.trim().toLowerCase() === email);
        const orderPhone = order.buyerPhone?.replace(/\D/g, '');
        const phoneMatches = Boolean(phone && orderPhone && orderPhone.slice(-10) === phone.slice(-10));
        const normalizedStatus = String(order.status || 'placed').trim().replace(/[\s-]+/g, '_').toLowerCase();
        const terminalStatuses = new Set(['delivered', 'completed', 'cancelled', 'canceled', 'rejected', 'failed', 'refunded', 'returned', 'closed']);
        return (emailMatches || phoneMatches) && !terminalStatuses.has(normalizedStatus);
      })
      .sort((a, b) => new Date(b.placedAt).getTime() - new Date(a.placedAt).getTime());
  }, [orders, user.email, user.phone]);

  return (
    <div className="space-y-4 sm:space-y-5 pb-[calc(10rem+env(safe-area-inset-bottom))]">
      <BuyerDiscoveryHeader products={products} searchQuery={props.searchQuery} mode={mode} setSearchQuery={props.setSearchQuery} onModeChange={next => {
        setMode(next);
        props.onModeChange?.(next);
      }} />
      {mode === 'shop' ? <OnlineShopHome {...props} /> : <DailyHelpHome searchQuery={props.searchQuery} />}

      {/* Keep the order shortcut compact: the previous two-row dock obscured Daily Help content on iPhone Safari. */}
      {((mode === 'shop' && cart.length > 0) || activeOrders.length > 0) && !props.isCheckoutOpen && (
        <section className="fixed inset-x-0 bottom-[calc(68px+env(safe-area-inset-bottom))] z-50 px-3 pb-1" aria-label="Cart and current orders">
          <div className="mx-auto flex max-w-screen-xl items-center gap-2 rounded-2xl border border-slate-200 bg-white/95 p-2 shadow-[0_-6px_22px_rgba(15,23,42,0.16)] backdrop-blur-md">
            {activeOrders.length > 0 && (
              <Button type="button" variant="secondary" onClick={() => props.onOpenTracking(activeOrders[0].id)}
                aria-label={`Track order ${activeOrders[0].id}, ${activeOrders[0].status || 'placed'}. ${activeOrders.length} active orders`}
                className="min-w-0 flex-1 rounded-xl bg-emerald-50 px-2 py-1 text-emerald-900 motion-reduce:transition-none">
                <Truck aria-hidden="true" className="hidden size-4 shrink-0 sm:block" />
                <span className="min-w-0 text-left">
                  <span className="block text-xs font-bold">Track › {activeOrders.length} active</span>
                  <span className="block truncate text-[11px] font-medium">{String(activeOrders[0].status || 'placed').replace(/_/g, ' ').toLowerCase()} · #{activeOrders[0].id}</span>
                </span>
              </Button>
            )}
            {mode === 'shop' && cart.length > 0 && (
              <Button type="button" onClick={() => setIsCartOpen(true)}
                aria-description="Shopping cart shortcut. Final total at checkout."
                aria-label={`Open cart, ${cart.reduce((sum, item) => sum + item.quantity, 0)} items, estimated total ${formatINR(cartCalculations.finalTotal)}`}
                className="min-w-0 flex-1 rounded-xl px-2 py-1 text-left motion-reduce:transition-none">
                <ShoppingBag aria-hidden="true" className="hidden size-4 shrink-0 sm:block" />
                <span className="min-w-0">
                  <span className="block text-xs font-bold">View cart ›</span>
                  <span className="block break-words text-xs font-semibold tabular-nums">Est. {formatINR(cartCalculations.finalTotal)}</span>
                </span>
              </Button>
            )}
          </div>
        </section>
      )}
    </div>
  );
};

type BuyerMode = NonNullable<BuyerHomeProps['initialMode']>;

export function BuyerDiscoveryHeader({ mode, setSearchQuery, onModeChange, products, searchQuery }: {
  products: Product[];
  searchQuery: string;
  mode: BuyerMode;
  setSearchQuery: BuyerHomeProps['setSearchQuery'];
  onModeChange: (next: BuyerMode) => void;
}) {
  return (
    <div className="sticky top-[108px] sm:top-[68px] [@media(max-height:639px)]:static z-30">
      <div className="rounded-2xl border border-slate-200 bg-white/95 p-1.5 shadow-sm backdrop-blur-md">
        <div role="group" aria-label="Marketplace" className="relative grid grid-cols-2">
          <span aria-hidden="true"
            className="pointer-events-none absolute inset-y-0 left-0 w-1/2 rounded-xl bg-blue-50 motion-safe:transition-[transform] motion-reduce:transition-none"
            style={{
              transform: mode === 'shop' ? 'translateX(0)' : 'translateX(100%)',
              transitionDuration: 'var(--ku-motion-standard)',
              transitionTimingFunction: 'var(--ku-motion-ease)',
            }}>
            <span className="absolute inset-x-1/3 bottom-0 h-1 rounded-full bg-[var(--ku-color-action-primary)]" />
          </span>
          {([
            ['shop', 'Online Shop', ShoppingBag],
            ['daily-help', 'Daily Help', Home],
          ] as const).map(([value, label, Icon]) => (
            <button key={value} type="button" aria-pressed={mode === value}
              onClick={() => {
                if (mode !== value) setSearchQuery('');
                onModeChange(value);
              }}
              className="relative flex min-h-11 cursor-pointer items-center justify-center gap-2 rounded-xl px-2 py-2.5 text-xs font-extrabold text-slate-600 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-[var(--ku-color-focus)] aria-pressed:text-blue-900 sm:text-sm">
              <Icon aria-hidden="true" className="size-4 shrink-0" />
              {label}
            </button>
          ))}
        </div>
      </div>
      <BuyerSearch mode={mode} products={products} searchQuery={searchQuery} setSearchQuery={setSearchQuery} />
    </div>
  );
}

function BuyerSearch(props: Pick<BuyerHomeProps, 'searchQuery' | 'setSearchQuery'> & {
  products: Product[];
  mode: 'shop' | 'daily-help';
}) {
  const { mode, products } = props;
  const input = React.useRef<HTMLInputElement>(null);
  const listId = React.useId();
  const [open, setOpen] = useState(false);
  const [activeId, setActiveId] = useState<string>();
  const searchSuggestions = useMemo(() => {
    const query = props.searchQuery.trim();
    if (!query || mode !== 'shop') return [];
    return products.filter(product => matchesBuyerSearch(query, [product.title, product.category, product.sellerName, product.sellerLocality, product.unit, ...product.tags]))
      .sort((a, b) => Number(b.stock > 0) - Number(a.stock > 0)).slice(0, 6);
  }, [mode, products, props.searchQuery]);
  const expanded = open && searchSuggestions.length > 0;
  const index = expanded ? searchSuggestions.findIndex(product => product.id === activeId) : -1;
  const activeOption = index >= 0 ? `${listId}-${index}` : undefined;
  useEffect(() => {
    if (activeOption) document.getElementById(activeOption)?.scrollIntoView({ block: 'nearest' });
  }, [activeOption]);

  function dismiss() {
    setOpen(false);
    setActiveId(undefined);
  }

  function select(product: Product) {
    props.setSearchQuery(product.title);
    dismiss();
  }

  function navigate(event: React.KeyboardEvent<HTMLInputElement>) {
    if (event.nativeEvent.isComposing) return;
    if (event.key === 'Escape' && expanded) {
      event.preventDefault();
      dismiss();
    } else if (event.key === 'Enter' && index >= 0) {
      event.preventDefault();
      select(searchSuggestions[index]);
    } else if (searchSuggestions.length && (event.key === 'ArrowDown' || event.key === 'ArrowUp')) {
      event.preventDefault();
      const count = searchSuggestions.length;
      const next = event.key === 'ArrowDown' ? (index + 1) % count : index <= 0 ? count - 1 : index - 1;
      setOpen(true);
      setActiveId(searchSuggestions[next].id);
    }
  }

  return (
    <div className="bg-slate-50/95 py-2 backdrop-blur-sm">
      <div className="relative mx-2 focus-within:mx-0 sm:mx-0 motion-reduce:transition-none motion-safe:transition-[margin] motion-safe:duration-[var(--ku-motion-fast)]">
        <Search aria-hidden="true" className="pointer-events-none absolute left-3 top-3.5 size-5 text-slate-500" />
        <input ref={input} type="search" enterKeyHint="search" value={props.searchQuery}
          onFocus={() => setOpen(true)} onClick={() => setOpen(true)} onBlur={dismiss}
          onKeyDown={navigate}
          onChange={event => {
            props.setSearchQuery(event.target.value);
            setActiveId(undefined);
            setOpen(true);
          }}
          placeholder={mode === 'shop' ? 'Search products' : 'Search Daily Help'}
          aria-label={mode === 'shop' ? 'Search products' : 'Search Daily Help services'}
          role="combobox" aria-autocomplete="list" aria-expanded={expanded}
          aria-controls={expanded ? listId : undefined} aria-activedescendant={activeOption} autoComplete="off"
          className="h-12 w-full rounded-xl border border-[var(--ku-color-border-control)] bg-[var(--ku-color-surface)] pl-10 pr-12 text-base shadow-sm outline-none focus:ring-2 focus:ring-[var(--ku-color-focus)] [&::-webkit-search-cancel-button]:hidden" />
        {props.searchQuery && (
          <button type="button" aria-label="Clear search" onMouseDown={event => event.preventDefault()}
            onClick={() => { props.setSearchQuery(''); input.current?.focus(); dismiss(); }}
            className="absolute right-0.5 top-0.5 grid size-11 place-items-center rounded-full text-slate-600 hover:bg-slate-100">
            <X aria-hidden="true" className="size-5" />
          </button>
        )}
        {expanded && (
          <div id={listId} role="listbox" aria-label="Matching products"
            className="absolute inset-x-0 top-full z-50 mt-2 max-h-[min(40dvh,23rem)] overflow-y-auto overscroll-contain rounded-2xl border border-slate-200 bg-white shadow-xl">
            {searchSuggestions.map((product, i) => (
              <button key={product.id} type="button" role="option" id={`${listId}-${i}`} tabIndex={-1}
                aria-selected={index === i} onMouseDown={event => event.preventDefault()}
                onClick={() => select(product)}
                className="flex w-full items-center gap-3 px-3 py-2.5 text-left hover:bg-slate-50 aria-selected:bg-blue-50 aria-selected:ring-2 aria-selected:ring-inset aria-selected:ring-[var(--ku-color-focus)]">
                  <span className="flex h-10 w-10 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-slate-100 text-lg">
                    {product.image ? <img src={product.image} alt="" loading="lazy" className="h-full w-full object-cover" /> : '🛍️'}
                  </span>
                  <span className="min-w-0 flex-1"><span className="block truncate text-xs font-bold text-slate-900">{product.title}</span>
                    <span className="block truncate text-xs text-slate-600">{product.category} · {product.sellerName}</span></span>
                  <span className="shrink-0 text-xs font-black text-slate-900">{formatINR(Math.round(product.sellerPrice * (1 - product.additionalDiscountPercent / 100)))}</span>
              </button>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
