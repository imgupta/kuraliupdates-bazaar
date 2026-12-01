import React from 'react';

export const SellerOverviewWorkspace = React.lazy(() =>
  import('../../../components/Seller/SellerOverviewWorkspace').then(module => ({ default: module.SellerOverviewWorkspace })),
);
export const SellerOrdersWorkspace = React.lazy(() =>
  import('../../../components/Seller/SellerOrdersWorkspace').then(module => ({ default: module.SellerOrdersWorkspace })),
);
export const SellerInventoryWorkspace = React.lazy(() =>
  import('../../../components/Seller/SellerInventoryWorkspace').then(module => ({ default: module.SellerInventoryWorkspace })),
);
export const SellerPaymentWorkspace = React.lazy(() =>
  import('../../../components/Seller/SellerPaymentWorkspace').then(module => ({ default: module.SellerPaymentWorkspace })),
);
export const SellerReturnsWorkspace = React.lazy(() =>
  import('../../../components/Seller/SellerReturnsWorkspace').then(module => ({ default: module.SellerReturnsWorkspace })),
);
export const SellerComplaintsWorkspace = React.lazy(() =>
  import('../../../components/Seller/SellerComplaintsWorkspace').then(module => ({ default: module.SellerComplaintsWorkspace })),
);
export const SellerPurchaseInvoiceWorkspace = React.lazy(() =>
  import('../../../components/Seller/SellerPurchaseInvoiceWorkspace').then(module => ({ default: module.SellerPurchaseInvoiceWorkspace })),
);
export const SellerBillingWorkspace = React.lazy(() =>
  import('../../../components/Seller/SellerBillingWorkspace').then(module => ({ default: module.SellerBillingWorkspace })),
);

export const SellerWorkspaceLoading: React.FC = () => (
  <div role="status" aria-live="polite" className="rounded-2xl border border-slate-200 bg-white p-6 text-sm text-slate-600">
    Loading workspace…
  </div>
);
