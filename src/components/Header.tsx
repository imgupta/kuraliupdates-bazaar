import React, { useState } from 'react';
import {
  ShoppingBag,
  Store,
  Bike,
  ShieldCheck,
  ChevronDown,
  LogOut,
  User,
  Home,
  MapPin,
  Check,
  Search,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { isRootAdminEmail } from '../data/initialData';
import { UserRole } from '../types';
import { pathForRole } from '../app/routing/routeConfig';
import { authApi } from '../services/domains/authApi';

interface HeaderProps {
  searchQuery: string;
  setSearchQuery: (query: string) => void;
  selectedCategory: string;
  setSelectedCategory: (cat: string) => void;
}

export const Header: React.FC<HeaderProps> = ({ searchQuery, setSearchQuery, selectedCategory, setSelectedCategory }) => {
  const {
    role,
    setRole,
    registeredRoles,
    user,
    logout,
    cart,
    setIsCartOpen,
    isCartOpen,
    sellers,
    currentSeller,
    orders,
    setIsGmailAuthOpen,
    products,
    showToast,
    setDefaultBuyerAddress,
    refreshBuyerAddresses,
  } = useApp();

  const [isProfileDropdownOpen, setIsProfileDropdownOpen] = useState(false);
  const [isSearchFocused, setIsSearchFocused] = useState(false);
  const [isAddressMenuOpen, setIsAddressMenuOpen] = useState(false);
  const [addressBusy, setAddressBusy] = useState(false);
  const [addressLoading, setAddressLoading] = useState(false);
  const savedAddresses = user.savedAddresses || [];
  const activeAddress = savedAddresses.find(address => address.isDefault) || savedAddresses[0];
  const chooseAddress = async (addressId: string) => {
    if (addressBusy) return;
    setAddressBusy(true);
    try {
      const saved = await setDefaultBuyerAddress(addressId);
      if (!saved) { showToast('Could not switch delivery address. Please try again.', 'error'); return; }
      setIsAddressMenuOpen(false);
      showToast('Delivery address switched.', 'success');
    } finally { setAddressBusy(false); }
  };

  const selectRole = async (targetRole: UserRole) => {
    const portalUrls: Record<UserRole, string> = {
      buyer: import.meta.env.VITE_BUYER_PORTAL_URL || 'https://buyer.kuraliupdates.com/',
      seller: import.meta.env.VITE_SELLER_PORTAL_URL || 'https://seller.kuraliupdates.com/',
      delivery: import.meta.env.VITE_DELIVERY_PORTAL_URL || 'https://delivery.kuraliupdates.com/',
      professional: import.meta.env.VITE_DAILY_HELP_PORTAL_URL || 'https://dailyhelp.kuraliupdates.com/',
      admin: import.meta.env.VITE_ADMIN_PORTAL_URL || 'https://admin.kuraliupdates.com/',
    };
    const targetUrl = new URL(portalUrls[targetRole]);
    if (targetUrl.protocol !== 'https:') return;

    // Standalone role portals are separate origins and mount at "/".
    // Keep role-path navigation only when running the legacy monolithic app
    // without a separately configured portal hostname.
    if (targetUrl.origin !== window.location.origin) {
      if (user.isSignedIn) {
        if (!registeredRoles.includes(targetRole)) {
          showToast('This account does not have access to that profile.', 'error');
          return;
        }
        const token = localStorage.getItem('kurali_auth_token');
        if (!token) {
          showToast('Your session has expired. Please sign in again.', 'error');
          return;
        }
        const handoff = await authApi.createPortalHandoff(token, targetRole);
        if (!handoff) {
          showToast('Could not securely open that profile. Please try again.', 'error');
          return;
        }
        // Put the one-time code in the URL fragment so it is not sent in HTTP requests or Referer headers.
        targetUrl.hash = new URLSearchParams({ sso_code: handoff.code }).toString();
      }
      window.location.assign(targetUrl.toString());
      return;
    }

    setRole(targetRole);
    const nextPath = pathForRole(targetRole);
    if (window.location.pathname !== nextPath) {
      window.history.pushState({}, '', nextPath);
      window.dispatchEvent(new PopStateEvent('popstate'));
    }
  };

  const cartItemCount = cart.reduce((acc, item) => acc + item.quantity, 0);
  const pendingSellersCount = sellers.filter(s => s.status === 'pending').length;
  const availableJobsCount = orders.filter(o => o.status === 'ready_for_pickup').length;
  const isRootAdmin = isRootAdminEmail(user.email);

  const allRoleConfigs: {
    id: UserRole;
    label: string;
    shortLabel: string;
    icon: any;
    color: string;
    badge?: number;
  }[] = [
    { id: 'buyer', label: 'Buyer', shortLabel: 'Buyer', icon: ShoppingBag, color: 'text-amber-600' },
    { id: 'seller', label: 'Seller Portal', shortLabel: 'Seller', icon: Store, color: 'text-blue-600', badge: currentSeller?.status === 'pending' ? 1 : undefined },
    { id: 'delivery', label: 'Delivery Agent', shortLabel: 'Rider', icon: Bike, color: 'text-emerald-600', badge: availableJobsCount > 0 ? availableJobsCount : undefined },
    { id: 'professional', label: 'Daily Help', shortLabel: 'Daily Help', icon: Home, color: 'text-orange-600' },
    { id: 'admin', label: 'Admin Desk', shortLabel: 'Admin', icon: ShieldCheck, color: 'text-purple-600', badge: pendingSellersCount > 0 ? pendingSellersCount : undefined },
  ];

  const roleConfigs = allRoleConfigs.filter(item =>
    registeredRoles.includes(item.id) && (item.id !== 'admin' || isRootAdmin)
  );

  return (
    <header className="sticky top-0 z-[100] bg-white/95 backdrop-blur-md border-b border-slate-200 shadow-xs w-full max-w-full overflow-visible">
      <div className="max-w-7xl mx-auto px-3 sm:px-4 py-2.5 sm:py-3">
        <div className="flex items-center justify-between gap-2 sm:gap-3">
          <div className="flex items-center gap-2 sm:gap-3 min-w-0">
            <div onClick={() => selectRole('buyer')} className="cursor-pointer flex items-center gap-2 group shrink-0">
              <div className="w-9 h-9 sm:w-10 sm:h-10 rounded-xl bg-gradient-to-tr from-amber-500 to-orange-500 flex items-center justify-center text-white shadow-md group-hover:scale-105 transition-transform shrink-0">
                <Store className="w-5 h-5 sm:w-6 sm:h-6" />
              </div>
              <div className="min-w-0">
                <span className="font-black text-sm sm:text-base tracking-tight text-slate-900 block leading-tight truncate">
                  Kurali<span className="text-amber-600">Updates</span>
                </span>
                <span className="text-[10px] text-slate-500 font-semibold uppercase tracking-wider block">
                  Bazaar &bull; ਕੁਰਾਲੀ
                </span>
              </div>
            </div>
          </div>



          <div className="flex items-center gap-1.5 sm:gap-2 shrink-0">
            {!isCartOpen && user.isSignedIn && roleConfigs.length > 0 ? (
              <div className="hidden sm:flex bg-slate-100 p-1 rounded-xl items-center gap-1 border border-slate-200/80">
                {roleConfigs.map(item => {
                  const Icon = item.icon;
                  const isActive = role === item.id;
                  return (
                    <button
                      key={item.id}
                      onClick={() => selectRole(item.id)}
                      className={`relative flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-semibold transition-all cursor-pointer ${
                        isActive
                          ? 'bg-white text-slate-900 shadow-xs'
                          : 'text-slate-600 hover:text-slate-900 hover:bg-white/50'
                      }`}
                    >
                      <Icon className={`w-3.5 h-3.5 ${item.color}`} />
                      <span className="hidden lg:inline">{item.label}</span>
                      <span className="lg:hidden">{item.shortLabel}</span>
                      {item.badge !== undefined && (
                        <span className="ml-0.5 px-1.5 py-0.2 bg-rose-500 text-white text-[10px] font-bold rounded-full">{item.badge}</span>
                      )}
                    </button>
                  );
                })}
              </div>
            ) : !isCartOpen && user.role === 'seller' ? (
              <div className="hidden sm:flex items-center gap-2 bg-blue-50 px-3 py-1.5 rounded-xl border border-blue-200">
                <Store className="w-4 h-4 text-blue-600" />
                <span className="text-xs font-bold text-blue-900">Merchant Portal</span>
                <button onClick={() => selectRole(role === 'seller' ? 'buyer' : 'seller')} className="ml-1 px-2 py-0.5 rounded-lg bg-white text-blue-700 hover:bg-blue-100 border border-blue-200 text-[11px] font-semibold cursor-pointer">
                  {role === 'seller' ? 'View Storefront' : 'Back to Dashboard'}
                </button>
              </div>
            ) : !isCartOpen && user.role === 'delivery' ? (
              <div className="hidden sm:flex items-center gap-1.5 bg-emerald-50 px-3 py-1.5 rounded-xl border border-emerald-200">
                <Bike className="w-4 h-4 text-emerald-600" />
                <span className="text-xs font-bold text-emerald-900">Delivery Fleet</span>
                {availableJobsCount > 0 && <span className="px-1.5 py-0.2 bg-emerald-600 text-white text-[10px] font-bold rounded-full">{availableJobsCount}</span>}
              </div>
            ) : null}

            {role === 'buyer' && user.isSignedIn && (
              <div className="relative">
                <button type="button" onClick={() => {
                  const opening = !isAddressMenuOpen;
                  setIsAddressMenuOpen(opening);
                  if (opening) {
                    setAddressLoading(true);
                    void refreshBuyerAddresses().finally(() => setAddressLoading(false));
                  }
                }}
                  aria-label="Switch delivery address" aria-expanded={isAddressMenuOpen}
                  className="flex max-w-[116px] items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-2 py-2 text-left text-slate-700 shadow-xs hover:border-amber-300 hover:bg-amber-50 sm:max-w-[170px]">
                  <MapPin className="h-4 w-4 shrink-0 text-amber-600" />
                  <span className="min-w-0">
                    <span className="block text-[9px] font-semibold uppercase leading-tight text-slate-400">Deliver to</span>
                    <span className="block truncate text-[11px] font-extrabold leading-tight">{activeAddress?.label || 'Add address'}</span>
                  </span>
                  <ChevronDown className="h-3 w-3 shrink-0 text-slate-400" />
                </button>
                {isAddressMenuOpen && (
                  <div className="fixed right-3 top-[68px] z-[200] max-h-[min(70dvh,480px)] w-[min(calc(100vw-1.5rem),340px)] overflow-y-auto rounded-2xl border border-slate-200 bg-white p-2 shadow-2xl sm:absolute sm:right-0 sm:top-full sm:mt-2 sm:max-h-[min(70vh,480px)] sm:w-[min(88vw,340px)]">
                    <p className="px-2 pb-2 pt-1 text-xs font-black text-slate-900">Choose delivery address</p>
                    {addressLoading && savedAddresses.length === 0 ? <p className="px-2 py-3 text-xs text-slate-500">Loading saved addresses...</p> : savedAddresses.length ? savedAddresses.map(address => (
                      <button key={address.id} type="button" disabled={addressBusy || address.isDefault}
                        onClick={() => void chooseAddress(address.id)}
                        className="flex w-full items-start gap-2 rounded-xl px-2.5 py-2.5 text-left hover:bg-slate-50 disabled:cursor-default">
                        <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
                        <span className="min-w-0 flex-1">
                          <span className="flex items-center gap-1.5 text-xs font-extrabold text-slate-800">{address.label}{address.isDefault && <span className="rounded-full bg-emerald-50 px-1.5 py-0.5 text-[9px] font-bold text-emerald-700">Selected</span>}</span>
                          <span className="mt-0.5 block line-clamp-2 text-[10px] text-slate-500">{address.formattedAddress || address.addressLine1}{address.landmark ? ' · ' + address.landmark : ''}</span>
                        </span>
                        {address.isDefault && <Check className="h-4 w-4 shrink-0 text-emerald-600" />}
                      </button>
                    )) : <p className="px-2 py-3 text-xs text-slate-500">No saved addresses yet. Add one in My Account → My addresses.</p>}
                    <a href="/account" onClick={() => setIsAddressMenuOpen(false)} className="mt-1 block border-t border-slate-100 px-2.5 py-2.5 text-xs font-bold text-amber-700">Manage addresses</a>
                  </div>
                )}
              </div>
            )}

            <button
              onClick={() => setIsCartOpen(true)}
              className="relative flex items-center gap-1.5 bg-gradient-to-r from-amber-500 to-orange-500 hover:from-amber-600 hover:to-orange-600 text-white px-2.5 sm:px-3.5 py-2 rounded-xl font-bold text-xs shadow-xs transition-all cursor-pointer shrink-0"
            >
              <ShoppingBag className="w-4 h-4" />
              <span className="hidden sm:inline">Cart</span>
              <span className="bg-white/20 text-white px-1.5 py-0.2 rounded-md text-[10px] sm:text-[11px] font-bold">{cartItemCount}</span>
            </button>

            {user.isSignedIn ? (
              <div className="flex items-center gap-1.5 sm:gap-2 shrink-0">
                <div className="relative shrink-0">
                  <button onClick={() => setIsProfileDropdownOpen(!isProfileDropdownOpen)} className="flex items-center gap-1.5 p-1 sm:px-2 sm:py-1 rounded-xl hover:bg-slate-100 transition-colors border border-transparent hover:border-slate-200 cursor-pointer">
                    <img src={user.avatarUrl} alt={user.name} className="w-8 h-8 rounded-full border border-amber-300 object-cover" />
                    <span className="hidden md:inline text-xs font-bold text-slate-800 truncate max-w-[90px]">{user.name.split(' ')[0]}</span>
                    <ChevronDown className="w-3 h-3 text-slate-400 hidden sm:inline" />
                  </button>

                  {isProfileDropdownOpen && (
                    <div className="absolute right-0 mt-2 w-64 bg-white border border-slate-200 rounded-2xl shadow-2xl py-2 z-50 animate-in fade-in">
                      <div className="px-4 py-3 border-b border-slate-100">
                        <p className="text-sm font-black text-slate-900">{user.name}</p>
                      </div>
                      <div className="py-2 px-4 space-y-1.5 text-xs text-slate-700">
                        {(user.role === 'buyer' || user.isSignedIn) && (
                          <a href="/account" onClick={() => setIsProfileDropdownOpen(false)} className="w-full text-left py-1 text-xs text-slate-700 hover:text-amber-700 flex items-center gap-1.5 font-bold">
                            <User className="w-4 h-4 text-amber-600" /> My Account
                          </a>
                        )}
                        {user.isSignedIn && !registeredRoles.includes('delivery') && (
                          <a href="/register/delivery" onClick={() => setIsProfileDropdownOpen(false)}
                            className="w-full text-left py-1 text-xs text-emerald-700 hover:text-emerald-900 flex items-center gap-1.5 font-bold">
                            <Bike className="w-4 h-4 text-emerald-600" /> Apply as Delivery Partner
                          </a>
                        )}
                        {isRootAdmin && (
                          <button
                            onClick={() => {
                              selectRole('admin');
                              setIsProfileDropdownOpen(false);
                            }}
                            className="w-full text-left py-1 text-xs text-purple-700 hover:text-purple-900 flex items-center gap-1.5 font-bold cursor-pointer"
                          >
                            <ShieldCheck className="w-4 h-4 text-purple-600" /> Open Root Admin Desk
                          </button>
                        )}
                      </div>
                      <div className="border-t border-slate-100 pt-1">
                        <button
                          onClick={() => {
                            logout();
                            setIsProfileDropdownOpen(false);
                          }}
                          className="w-full text-left px-4 py-2 text-xs text-rose-600 hover:bg-rose-50 flex items-center gap-2 font-medium cursor-pointer"
                        >
                          <LogOut className="w-4 h-4" /> Sign Out
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            ) : (
              <button onClick={() => setIsGmailAuthOpen(true)} className="flex items-center gap-1.5 bg-slate-900 hover:bg-black text-white px-2.5 sm:px-3.5 py-2 rounded-xl font-bold text-xs shadow-xs transition-all cursor-pointer shrink-0">
                <svg className="w-3.5 h-3.5" viewBox="0 0 24 24">
                  <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"/>
                  <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98-.66-1.98-1.06-3.71-1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"/>
                  <path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z"/>
                  <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z"/>
                </svg>
                <span className="hidden sm:inline">Sign In / Register</span>
                <span className="sm:hidden">Sign In</span>
              </button>
            )}
          </div>
        </div>

        {role === 'buyer' && !isCartOpen && (
          <div className="relative mt-3">
            <form onSubmit={event => { event.preventDefault(); setIsSearchFocused(false); }}
              className="flex min-h-11 items-center gap-2 rounded-2xl border border-slate-200 bg-slate-50 px-3 transition focus-within:border-amber-400 focus-within:bg-white focus-within:ring-2 focus-within:ring-amber-100">
              <Search className="h-4 w-4 shrink-0 text-amber-600" />
              <input value={searchQuery || ''} onChange={event => setSearchQuery(event.target.value)}
                onFocus={() => setIsSearchFocused(true)} onKeyDown={event => { if (event.key === 'Escape') setIsSearchFocused(false); }}
                placeholder="Search groceries, fruits, dairy and more…" aria-label="Search products"
                aria-expanded={isSearchFocused && Boolean(searchQuery?.trim())} aria-controls="buyer-search-suggestions"
                className="min-w-0 flex-1 bg-transparent py-2 text-sm font-medium text-slate-800 outline-none placeholder:text-slate-400" />
              {searchQuery?.trim() && <button type="button" onClick={() => setSearchQuery('')} aria-label="Clear search" className="rounded-full p-1 text-slate-400 hover:bg-slate-200 hover:text-slate-700"><X className="h-4 w-4" /></button>}
              <span className="hidden shrink-0 text-[10px] font-semibold text-slate-400 sm:inline">Kurali stores</span>
            </form>
            {isSearchFocused && Boolean(searchQuery?.trim()) && (() => {
              const query = searchQuery.trim().toLowerCase();
              const matches = products.filter(product => [product.title, product.category, product.sellerName, ...(product.tags || [])].some(value => String(value || '').toLowerCase().includes(query))).slice(0, 5);
              const categoryMatches = Array.from(new Set(products.map(product => product.category))).filter(category => category.toLowerCase().includes(query)).slice(0, 3);
              return (
                <div id="buyer-search-suggestions" role="listbox" className="absolute left-0 right-0 top-full z-[220] mt-2 overflow-hidden rounded-2xl border border-slate-200 bg-white p-2 shadow-2xl">
                  {matches.length === 0 && categoryMatches.length === 0 ? <p className="px-3 py-3 text-xs text-slate-500">No quick matches. Press Enter to search the full catalogue.</p> : (
                    <>
                      {categoryMatches.map(category => <button key={category} type="button" role="option" onClick={() => { setSelectedCategory(category); setSearchQuery(''); setIsSearchFocused(false); }} className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-bold text-amber-800 hover:bg-amber-50"><span>▦</span> Browse {category}</button>)}
                      {matches.map(product => <button key={product.id} type="button" role="option" onClick={() => { setSearchQuery(product.title); setIsSearchFocused(false); }} className="flex w-full items-center justify-between gap-3 rounded-xl px-3 py-2 text-left hover:bg-slate-50"><span className="min-w-0"><span className="block truncate text-xs font-bold text-slate-800">{product.title}</span><span className="block truncate text-[10px] text-slate-500">{product.category} · {product.sellerName}</span></span><span className="shrink-0 text-xs font-extrabold text-slate-900">₹{Math.round(product.sellerPrice * (1 - product.additionalDiscountPercent / 100))}</span></button>)}
                    </>
                  )}
                  <button type="button" onClick={() => setIsSearchFocused(false)} className="mt-1 w-full rounded-lg border-t border-slate-100 px-3 py-2 text-left text-[10px] font-bold text-slate-500">Close suggestions · press Enter to see all results</button>
                </div>
              );
            })()}
            <div className="mt-2 flex items-center gap-2 overflow-x-auto pb-0.5 scrollbar-none">
              <span className="shrink-0 text-[10px] font-bold uppercase tracking-wide text-slate-400">Quick picks</span>
              {['Vegetables', 'Dairy', 'Snacks', 'Grocery'].map(category => <button key={category} type="button" onClick={() => { const match = Array.from(new Set(products.map(product => product.category))).find(value => value.toLowerCase().includes(category.toLowerCase())); if (match) { setSelectedCategory(match); setSearchQuery(''); } else setSearchQuery(category); }} className="shrink-0 rounded-full border border-slate-200 bg-white px-3 py-1 text-[10px] font-semibold text-slate-600 hover:border-amber-300 hover:bg-amber-50 hover:text-amber-800">{category}</button>)}
            </div>
          </div>
        )}
      </div>

      <div className="sm:hidden px-3 pb-2 pt-0.5 border-t border-slate-100 bg-white">
        {!isCartOpen && user.isSignedIn && roleConfigs.length > 0 ? (
          <div className={`grid ${roleConfigs.length === 5 ? 'grid-cols-5' : roleConfigs.length === 4 ? 'grid-cols-4' : 'grid-cols-3'} gap-1 p-1 bg-slate-100 rounded-xl border border-slate-200/80`}>
            {roleConfigs.map(item => {
              const Icon = item.icon;
              const isActive = role === item.id;
              return (
                <button
                  key={item.id}
                  onClick={() => selectRole(item.id)}
                  className={`relative flex flex-col items-center justify-center py-1.5 px-1 rounded-lg text-[10px] font-bold transition-all cursor-pointer ${
                    isActive ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  <Icon className={`w-3.5 h-3.5 ${item.color}`} />
                  <span className="truncate max-w-full mt-0.5 leading-tight">{item.shortLabel}</span>
                  {item.badge !== undefined && <span className="absolute top-1 right-1.5 w-2 h-2 rounded-full bg-rose-500 animate-pulse"></span>}
                </button>
              );
            })}
          </div>
        ) : !isCartOpen && user.role === 'seller' ? (
          <div className="flex items-center justify-between p-1.5 bg-blue-50 rounded-xl border border-blue-200 text-xs">
            <span className="font-bold text-blue-900 flex items-center gap-1.5"><Store className="w-3.5 h-3.5 text-blue-600" /> Merchant Portal</span>
            <button onClick={() => selectRole(role === 'seller' ? 'buyer' : 'seller')} className="px-2 py-1 bg-white text-blue-700 font-bold rounded-lg border border-blue-200 text-[11px] cursor-pointer">
              {role === 'seller' ? 'View Storefront' : 'Back to Dashboard'}
            </button>
          </div>
        ) : !isCartOpen && user.role === 'delivery' ? (
          <div className="flex items-center justify-between p-1.5 bg-emerald-50 rounded-xl border border-emerald-200 text-xs">
            <span className="font-bold text-emerald-900 flex items-center gap-1.5"><Bike className="w-3.5 h-3.5 text-emerald-600" /> Delivery Fleet Partner</span>
            {availableJobsCount > 0 && <span className="px-2 py-0.5 bg-emerald-600 text-white font-bold rounded-full text-[10px]">{availableJobsCount} Jobs Active</span>}
          </div>
        ) : null}
      </div>
    </header>
  );
};
