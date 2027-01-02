import React from 'react';
import { createRoot } from 'react-dom/client';
import { DeliveryDashboard } from '../../../src/features/delivery/DeliveryPortal';
import '../../../src/index.css';

createRoot(document.getElementById('root')!).render(<main className="p-3"><DeliveryDashboard /></main>);
