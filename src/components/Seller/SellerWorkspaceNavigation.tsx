import React from 'react';
import { FileText, MessageSquare, Package, Percent, PlusCircle, RefreshCw, ShoppingBag, Store, Wallet, Settings, Receipt } from 'lucide-react';

export type SellerWorkspaceTab =
  | 'overview' | 'inventory' | 'orders' | 'add' | 'discounts'
  | 'chats' | 'payments' | 'returns' | 'complaints' | 'purchase' | 'billing' | 'settings';

type Props = {
  activeTab: SellerWorkspaceTab;
  onChange: (tab: SellerWorkspaceTab) => void;
  orderCount: number;
  complaintCount: number;
  productCount?: number;
  chatCount: number;
  isEditing: boolean;
};

export const SellerWorkspaceNavigation: React.FC<Props> = ({
  activeTab, onChange, orderCount, complaintCount, productCount, chatCount, isEditing,
}) => {
  const sections = [
    { id: 'home', label: 'Home', icon: Store, count: undefined, tabs: [{ id: 'overview', label: 'Overview' }] },
    { id: 'orders', label: 'Orders', icon: ShoppingBag, count: orderCount, tabs: [
      { id: 'orders', label: 'All orders', count: orderCount },
      { id: 'returns', label: 'Returns & refunds' },
    ] },
    { id: 'products', label: 'Products', icon: Package, count: productCount, tabs: [
      { id: 'inventory', label: 'Inventory', count: productCount },
      { id: 'add', label: isEditing ? 'Edit product' : 'Add product' },
      { id: 'purchase', label: 'Purchase bills' },
      { id: 'discounts', label: 'Discounts' },
    ] },
    { id: 'issues', label: 'Customer issues', icon: MessageSquare, count: complaintCount, tabs: [
      { id: 'complaints', label: 'Customer issues', count: complaintCount },
    ] },
    { id: 'store', label: 'Store & support', icon: Settings, count: chatCount, tabs: [
      { id: 'settings', label: 'Store settings' },
      { id: 'billing', label: 'Billing & prepaid' },
      { id: 'payments', label: 'Payments & refunds' },
      { id: 'chats', label: 'Buyer chats', count: chatCount },
    ] },
  ] as const;
  const activeSection = sections.find(section => section.tabs.some(tab => tab.id === activeTab)) || sections[0];
  const activeLabel = activeSection.tabs.find(tab => tab.id === activeTab)?.label || 'Overview';

  return (
    <nav aria-label="Seller sections" className="space-y-2">
      <div className="grid grid-cols-2 gap-2 sm:grid-cols-3 xl:grid-cols-5" role="group" aria-label="Main seller sections">
        {sections.map(({ id, label, icon: Icon, count }) => (
          <button
            key={id}
            type="button"
            aria-current={activeSection.id === id ? 'page' : undefined}
            onClick={() => onChange(sections.find(section => section.id === id)!.tabs[0].id as SellerWorkspaceTab)}
            className={[
              'flex min-h-12 min-w-0 items-center justify-center gap-2 rounded-xl border px-3 py-2 text-xs font-extrabold transition',
              'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600',
              activeSection.id === id ? 'border-slate-900 bg-slate-900 text-white' : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50',
            ].join(' ')}
          >
            <Icon aria-hidden="true" className="h-4 w-4 shrink-0" />
            <span>{label}</span>
            {count !== undefined && count > 0 && <span className={activeSection.id === id ? 'rounded-full bg-white/15 px-2 py-0.5 text-[10px]' : 'rounded-full bg-slate-100 px-2 py-0.5 text-[10px]'}>{count}</span>}
          </button>
        ))}
      </div>
      {activeSection.tabs.length > 1 && (
        <>
          <label className="block sm:hidden">
            <span className="mb-1 block text-xs font-bold text-slate-600">In {activeSection.label}</span>
            <select aria-label={activeSection.label + ' workspace'} value={activeTab} onChange={event => onChange(event.target.value as SellerWorkspaceTab)} className="min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm font-semibold text-slate-800 seller-token-focus">
              {activeSection.tabs.map(tab => <option key={tab.id} value={tab.id}>{tab.label}{'count' in tab && tab.count ? ' (' + tab.count + ')' : ''}</option>)}
            </select>
          </label>
          <div className="hidden flex-wrap gap-2 rounded-xl border border-slate-200 bg-white p-2 sm:flex">
            {activeSection.tabs.map(tab => (
              <button key={tab.id} type="button" aria-current={activeTab === tab.id ? 'page' : undefined} onClick={() => onChange(tab.id as SellerWorkspaceTab)} className={[
                'inline-flex min-h-10 items-center gap-2 rounded-lg px-3 py-2 text-xs font-bold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600',
                activeTab === tab.id ? 'bg-blue-50 text-blue-800' : 'text-slate-600 hover:bg-slate-50',
              ].join(' ')}>
                {tab.id === 'returns' ? <RefreshCw aria-hidden="true" className="h-4 w-4" /> : null}
                {tab.id === 'purchase' ? <FileText aria-hidden="true" className="h-4 w-4" /> : null}
                {tab.id === 'add' ? <PlusCircle aria-hidden="true" className="h-4 w-4" /> : null}
                {tab.id === 'discounts' ? <Percent aria-hidden="true" className="h-4 w-4" /> : null}
                {tab.id === 'payments' ? <Wallet aria-hidden="true" className="h-4 w-4" /> : null}
                {tab.id === 'billing' ? <Receipt aria-hidden="true" className="h-4 w-4" /> : null}
                {tab.id === 'complaints' || tab.id === 'chats' ? <MessageSquare aria-hidden="true" className="h-4 w-4" /> : null}
                {tab.label}{'count' in tab && tab.count ? ' (' + tab.count + ')' : ''}
              </button>
            ))}
          </div>
        </>
      )}
      <p className="sr-only" aria-live="polite">Current workspace: {activeSection.label}, {activeLabel}</p>
    </nav>
  );
};
