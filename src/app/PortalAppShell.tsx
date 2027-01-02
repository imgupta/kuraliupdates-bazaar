import React, { lazy, Suspense, useEffect, useState } from 'react';
import { AppProvider, useApp } from '../context/AppContext';
import { Header } from '../components/Header';
import { Toast } from '../shared/ui/Toast';
const AuthPageV2 = lazy(() => import('../components/Auth/AuthPageV2').then(module => ({ default: module.AuthPageV2 })));
const BuyerRegistrationPage = lazy(() => import('../components/Auth/BuyerRegistrationPage').then(module => ({ default: module.BuyerRegistrationPage })));
const BuyerAccountPage = lazy(() => import('../features/buyer-account/ui/BuyerAccountPage').then(module => ({ default: module.BuyerAccountPage })));
import { resolvePortalRoute } from './routing/routeConfig';
import { buildPortalRedirectUrl } from './routing/portalRedirect';
import { authorizeRoleRoute } from './routing/roleRouteAccess';
import type { UserRole } from '../types';

const PORTAL_URLS: Partial<Record<UserRole, string | undefined>> = {
  buyer: import.meta.env.VITE_BUYER_PORTAL_URL,
  seller: import.meta.env.VITE_SELLER_PORTAL_URL,
  delivery: import.meta.env.VITE_DELIVERY_PORTAL_URL,
  professional: import.meta.env.VITE_DAILY_HELP_PORTAL_URL,
  admin: import.meta.env.VITE_ADMIN_PORTAL_URL,
};
import { CheckCircle2, AlertCircle, Info } from 'lucide-react';

export interface PortalAppShellProps {
  portalRole?: UserRole;
  Dashboard: React.ComponentType<any>;
}

const MainLayout: React.FC<{ Dashboard: React.ComponentType<any> }> = ({ Dashboard }) => {
  const { role, toast } = useApp();
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState('All Categories');

  return (
    <div className="ku-ui-portal min-h-screen max-w-full overflow-x-hidden flex flex-col">
      <Header searchQuery={searchQuery} setSearchQuery={setSearchQuery} selectedCategory={selectedCategory} setSelectedCategory={setSelectedCategory} />
      <main className="min-w-0 flex-1 w-full max-w-7xl mx-auto overflow-x-clip px-3 py-4 sm:px-4 sm:py-6">
        <Dashboard role={role} searchQuery={searchQuery} setSearchQuery={setSearchQuery} selectedCategory={selectedCategory} setSelectedCategory={setSelectedCategory} />
      </main>
      {toast && (
        <div className={`pointer-events-none fixed inset-x-3 z-[90] sm:left-auto sm:right-5 sm:max-w-sm ${role === 'buyer' ? 'bottom-[calc(env(safe-area-inset-bottom)+9rem)]' : 'bottom-[calc(env(safe-area-inset-bottom)+1.25rem)]'}`}>
          <Toast
            message={toast.message}
            tone={toast.type}
            icon={toast.type === 'success' ? <CheckCircle2 className="h-4 w-4" /> : toast.type === 'error' ? <AlertCircle className="h-4 w-4" /> : <Info className="h-4 w-4" />}
          />
        </div>
      )}
      <footer className="ku-ui-portal-footer mt-auto border-t py-3 text-center text-[11px]">&copy; 2026 kuraliupdates.com</footer>
    </div>
  );
};

const PortalRouteLoading: React.FC = () => (
  <main className="min-h-screen flex items-center justify-center bg-slate-50 p-6">
    <p role="status" aria-live="polite" className="text-sm font-semibold text-slate-600">Loading secure portal…</p>
  </main>
);

const AccessDenied: React.FC = () => (
  <main className="min-h-screen flex items-center justify-center bg-slate-50 p-6">
    <section className="max-w-md rounded-2xl border border-slate-200 bg-white p-6 text-center shadow-sm">
      <h1 className="text-lg font-black text-slate-900">Portal access restricted</h1>
      <p className="mt-2 text-sm text-slate-600">This account is not authorized for that portal. Sign in with an account that has the required role.</p>
      <a href="/" className="mt-5 inline-flex rounded-xl bg-slate-900 px-4 py-2 text-sm font-bold text-white">Return to home</a>
    </section>
  </main>
);

const RootNavigation: React.FC<PortalAppShellProps> = ({ portalRole, Dashboard }) => {
  const { user, role, setRole, registeredRoles, authInitializing } = useApp();
  const [pathname, setPathname] = useState(() => window.location.pathname);
  const route = resolvePortalRoute(pathname, portalRole);
  const dashboardRole = route.kind === 'role-dashboard' ? route.role : null;
  const dashboardAccess = dashboardRole
    ? portalRole && dashboardRole !== portalRole
      ? { allowed: false, reason: 'portal-mismatch' as const }
      : authorizeRoleRoute(dashboardRole, { isSignedIn: user.isSignedIn, registeredRoles, isAdmin: Boolean(user.isAdmin) })
    : null;
  const redirectRole = portalRole
    ? dashboardRole && dashboardRole !== portalRole
      ? dashboardRole
      : user.isSignedIn && !registeredRoles.includes(portalRole) && role !== portalRole
        ? role
        : null
    : null;
  const redirectUrl = redirectRole
    ? buildPortalRedirectUrl(redirectRole, window.location.href, PORTAL_URLS)
    : null;

  useEffect(() => {
    const syncPathname = () => setPathname(window.location.pathname);
    window.addEventListener('popstate', syncPathname);
    return () => window.removeEventListener('popstate', syncPathname);
  }, []);

  useEffect(() => {
    if (redirectUrl) window.location.replace(redirectUrl);
  }, [redirectUrl]);

  useEffect(() => {
    if (dashboardRole && dashboardAccess?.allowed && role !== dashboardRole) setRole(dashboardRole);
  }, [dashboardRole, dashboardAccess?.allowed, role, setRole]);

  if (authInitializing) {
    return <main className="min-h-screen flex items-center justify-center bg-slate-50 p-6"><p role="status" aria-live="polite" className="text-sm font-semibold text-slate-600">Securely opening your profile…</p></main>;
  }

  switch (route.kind) {
    case 'register':
      return <Suspense fallback={<PortalRouteLoading />}><AuthPageV2 registrationRole={route.role} /></Suspense>;
    case 'register-buyer':
      return <Suspense fallback={<PortalRouteLoading />}><BuyerRegistrationPage /></Suspense>;
    case 'account':
      return <Suspense fallback={<PortalRouteLoading />}>{user.isSignedIn ? <BuyerAccountPage /> : <AuthPageV2 loginRole="BUYER" />}</Suspense>;
    case 'role-dashboard':
      if (redirectUrl) return <main className="min-h-screen flex items-center justify-center bg-slate-50 p-6"><p role="status" aria-live="polite" className="text-sm font-semibold text-slate-600">Opening your authorized portal…</p></main>;
      if (dashboardAccess?.allowed) return <MainLayout Dashboard={Dashboard} />;
      if (dashboardAccess?.reason === 'authentication-required') return <Suspense fallback={<PortalRouteLoading />}><AuthPageV2 loginRole={route.role.toUpperCase()} /></Suspense>;
      return <AccessDenied />;
    case 'home':
    default:
      return user.isSignedIn ? <MainLayout Dashboard={Dashboard} /> : <Suspense fallback={<PortalRouteLoading />}><AuthPageV2 /></Suspense>;
  }
};

export const PortalAppShell: React.FC<PortalAppShellProps> = (props) => (
  <AppProvider><RootNavigation {...props} /></AppProvider>
);
