import {installSecureApiFetch} from '../../../src/services/http/secureApiFetch';
import React from 'react';
import { createRoot } from 'react-dom/client';
import { DailyHelpProfessionalDashboard } from '../../../src/features/daily-help/DailyHelpPortal';
import '../../../src/index.css';

installSecureApiFetch();
createRoot(document.getElementById('root')!).render(<main className="p-3"><DailyHelpProfessionalDashboard /></main>);
