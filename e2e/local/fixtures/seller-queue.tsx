import React, { useState } from 'react';
import { createRoot } from 'react-dom/client';
import { SellerOverviewWorkspace } from '../../../src/components/Seller/SellerOverviewWorkspace';
import { SellerOrdersWorkspace } from '../../../src/components/Seller/SellerOrdersWorkspace';
import { filterSellerOrders, sellerOrderBuckets } from '../../../src/entities/sellerDashboardSelectors';
import '../../../src/index.css';

const orders = ['ACCEPTED_BY_SELLER', 'PLACED', 'READY_FOR_PICKUP', 'DELIVERED', 'CANCELLED', 'ACCEPTED_BY_SELLER']
  .map((status, i) => ({ status, orderId: 'DEMO-' + i, buyerName: 'Sample', totalAmount: 80, items: [] }));
const buckets = sellerOrderBuckets(orders);
const unavailable = (): never => { throw new Error('Unexpected transaction'); };

function Fixture() {
  const [status, setStatus] = useState('ALL');
  const [query, setQuery] = useState('stale');
  const [overview, setOverview] = useState(true);
  return <main className="seller-experience p-4">
    {overview ? <SellerOverviewWorkspace preparing={buckets.awaitingPickup} awaitingAcceptance={buckets.awaitingAcceptance}
      awaitingPickup={buckets.readyForPickup} lowStockProducts={[]} outOfStockProducts={[]}
      onNavigate={() => setOverview(false)} onEditProduct={unavailable}
      onFilterOrders={(value, search = '') => { setQuery(search); setStatus(value); setOverview(false); }} />
    : <SellerOrdersWorkspace incomingOrders={buckets.incoming} completedOrders={buckets.completed}
      filteredOrders={filterSellerOrders(orders, query, status)} sellerPayments={[]} orderSearch={query}
      orderStatusFilter={status} onStatusChange={setStatus} onSearchChange={setQuery}
      canAdvanceOrders={true} orderActionBusy={null} paymentActionBusy={null} adjustmentActionBusy={null} orderAdjustments={[]}
      onAdvanceOrder={unavailable} onDecidePayment={unavailable} onMarkUnavailable={unavailable}
      onRevealRefund={unavailable} onStartRefund={unavailable} onCompleteRefund={unavailable} onFailRefund={unavailable} />}
  </main>;
}
createRoot(document.getElementById('root')!).render(<Fixture />);
