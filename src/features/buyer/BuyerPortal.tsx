import React, { useState } from 'react';
import { Home, Package, ShoppingBag, UserRound, Headset } from 'lucide-react';
import { BuyerHome } from '../buyer-catalogue';
import { useApp } from '../../context/AppContext';
import { CartDrawer, CheckoutModal } from '../buyer-cart-checkout';
import { BuyerOrderConfirmation, OrderTrackingPage } from '../buyer-orders';
import { BuyerAccountPage } from '../buyer-account';
import { Badge } from '../../shared/ui';
import { formatINR } from '../../shared/formatters/money';
import { NegotiationChatModal } from '../../components/Buyer/NegotiationChatModal';
import type { CartItem, Order, Product } from '../../types';

export type BuyerPortalProps = {
  searchQuery: string;
  setSearchQuery: (query: string) => void;
  selectedCategory: string;
  setSelectedCategory: (category: string) => void;
};

/**
 * First independently testable role slice.
 * Buyer-only state and transactional UI stay inside this boundary; the shell
 * supplies shared search/category state and the existing authenticated context.
 * This is a modular-microfrontend seam, not a separately deployed runtime yet.
 */
export const BuyerPortal: React.FC<BuyerPortalProps> = ({
  searchQuery,
  setSearchQuery,
  selectedCategory,
  setSelectedCategory,
}) => {
  const { setTrackingOrderId, trackingOrderId, isCartOpen, setIsCartOpen, cart, cartCalculations } = useApp();
  const [activeTab, setActiveTab] = useState<'shop' | 'daily-help' | 'orders' | 'account' | 'help'>('shop');
  const [isAccountTracking, setIsAccountTracking] = useState(false);
  const [isCheckoutOpen, setIsCheckoutOpen] = useState(false);
  const [buyNowItems, setBuyNowItems] = useState<CartItem[] | null>(null);
  const [orderConfirmation, setOrderConfirmation] = useState<Order | null>(null);
  const selectTab = (tab: typeof activeTab) => {
    setActiveTab(tab);
    setIsCartOpen(false);
    if (tab === 'shop' || tab === 'daily-help') setIsCheckoutOpen(false);
  };
  const openBuyNow = (product: Product) => {
    setBuyNowItems([{ product, quantity: 1 }]);
    setIsCheckoutOpen(true);
  };
  const openBasketCheckout = () => {
    setBuyNowItems(null);
    setIsCheckoutOpen(true);
  };

  return (
    <>
      {!trackingOrderId && !orderConfirmation && (activeTab === 'shop' || activeTab === 'daily-help') && <BuyerHome
        searchQuery={searchQuery}
        setSearchQuery={setSearchQuery}
        selectedCategory={selectedCategory}
        setSelectedCategory={setSelectedCategory}
        onOpenTracking={(orderId) => setTrackingOrderId(orderId)}
        onBuyNow={openBuyNow}
        isCheckoutOpen={isCheckoutOpen}
        initialMode={activeTab === 'daily-help' ? 'daily-help' : 'shop'}
        onModeChange={mode => setActiveTab(mode)}
      />}
      {!trackingOrderId && !orderConfirmation && activeTab === 'orders' && <BuyerAccountPage key="orders" initialSection="orders" onTrackingChange={setIsAccountTracking} />}
      {!trackingOrderId && !orderConfirmation && activeTab === 'account' && <BuyerAccountPage key="account" initialSection="overview" onTrackingChange={setIsAccountTracking} />}
      {!trackingOrderId && !orderConfirmation && activeTab === 'help' && <BuyerAccountPage key="help" initialSection="help" onTrackingChange={setIsAccountTracking} />}
      {!trackingOrderId && !orderConfirmation && activeTab === 'shop' && <CartDrawer onProceedToCheckout={openBasketCheckout} />}
      {!trackingOrderId && !orderConfirmation && activeTab === 'shop' && isCheckoutOpen && (
        <CheckoutModal
          items={buyNowItems ?? undefined}
          onClose={() => { setIsCheckoutOpen(false); setBuyNowItems(null); }}
          onOrderPlaced={order => { setTrackingOrderId(null); setOrderConfirmation(order); }}
        />
      )}
      {!trackingOrderId && orderConfirmation && (
        <BuyerOrderConfirmation
          order={orderConfirmation}
          onTrack={orderId => { setOrderConfirmation(null); setTrackingOrderId(orderId); }}
          onContinue={() => { setOrderConfirmation(null); setActiveTab('shop'); }}
        />
            )}
      {trackingOrderId && (
        <OrderTrackingPage
          orderId={trackingOrderId}
          onClose={() => setTrackingOrderId(null)}
          onSwitchOrder={setTrackingOrderId}
        />
      )}
      {!trackingOrderId && !orderConfirmation && <NegotiationChatModal />}
      {!trackingOrderId && !orderConfirmation && !isAccountTracking && !isCheckoutOpen && !isCartOpen && (
        <nav aria-label="Buyer navigation" className="fixed inset-x-0 bottom-0 z-[80] border-t border-slate-200 bg-white/95 px-2 pb-[calc(env(safe-area-inset-bottom)+6px)] pt-2 shadow-[0_-6px_24px_rgba(15,23,42,0.08)] backdrop-blur-md">
          <div className="mx-auto grid max-w-xl grid-cols-5 gap-1">
            {([
              ['shop', 'Shop', ShoppingBag], ['daily-help', 'Daily Help', Home], ['orders', 'Orders', Package], ['account', 'Account', UserRound], ['help', 'Help', Headset],
            ] as const).map(([id, label, Icon]) => {
              const active = activeTab === id;
              return <button key={id} type="button" onClick={() => selectTab(id)} aria-current={active ? 'page' : undefined}
                className={`flex min-h-12 flex-col items-center justify-center gap-1 rounded-xl px-1 text-[10px] font-extrabold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-amber-600 ${active ? 'bg-amber-50 text-amber-800' : 'text-slate-500 hover:bg-slate-50 hover:text-slate-900'}`}>
                <span className="relative"><Icon className="h-4 w-4" />{id === 'shop' && cart.length > 0 && <Badge tone="danger" className="absolute -right-4 -top-3 min-w-4 justify-center px-1">{cart.reduce((sum,item)=>sum+item.quantity,0)}</Badge>}</span>
                <span>{label}</span>
              </button>;
            })}
          </div>
          {activeTab === 'shop' && cart.length > 0 && <div className="mx-auto mt-1 max-w-xl text-center text-[10px] font-semibold text-slate-500">{cart.length} product line(s) · {formatINR(cartCalculations.finalTotal)}</div>}
        </nav>
      )}
    </>
  );
};
