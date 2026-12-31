import React from 'react';
import { createRoot } from 'react-dom/client';
import { DailyHelpProfessionalDashboard } from '../../../src/features/daily-help/DailyHelpPortal';
import '../../../src/index.css';

createRoot(document.getElementById('root')!).render(<main className="p-3"><DailyHelpProfessionalDashboard /></main>);
