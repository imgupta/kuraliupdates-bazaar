import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { extname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const read = (path: string) => readFileSync(new URL(path, import.meta.url), 'utf8');

test('delivery portal consumes the shared live order map, not a buyer-private component', () => {
  const deliveryPortal = read('../src/features/delivery/DeliveryPortal.tsx');
  assert.match(deliveryPortal, /from ['"]\.\.\/\.\.\/components\/shared\/LiveOrderMap['"]/);
  assert.doesNotMatch(deliveryPortal, /components\/Buyer\/LiveOrderMap/);
  assert.ok(existsSync(new URL('../src/components/shared/LiveOrderMap.tsx', import.meta.url)));
});

test('buyer live order map path remains a backwards-compatible re-export', () => {
  const compatibilityEntry = read('../src/components/Buyer/LiveOrderMap.tsx');
  assert.match(compatibilityEntry, /export \{ LiveOrderMap \} from ['"]\.\.\/shared\/LiveOrderMap['"]/);
});


test('delivery API owns delivery lifecycle HTTP operations outside the legacy API client', () => {
  const deliveryApi = read('../src/services/domains/deliveryApi.ts');
  const appContext = read('../src/context/AppContext.tsx');

  for (const method of ['getDeliveryAvailableJobs', 'claimDeliveryJob', 'verifyDeliveryOtp', 'resendDeliveryOtp']) {
    assert.ok(deliveryApi.includes(`${method}(`), `deliveryApi should own ${method}`);
  }
  assert.ok(!deliveryApi.includes('registerDeliveryAgent('), 'delivery registration must use the verified OTP role-registration flow');
  assert.ok(!deliveryApi.includes('getAvailableDeliveryJobs('), 'unauthenticated available-job API client must not exist');
  assert.ok(!deliveryApi.includes('...bazaarApi'), 'delivery API must not spread the legacy client');
  const operations = read('../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts');
  assert.ok(operations.includes('deliveryApi.claimDeliveryJob'));
  assert.ok(operations.includes('deliveryApi.verifyDeliveryOtp'));
  assert.ok(!operations.includes('registerDeliveryAgent'), 'local-only rider activation must not exist');
  const header = read('../src/components/Header.tsx');
  assert.ok(header.includes("href=\"/register/delivery\""), 'delivery application entry must use the verified OTP registration route');
});

test('seller onboarding uses the OTP-verified application flow, not local-only registration', () => {
  const wizard = read('../src/components/Auth/SellerRegistrationWizard.tsx');
  const onboardingApi = read('../src/services/domains/sellerOnboardingApi.ts');
  const sellerApi = read('../src/services/domains/sellerApi.ts');
  assert.match(wizard, /sellerOnboardingApi\.start/);
  assert.match(wizard, /createOrResumeSharedApplication/);
  assert.match(wizard, /submitSharedApplication/);
  assert.match(onboardingApi, /\/seller-applications\/self/);
  assert.doesNotMatch(sellerApi, /registerSeller|\/sellers\/register/);
});

test('buyer registration is authenticated only through backend OTP verification', () => {
  const authOperations = read('../src/context/useAuthOperations.ts');
  const buyerRegistration = read('../src/components/Auth/BuyerRegistrationPage.tsx');
  const appContext = read('../src/context/AppContext.tsx');
  assert.doesNotMatch(authOperations, /registerBuyer/);
  assert.doesNotMatch(appContext, /registerBuyer/);
  assert.match(buyerRegistration, /authApi\.verifyOtp/);
  assert.match(buyerRegistration, /registerUserWithOtp/);
});

test('API configuration and backend order mapping are shared modules', () => {
  const apiConfig = read('../src/services/http/apiConfig.ts');
  const orderMapping = read('../src/entities/orderMapping.ts');
  const trackingApi = read('../src/services/domains/trackingApi.ts');
  assert.ok(apiConfig.includes('export const API_BASE_URL'));
  assert.ok(orderMapping.includes('export const mapBackendOrder'));
  assert.ok(trackingApi.includes("from '../http/apiConfig'"));
});


test('seller, admin and Daily Help domain APIs own their HTTP operations', () => {
  const sellerApi = read('../src/services/domains/sellerApi.ts');
  const adminApi = read('../src/services/domains/adminApi.ts');
  const dailyHelpApi = read('../src/services/domains/dailyHelpApi.ts');
  const providerApi = read('../src/services/domains/dailyHelpProviderApi.ts');
  const buyerApi = read('../src/services/domains/buyerApi.ts');

  for (const method of ['getCurrentSeller', 'getSellerProducts', 'createSellerProduct', 'updateSellerProduct', 'deleteSellerProduct', 'getSellerOrders', 'updateSellerOrderStatus', 'getSellerDiscounts', 'createSellerDiscount', 'deleteSellerDiscount', 'addProduct']) {
    assert.ok(sellerApi.includes(`${method}(`), `sellerApi should own ${method}`);
  }
  for (const method of ['getAdminDiagnostics', 'getDemandAnalytics', 'getAdminSellers', 'getAdminDeliveryAgents', 'getAdminSearchTrends', 'getAdminAnalytics', 'getPendingSellers', 'getAdminBuyers', 'getPendingDeliveryAgents', 'approveDeliveryAgent', 'rejectDeliveryAgent', 'approveSeller', 'rejectSeller']) {
    assert.ok(adminApi.includes(`${method}(`), `adminApi should own ${method}`);
  }
  assert.doesNotMatch(dailyHelpApi + buyerApi, /getLatestDailyHelpBooking|bookings\/latest/);
  assert.match(read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/DailyHelpController.java'), /@GetMapping\("\/bookings\/latest"\)/);
  for (const method of ['getDailyHelpServices', 'createDailyHelpBooking', 'getDailyHelpAvailableSlots', 'getDailyHelpBookings', 'getDailyHelpBooking']) {
    assert.ok(dailyHelpApi.includes(`${method}(`), `dailyHelpApi should own ${method}`);
    assert.ok(buyerApi.includes(`dailyHelpApi.${method}`));
  }
  for (const method of ['getDailyHelpProfessionalSlots', 'createDailyHelpProfessionalSlot', 'cancelDailyHelpProfessionalSlot', 'registerDailyHelpProfessional', 'getDailyHelpProfessionalByPhone', 'updateDailyHelpProfessionalAvailability', 'getDailyHelpProfessionalAvailableJobs', 'acceptDailyHelpJob', 'getDailyHelpProfessionalJobs', 'getDailyHelpProfessionalEarnings', 'updateDailyHelpBookingStatus', 'startDailyHelpBooking', 'completeDailyHelpBooking']) {
    assert.ok(providerApi.includes(`${method}(`), `provider API should own ${method}`);
  }
  assert.ok(!sellerApi.includes('bazaarApi'));
  assert.ok(!adminApi.includes('bazaarApi'));
  assert.ok(!providerApi.includes('bazaarApi'));

  const providerWorkflow = read('../src/features/daily-help/useDailyHelpProviderOperations.ts');
  const providerPortal = read('../src/features/daily-help/DailyHelpPortal.tsx');
  for (const operation of ['registerDailyHelpProfessional', 'updateDailyHelpProfessionalAvailability', 'acceptDailyHelpJob', 'updateDailyHelpBookingStatus', 'startDailyHelpBooking', 'completeDailyHelpBooking', 'createDailyHelpProfessionalSlot', 'cancelDailyHelpProfessionalSlot']) {
    assert.ok(providerWorkflow.includes(`dailyHelpProviderApi.${operation}`), `provider workflow hook should own ${operation}`);
  }
  assert.ok(providerPortal.includes('useDailyHelpProviderOperations()'));
  assert.doesNotMatch(providerPortal, /dailyHelpProviderApi\./, 'Daily Help provider UI should not call its API client directly');
});


test('portal shell lazy-loads authentication and buyer-only routes', () => {
  const shell = read('../src/app/PortalAppShell.tsx');
  assert.ok(shell.includes("lazy(() => import('../components/Auth/AuthPageV2')"));
  assert.ok(shell.includes("lazy(() => import('../components/Auth/BuyerRegistrationPage')"));
  assert.ok(shell.includes("lazy(() => import('../features/buyer-account/ui/BuyerAccountPage')"));
  assert.ok(shell.includes('Suspense fallback={<PortalRouteLoading />}'));
  assert.ok(!shell.includes("from '../components/Buyer/BuyerAccountPage'"));
});


test('authentication session storage is centralized outside the application context', () => {
  const sessionStorage = read('../src/auth/authSessionStorage.ts');
  const appContext = read('../src/context/AppContext.tsx');
  for (const key of ['kurali_auth_session', 'kurali_auth_token', 'kurali_role', 'kurali_user']) {
    assert.ok(sessionStorage.includes(key), `session storage module should own ${key}`);
  }
  for (const operation of ['readStoredAuthSession', 'readStoredRole', 'persistAuthSession', 'removeAuthSession', 'removeAuthToken', 'clearStoredAuthState', 'hasStoredAuthSession']) {
    assert.ok(sessionStorage.includes(`export const ${operation}`), `session storage module should export ${operation}`);
  }
  assert.ok(sessionStorage.includes('readStoredAuthSession'));
  assert.ok(sessionStorage.includes('readStoredRole'));
  const authOperations = read('../src/context/useAuthOperations.ts');
  assert.ok(authOperations.includes('clearStoredAuthState()'));
  assert.doesNotMatch(appContext, /kurali_auth_session|kurali_auth_token/);
});


test('authentication actions and logout are isolated from AppContext orchestration', () => {
  const authOperations = read('../src/context/useAuthOperations.ts');
  const appContext = read('../src/context/AppContext.tsx');

  for (const operation of ['loginWithGoogle', 'loginWithOtp', 'registerUserWithOtp', 'logout']) {
    assert.ok(authOperations.includes(`const ${operation}`), `auth operations should own ${operation}`);
  }
  assert.doesNotMatch(authOperations, /persistAuthToken|readAuthToken|__COOKIE_SESSION__/);
  assert.ok(authOperations.includes('clearStoredAuthState()'));
  assert.ok(authOperations.includes("refreshBuyerAddresses('', updatedUser.email)"));
  assert.ok(appContext.includes('useAuthOperations({'));
  assert.doesNotMatch(appContext, /const loginWithOtp =|const registerUserWithOtp =|const logout =/);
});

test('shared authentication state is owned by AuthSessionProvider, not AppContext', () => {
  const authSession = read('../src/context/AuthSessionContext.tsx');
  const appContext = read('../src/context/AppContext.tsx');
  assert.ok(authSession.includes('export const AuthSessionProvider'));
  assert.ok(authSession.includes('export const useAuthSession'));
  assert.ok(authSession.includes('setAuthInitializing'));
  assert.ok(appContext.includes('const { user, setUser, role, setRoleState, authInitializing, setAuthInitializing } = useAuthSession()'));
  assert.ok(appContext.includes('<AuthSessionProvider>'));
  assert.doesNotMatch(appContext, /const \[user, setUser\] = useState/);
  assert.doesNotMatch(appContext, /const \[role, setRoleState\] = useState/);
  assert.doesNotMatch(appContext, /const \[authInitializing, setAuthInitializing\] = useState/);
});

test('application state persistence is centralized in a reusable hook', () => {
  const persistenceHook = read('../src/context/usePersistedValue.ts');
  const appContext = read('../src/context/AppContext.tsx');
  const marketplaceCollections = read('../src/context/useMarketplaceCollections.ts');

  assert.ok(persistenceHook.includes('export const usePersistedValue'));
  assert.ok(persistenceHook.includes('safeStorageSet(key'));
  assert.ok(persistenceHook.includes('safeStorageRemove(key)'));
  assert.ok(appContext.includes('useMarketplaceCollections()'), 'AppContext should compose marketplace state through its domain hook');
  for (const key of ['kurali_sellers', 'kurali_products', 'kurali_coupons', 'kurali_delivery_agents', 'kurali_orders']) {
    assert.ok(marketplaceCollections.includes(`usePersistedValue('${key}'`), `marketplace collection hook should persist ${key} through the shared hook`);
  }
  const negotiation = read('../src/context/useNegotiationChatState.ts');
  assert.ok(negotiation.includes('negotiationChatApi.list('), 'Negotiation hook should load server-backed conversations');
  assert.ok(negotiation.includes('window.setInterval'), 'Negotiation hook should refresh conversations across devices');
  const commerce = read('../src/context/useBuyerCommerceState.ts');
  for (const key of ['kurali_cart', 'kurali_applied_coupon']) {
    assert.ok(commerce.includes(`usePersistedValue('${key}'`), `Buyer commerce hook should persist ${key} through the shared hook`);
  }
  assert.doesNotMatch(appContext, /safeStorageSet\('kurali_(sellers|products|coupons|delivery_agents|orders|chats|cart)'/);
});

test('buyer cart and coupon state is isolated from the orchestration context', () => {
  const commerce = read('../src/context/useBuyerCommerceState.ts');
  const appContext = read('../src/context/AppContext.tsx');

  for (const operation of ['addToCart', 'removeFromCart', 'updateCartQuantity', 'clearCart', 'applyCoupon', 'removeCoupon']) {
    assert.ok(commerce.includes(`const ${operation} =`) || commerce.includes(`const ${operation}:`), `buyer commerce hook should own ${operation}`);
  }
  assert.ok(commerce.includes('cartCalculations'));
  assert.ok(commerce.includes("safeStorageJson('kurali_cart'"));
  assert.ok(commerce.includes("safeStorageJson('kurali_applied_coupon'"));
  assert.ok(appContext.includes('useBuyerCommerceState(sellers, coupons, showToast)'));
  assert.ok(appContext.includes('createOrder'));
  assert.doesNotMatch(appContext, /const addToCart =|const applyCoupon =|const cartCalculations =/);
});


test('seller/admin and order/delivery operations are split into focused domain hooks', () => {
  const operations = read('../src/context/useMarketplaceOperations.ts');
  const sellerAdmin = read('../src/context/useSellerAdminOperations.ts');
  const orderDelivery = read('../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts');
  const appContext = read('../src/context/AppContext.tsx');

  for (const operation of ['approveSeller', 'rejectSeller', 'addProduct', 'updateProduct', 'deleteProduct', 'approveDeliveryAgent']) {
    assert.ok(sellerAdmin.includes(`const ${operation}`), `seller/admin operations should own ${operation}`);
  }
  for (const operation of ['createOrder', 'updateOrderStatus', 'claimDeliveryJob', 'completeDelivery']) {
    assert.ok(orderDelivery.includes(`const ${operation}`), `order/delivery operations should own ${operation}`);
  }
  assert.ok(!orderDelivery.includes('registerDeliveryAgent'), 'local-only delivery registration must remain removed');
  assert.doesNotMatch(sellerAdmin, /const registerSeller/);
  assert.doesNotMatch(appContext, /registerSeller|registerBuyer/);
  assert.ok(operations.includes('useSellerAdminOperations'));
  assert.ok(operations.includes('useOrderDeliveryOperations'));
  assert.ok(operations.includes('return { ...sellerAdmin, ...orderDelivery }'));
  assert.ok(appContext.includes('useMarketplaceOperations({'));
  assert.ok(appContext.includes('const marketplaceOperations = useMarketplaceOperations'));
  assert.doesNotMatch(appContext, /const registerSeller =|const createOrder =|const claimDeliveryJob =|const completeDelivery =/);
});

test('negotiation chat state and bargaining actions are isolated from application orchestration', () => {
  const negotiation = read('../src/context/useNegotiationChatState.ts');
  const appContext = read('../src/context/AppContext.tsx');

  for (const operation of ['openChatForProduct', 'sendMessage', 'respondToOffer']) {
    assert.ok(negotiation.includes(`const ${operation}`), `negotiation hook should own ${operation}`);
  }
  assert.ok(negotiation.includes('negotiationChatApi.open('));
  assert.ok(negotiation.includes('negotiationChatApi.send('));
  assert.ok(negotiation.includes('negotiationChatApi.respond('));
  assert.ok(appContext.includes('useNegotiationChatState({'));
  assert.ok(appContext.includes('const { chats, activeChatId, setActiveChatId, openChatForProduct, sendMessage, respondToOffer } = negotiationChat'));
  assert.doesNotMatch(appContext, /const openChatForProduct =|const sendMessage =|const respondToOffer =/);
});

test('guarded transactional E2E covers bargaining through checkout without changing catalogue price', () => {
  const lifecycle = read('../e2e/order-daily-help-lifecycle.spec.ts');

  for (const behavior of [
    'apiBase + "/negotiations"',
    'action: "COUNTER"',
    'action: "ACCEPT"',
    'action: "REJECT"',
    'acceptedOfferId: sellerCounter.offer.id',
    'accepted bargaining price must affect this order only, never catalogue price',
    'E2E_TRANSACTIONAL_FLOWS_ENABLED',
  ]) {
    assert.ok(lifecycle.includes(behavior), `transactional E2E should cover ${behavior}`);
  }
  assert.ok(lifecycle.includes('currentAgreedOfferId'));
  assert.ok(lifecycle.includes('order.items[0].negotiatedPrice'));
});

test('backend connection settings and bootstrap are isolated from AppContext orchestration', () => {
  const sync = read('../src/context/useBackendSync.ts');
  const connection = read('../src/context/useBackendConnection.ts');
  const bootstrap = read('../src/context/useAuthBootstrap.ts');
  const appContext = read('../src/context/AppContext.tsx');

  for (const operation of ['checkHealth', 'getMyOrders', 'searchProducts', 'getPendingSellers', 'getPendingDeliveryAgents', 'getDeliveryAvailableJobs', 'refreshBuyerOrders']) {
    assert.ok(sync.includes(operation), `backend sync module should own ${operation}`);
  }
  assert.ok(sync.includes('export const useBackendSync'));
  assert.ok(connection.includes('export const useBackendConnection'));
  assert.ok(connection.includes('useBackendSync({'));
  assert.ok(connection.includes('useAuthBootstrap({'));
  assert.ok(bootstrap.includes('export const useAuthBootstrap'));
  assert.ok(connection.includes("safeStorageGet('kurali_backend_url')"));
  assert.ok(connection.includes("safeStorageSet('kurali_backend_url', url)"));
  assert.ok(appContext.includes('useBackendConnection({'));
  assert.ok(appContext.includes('const { backendUrl, setBackendUrl, backendStatus, syncWithBackend, refreshBuyerOrders } = useBackendConnection'));
  assert.doesNotMatch(appContext, /useBackendSync|useAuthBootstrap|setBackendStatus/);
});



test('authentication, bootstrap and backend-sync consumers use their owning domain APIs', () => {
  const sync = read('../src/context/useBackendSync.ts');
  assert.ok(sync.includes("from '../services/domains/catalogApi'"));
  assert.ok(sync.includes('catalogApi.checkHealth('));
  assert.ok(sync.includes('catalogApi.searchProducts('));
  assert.ok(sync.includes('buyerOrdersApi.getMyOrders('));
  assert.doesNotMatch(sync, /bazaarApi/);

  const bootstrap = read('../src/context/useAuthBootstrap.ts');
  for (const method of ['getMe', 'redeemPortalHandoff', 'getRegisteredRoles']) {
    assert.ok(bootstrap.includes(`authApi.${method}(`), `bootstrap should call authApi.${method}`);
  }
  assert.ok(bootstrap.includes("from '../services/domains/authApi'"));
  assert.doesNotMatch(bootstrap, /bazaarApi/);

  const operations = read('../src/context/useAuthOperations.ts');
  assert.ok(operations.includes('authApi.logout('));
  assert.ok(operations.includes("from '../services/domains/authApi'"));
  assert.doesNotMatch(operations, /bazaarApi/);

  const authConsumers = [
    ['../src/components/Auth/AuthPageV2.tsx', ['checkRegistration', 'getRegistrationOtpSettings', 'sendOtp', 'verifyOtp', 'getOnboardingStatus']],
    ['../src/components/Auth/BuyerRegistrationPage.tsx', ['checkRegistration', 'getRegistrationOtpSettings', 'sendOtp', 'verifyOtp']],
    ['../src/components/Auth/SellerRegistrationWizard.tsx', ['verifyOtp', 'sendOtp', 'getOnboardingStatus', 'checkRegistration']],
    ['../src/components/Header.tsx', ['createPortalHandoff']],
  ] as const;
  for (const [path, methods] of authConsumers) {
    const source = read(path);
    assert.ok(source.includes('authApi'), `${path} should import the auth domain API`);
    assert.doesNotMatch(source, /bazaarApi/);
    for (const method of methods) {
      assert.ok(source.includes(`authApi.${method}(`), `${path} should call authApi.${method}`);
    }
  }

  const sellerWizard = read('../src/components/Auth/SellerRegistrationWizard.tsx');
  assert.ok(sellerWizard.includes("from '../../services/http/apiConfig'"));
  assert.ok(!sellerWizard.includes("from '../../services/api'"));

  const authApi = read('../src/services/domains/authApi.ts');
  const catalogApi = read('../src/services/domains/catalogApi.ts');
  const buyerOrdersApi = read('../src/services/domains/buyerOrdersApi.ts');
  const owners = [
    [authApi, ['checkRegistration', 'getRegistrationOtpSettings', 'sendOtp', 'verifyOtp', 'getOnboardingStatus', 'getMe', 'redeemPortalHandoff', 'getRegisteredRoles', 'logout', 'createPortalHandoff', 'uploadSellerDocument']],
    [catalogApi, ['checkHealth', 'searchProducts']],
    [buyerOrdersApi, ['getBuyerDeliveryEstimate', 'placeOrder', 'getMyOrders', 'cancelOrder', 'trackOrder']],
  ] as const;
  for (const [source, methods] of owners) {
    for (const method of methods) {
      assert.match(source, new RegExp(`(?:async\\s+)?${method}\\s*\\(`), `domain owner should export ${method}`);
    }
  }

  const checkout = read('../src/features/buyer-cart-checkout/ui/CheckoutModal.tsx');
  const orderOperations = read('../src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts');
  assert.ok(checkout.includes("from '../../../services/domains/buyerOrdersApi'"));
  assert.ok(checkout.includes('buyerOrdersApi.getBuyerDeliveryEstimate('));
  assert.doesNotMatch(checkout, /bazaarApi/);
  assert.ok(orderOperations.includes("from '../../../services/domains/buyerOrdersApi'"));
  assert.ok(orderOperations.includes('buyerOrdersApi.placeOrder('));
  assert.doesNotMatch(orderOperations, /bazaarApi/);
});


test('no source, test or E2E module imports the retired shared API facade', () => {
  assert.equal(existsSync(new URL('../src/services/api.ts', import.meta.url)), false);
  const repositoryRoot = fileURLToPath(new URL('../', import.meta.url));
  const sourceExtensions = new Set(['.ts', '.tsx', '.js', '.jsx', '.mjs', '.cjs']);
  const walk = (directory: string): string[] => readdirSync(directory, { withFileTypes: true }).flatMap(entry => {
    const path = join(directory, entry.name);
    if (entry.isDirectory()) return walk(path);
    return sourceExtensions.has(extname(entry.name)) ? [path] : [];
  });
  const roots = ['src', 'tests', 'e2e', 'scripts'].map(path => join(repositoryRoot, path)).filter(existsSync);
  const files = roots.flatMap(walk);
  const legacyImport = /(?:from\s*|import\s*\()\s*['"][^'"]*\/services\/api(?:\.ts)?['"]|^\s*import\s*['"][^'"]*\/services\/api(?:\.ts)?['"]/m;
  const boundaryTest = join(repositoryRoot, 'tests', 'moduleBoundaries.test.ts');
  const offenders = files.filter(path => path !== boundaryTest && legacyImport.test(readFileSync(path, 'utf8')));
  assert.deepEqual(offenders, [], 'all callers must import their owning domain API or apiConfig directly');
});
