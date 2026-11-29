import React from 'react';
import { FileText, MessageSquare, Package, Percent, PlusCircle, RefreshCw, ShoppingBag, Store, Wallet } from 'lucide-react';

export type SellerWorkspaceTab =
  | 'overview' | 'inventory' | 'orders' | 'add' | 'discounts'
  | 'chats' | 'payments' | 'returns' | 'complaints' | 'purchase';

type Props = {
  activeTab: SellerWorkspaceTab;
  onChange: (tab: SellerWorkspaceTab) => void;
  orderCount: number;
  productCount: number;
  chatCount: number;
  isEditing: boolean;
};

export const SellerWorkspaceNavigation: React.FC<Props> = ({
  activeTab, onChange, orderCount, productCount, chatCount, isEditing,
}) => {
  const items = [
    { id: 'overview', label: 'Home', count: undefined, icon: Store },
    { id: 'orders', label: 'Orders', count: orderCount, icon: ShoppingBag },
    { id: 'inventory', label: 'Products', count: productCount, icon: Package },
    { id: 'returns', label: 'Returns', count: undefined, icon: RefreshCw },
    { id: 'complaints', label: 'Complaints', count: undefined, icon: MessageSquare },
    { id: 'purchase', label: 'Purchase bills', count: undefined, icon: FileText },
    { id: 'chats', label: 'Bargaining', count: chatCount, icon: MessageSquare },
    { id: 'add', label: isEditing ? 'Edit product' : 'Add product', count: undefined, icon: PlusCircle },
    { id: 'discounts', label: 'Discounts', count: undefined, icon: Percent },
    { id: 'payments', label: 'Payments', count: undefined, icon: Wallet },
  ] as const;

  return (
    <nav aria-label="Seller sections" className="space-y-2">
      <label className="block sm:hidden">
        <span className="mb-1 block text-xs font-bold text-slate-600">Go to workspace</span>
        <select
          aria-label="Seller workspace"
          value={activeTab}
          onChange={event => onChange(event.target.value as SellerWorkspaceTab)}
          className="min-h-12 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm font-semibold text-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
        >
          {items.map(item => (
            <option key={item.id} value={item.id}>
              {item.label}{item.count === undefined ? '' : ' (' + item.count + ')'}
            </option>
          ))}
        </select>
      </label>
      <div className="hidden w-full min-w-0 grid-cols-3 gap-2 rounded-2xl border border-slate-200 bg-white p-2 shadow-sm sm:grid lg:grid-cols-5">
        {items.map(({ id, label, count, icon: Icon }) => (
          <button
            key={id}
            type="button"
            aria-current={activeTab === id ? 'page' : undefined}
            onClick={() => onChange(id)}
            className={[
              'flex min-h-11 min-w-0 items-center justify-center gap-2 rounded-xl px-2 py-2 text-center text-xs font-bold leading-tight transition',
              'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600',
              activeTab === id ? 'bg-slate-900 text-white shadow-sm' : 'text-slate-600 hover:bg-slate-100',
            ].join(' ')}
          >
            <Icon aria-hidden="true" className="h-4 w-4 shrink-0" />
            <span className="min-w-0 whitespace-normal break-words">
              {label}{count === undefined ? '' : ' (' + count + ')'}
            </span>
          </button>
        ))}
      </div>
    </nav>
  );
};
