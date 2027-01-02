import React from 'react';
import {createRoot} from 'react-dom/client';
import {SellerDashboard} from '../../../src/features/seller/SellerPortal';
import '../../../src/index.css';
import {installSecureApiFetch} from '../../../src/services/http/secureApiFetch';
installSecureApiFetch();

sessionStorage.setItem('kuraliupdates:seller-workspace:v1', location.search === '?home' ? 'overview' : 'inventory');
createRoot(document.getElementById('root')!).render(<SellerDashboard/>);
