import React from 'react';
import { createRoot } from 'react-dom/client';
import { AdminDiagnosticsTab } from '../../../src/features/admin/AdminDiagnosticsTab';
import '../../../src/index.css';

createRoot(document.getElementById('root')!).render(<main className="p-3"><AdminDiagnosticsTab /></main>);
