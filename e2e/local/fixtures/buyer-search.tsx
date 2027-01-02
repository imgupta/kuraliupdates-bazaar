import React, { useState } from 'react';
import { createRoot } from 'react-dom/client';
import { BuyerDiscoveryHeader } from '../../../src/features/buyer-catalogue/ui/BuyerHome';
import '../../../src/index.css';

const products = Array.from({ length: 8 }, (_, i) => ({
  id: String(i), title: 'Milk ' + i, category: 'Dairy', sellerName: 'Market ' + i,
  sellerId: 'shop' + i, sellerLocality: 'Kurali', sellerDistanceKm: 1, sellerRating: 4,
  description: '', image: '', mrp: 30, sellerPrice: 28, additionalDiscountPercent: 0,
  stock: i, unit: '500 ml', tags: [],
}));

function Fixture() {
  const [query, setQuery] = useState('');
  const [mode, setMode] = useState<'shop' | 'daily-help'>(location.search ? 'daily-help' : 'shop');
  return <main className="px-4">
    <BuyerDiscoveryHeader onModeChange={setMode} products={products} mode={mode}
      searchQuery={query} setSearchQuery={setQuery} />
    <button type="button">Next</button>
  </main>;
}
createRoot(document.getElementById('root')!).render(<Fixture />);
