import React from 'react';
import { createRoot } from 'react-dom/client';
import { AdminComplaintsTab } from '../../../src/features/admin/AdminComplaintsTab';
import '../../../src/index.css';

createRoot(document.getElementById('root')!).render(<main className="p-3"><AdminComplaintsTab /></main>);
