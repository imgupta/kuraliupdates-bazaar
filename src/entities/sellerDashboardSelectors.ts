type SellerProductLike = {
  title?: string; category?: string; id?: string; unit?: string; stock?: number | string;
};

type SellerOrderLike = {
  status?: string; orderId?: string; buyerName?: string; deliveryAddress?: string;
};

export type SellerInventoryFilter = 'ALL' | 'IN_STOCK' | 'LOW' | 'OUT';

export const filterSellerProducts = <T extends SellerProductLike>(
  products: T[],
  query: string,
  stockFilter: SellerInventoryFilter,
): T[] => {
  const normalizedQuery = query.trim().toLowerCase();
  return products.filter(product => {
    const matchesQuery = !normalizedQuery || [
      product.title, product.category, product.id, product.unit,
    ].some(value => String(value || '').toLowerCase().includes(normalizedQuery));
    const stock = Number(product.stock || 0);
    const matchesStock = stockFilter === 'ALL'
      || (stockFilter === 'IN_STOCK' && stock > 5)
      || (stockFilter === 'LOW' && stock > 0 && stock <= 5)
      || (stockFilter === 'OUT' && stock <= 0);
    return matchesQuery && matchesStock;
  });
};

export const filterSellerOrders = <T extends SellerOrderLike>(
  orders: T[],
  query: string,
  statusFilter: string,
): T[] => {
  const normalizedQuery = query.trim().toLowerCase();
  return orders.filter(order => {
    const status = String(order.status || '').toUpperCase();
    const matchesStatus = statusFilter === 'ALL' || status === statusFilter;
    const matchesQuery = !normalizedQuery || [
      order.orderId, order.buyerName, order.deliveryAddress,
    ].some(value => String(value || '').toLowerCase().includes(normalizedQuery));
    return matchesStatus && matchesQuery;
  });
};

export const sellerOrderBuckets = <T extends SellerOrderLike>(orders: T[]) => ({
  completed: orders.filter(order => ['DELIVERED', 'COMPLETED'].includes(String(order.status || '').toUpperCase())),
  incoming: orders.filter(order => !['DELIVERED', 'COMPLETED', 'CANCELLED'].includes(String(order.status || '').toUpperCase())),
  awaitingAcceptance: orders.filter(order => String(order.status || '').toUpperCase() === 'PLACED'),
  awaitingPickup: orders.filter(order => String(order.status || '').toUpperCase() === 'ACCEPTED_BY_SELLER'),
  readyForPickup: orders.filter(order => String(order.status || '').toUpperCase() === 'READY_FOR_PICKUP'),
});

export const sellerStockBuckets = <T extends SellerProductLike>(products: T[]) => ({
  lowStock: products.filter(product => Number(product.stock) > 0 && Number(product.stock) <= 5),
  outOfStock: products.filter(product => Number(product.stock) <= 0),
});
