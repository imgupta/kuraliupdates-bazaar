import React, { lazy, useEffect, useMemo, useRef, useState } from 'react';
import { useApp } from '../../context/AppContext';
import { PRODUCT_CATEGORIES } from '../../data/initialData';
import { Product, Seller } from '../../types';
import { sellerApi } from '../../services/domains/sellerApi';
import { mapSellerProduct } from '../../entities/sellerProduct';
import { NegotiationChatModal } from '../../components/Buyer/NegotiationChatModal';





import { isSubmissionRevision, SellerPaymentContext, type SellerPaymentRecord } from '../../components/Seller/SellerPaymentContext';
import { sellerPaymentsApi } from '../../services/domains/sellerPaymentsApi';
import { SellerAddressEditor } from '../../components/Seller/SellerAddressEditor';
import { SellerActionButton } from '../../components/Seller/SellerActionButton';
import { SellerWorkspaceNavigation } from '../../components/Seller/SellerWorkspaceNavigation';



import { SellerPortalHeader } from '../../components/Seller/SellerPortalHeader';
import { SellerProductFormWorkspace } from '../../components/Seller/SellerProductFormWorkspace';
import { SellerWorkspaceLoader } from '../../components/Seller/SellerWorkspaceLoader';
import { filterSellerOrders, filterSellerProducts, sellerOrderBuckets, sellerStockBuckets } from '../../entities/sellerDashboardSelectors';
const SellerPaymentWorkspace = lazy(() => import('../../components/Seller/SellerPaymentWorkspace').then(module => ({ default: module.SellerPaymentWorkspace })));
const SellerReturnsWorkspace = lazy(() => import('../../components/Seller/SellerReturnsWorkspace').then(module => ({ default: module.SellerReturnsWorkspace })));
const SellerComplaintsWorkspace = lazy(() => import('../../components/Seller/SellerComplaintsWorkspace').then(module => ({ default: module.SellerComplaintsWorkspace })));
const SellerPurchaseInvoiceWorkspace = lazy(() => import('../../components/Seller/SellerPurchaseInvoiceWorkspace').then(module => ({ default: module.SellerPurchaseInvoiceWorkspace })));
const SellerBillingWorkspace = lazy(() => import('../../components/Seller/SellerBillingWorkspace').then(module => ({ default: module.SellerBillingWorkspace })));
const SellerOverviewWorkspace = lazy(() => import('../../components/Seller/SellerOverviewWorkspace').then(module => ({ default: module.SellerOverviewWorkspace })));
const SellerOrdersWorkspace = lazy(() => import('../../components/Seller/SellerOrdersWorkspace').then(module => ({ default: module.SellerOrdersWorkspace })));
const SellerInventoryWorkspace = lazy(() => import('../../components/Seller/SellerInventoryWorkspace').then(module => ({ default: module.SellerInventoryWorkspace })));
const SellerDiscountsWorkspace = lazy(() => import('../../components/Seller/SellerDiscountsWorkspace').then(module => ({ default: module.SellerDiscountsWorkspace })));
const SellerChatsWorkspace = lazy(() => import('../../components/Seller/SellerChatsWorkspace').then(module => ({ default: module.SellerChatsWorkspace })));
const SellerStoreSettingsWorkspace = lazy(() => import('../../components/Seller/SellerStoreSettingsWorkspace').then(module => ({ default: module.SellerStoreSettingsWorkspace })));


const SellerWorkspaceLoading: React.FC = () => (
  <div role="status" aria-live="polite" className="rounded-2xl border border-slate-200 bg-white p-6 text-sm text-slate-600">
    Loading seller workspace…
  </div>
);

const SELLER_WORKSPACE_SESSION_KEY = 'kuraliupdates:seller-workspace:v1';
const SELLER_WORKSPACE_TABS = ['overview', 'inventory', 'orders', 'add', 'discounts', 'chats', 'payments', 'returns', 'complaints', 'purchase', 'billing', 'settings'] as const;
type SellerWorkspaceTab = typeof SELLER_WORKSPACE_TABS[number];

const getInitialSellerWorkspaceTab = (): SellerWorkspaceTab => {
  try {
    const stored = window.sessionStorage.getItem(SELLER_WORKSPACE_SESSION_KEY);
    return SELLER_WORKSPACE_TABS.includes(stored as SellerWorkspaceTab) && stored !== 'add'
      ? stored as SellerWorkspaceTab
      : 'overview';
  } catch {
    return 'overview';
  }
};

// V49 ORDER_SELLER_PAYMENTS states. An unknown state is not evidence of an empty queue.
const paymentStates = new Set(['AWAITING_PAYMENT', 'AWAITING_SELLER_CONFIRMATION', 'PAYMENT_CONFIRMED',
  'PAYMENT_REJECTED', 'PAYMENT_EXPIRED', 'CANCELLED']);

export const SellerDashboard: React.FC = () => {
  const { user, setIsSellerRegisterOpen, showToast, chats, setActiveChatId } = useApp();
  const [seller, setSeller] = useState<any | null>(null);
  const [inventoryUnavailable, setInventoryUnavailable] = useState(false);
  const [profileUnavailable, setProfileUnavailable] = useState(false);
  // React may batch several clicks before the pending state renders.
  const inventoryRequest = useRef(false);
  const [products, setProducts] = useState<Product[]>([]);
  const orderRevision = useRef(0);
  const [ordersUnavailable, setOrdersUnavailable] = useState(false);
  const [orders, setOrders] = useState<any[]>([]);
  const [sellerPayments, setSellerPayments] = useState<SellerPaymentRecord[] | null>(null);
  // Rejection allows a new submission on the same payment ID. Only the
  // server revision distinguishes attempts, even for identical UTRs and dates.
  const reviewed = useRef(new Set<string>());
  const pendingRevisions = useRef(new Map<string, string>());
  const confirmedPayments = useRef(new Set<string>());
  const acceptPayments = (rows: unknown, ownedOrders: {orderId:string}[] | null) => {
    const owned = new Set(ownedOrders?.map(order => order.orderId));
    const seen = new Set<string>();
    const valid = ownedOrders && Array.isArray(rows) && rows.every(row => {
      if (!owned.has(row?.orderId) || typeof row.paymentId !== 'string' || !row.paymentId.trim() ||
          seen.has(row.paymentId) || !paymentStates.has(row.paymentStatus) ||
          !Number.isFinite(row.expectedAmount) || row.expectedAmount < 0) return false;
      seen.add(row.paymentId);
      owned.delete(row.orderId);
      if (confirmedPayments.current.has(row.paymentId) && row.paymentStatus !== 'PAYMENT_CONFIRMED') return false;
      if (row.paymentStatus !== 'AWAITING_SELLER_CONFIRMATION') return true;
      return typeof row.utrReference === 'string' && !!row.utrReference.trim() &&
        !reviewed.current.has(row.submissionRevision);
    });
    if (valid) {
      for (const {paymentId, paymentStatus, submissionRevision} of rows) {
        const previous = pendingRevisions.current.get(paymentId);
        const pending = paymentStatus === 'AWAITING_SELLER_CONFIRMATION';
        if (pending && !isSubmissionRevision(submissionRevision)) continue;
        if (previous && (!pending || previous !== submissionRevision)) reviewed.current.add(previous);
        if (pending) pendingRevisions.current.set(paymentId, submissionRevision);
        else pendingRevisions.current.delete(paymentId);
        if (paymentStatus === 'PAYMENT_CONFIRMED') confirmedPayments.current.add(paymentId);
      }
    }
    setSellerPayments(valid ? rows : null);
    return !!valid;
  };
  const [queueUnavailable, setQueueUnavailable] = useState(false);
  const [orderAdjustments, setOrderAdjustments] = useState<any[]>([]);
  const [complaintSummary, setComplaintSummary] = useState<any | null>(null);
  const [adjustmentActionBusy, setAdjustmentActionBusy] = useState<string | null>(null);
  const [paymentActionBusy, setPaymentActionBusy] = useState<string | null>(null);
  const [discounts, setDiscounts] = useState<any[]>([]);
  const [sellerDocuments, setSellerDocuments] = useState<any[]>([]);
  const [onboardingStatus, setOnboardingStatus] = useState<any | null>(null);
  const [onboardingError, setOnboardingError] = useState('');
  const [loadWarning, setLoadWarning] = useState('');
  const [documentUploadType, setDocumentUploadType] = useState('');
  const [documentUploadFile, setDocumentUploadFile] = useState<File | null>(null);
  const [documentUploadBusy, setDocumentUploadBusy] = useState(false);
  const [discountMin, setDiscountMin] = useState('500');
  const [discountType, setDiscountType] = useState<'percentage' | 'flat'>('percentage');
  const [discountValue, setDiscountValue] = useState('5');
  const [discountDescription, setDiscountDescription] = useState('');
  const [activeTab, setActiveTab] = useState<SellerWorkspaceTab>(getInitialSellerWorkspaceTab);
  const [orderSearch, setOrderSearch] = useState('');
  const [orderStatusFilter, setOrderStatusFilter] = useState('ALL');
  const [inventorySearch, setInventorySearch] = useState('');
  const [inventoryStockFilter, setInventoryStockFilter] = useState<'ALL' | 'IN_STOCK' | 'LOW' | 'OUT'>('ALL');
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [orderActionBusy, setOrderActionBusy] = useState<string | null>(null);
  const [productRemovalBusy, setProductRemovalBusy] = useState<string | null>(null);
  const [desktopAlertsEnabled, setDesktopAlertsEnabled] = useState(() => typeof window !== 'undefined' && 'Notification' in window && Notification.permission === 'granted');
  const [soundAlertsEnabled, setSoundAlertsEnabled] = useState(false);
  const [pendingSellerAlerts, setPendingSellerAlerts] = useState<Array<{ id: string; kind: 'order' | 'issue' | 'cancel'; message: string }>>([]);
  const [discountActionBusy, setDiscountActionBusy] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [availabilitySaving, setAvailabilitySaving] = useState(false);
  const [addressEditorOpen, setAddressEditorOpen] = useState(false);
  const [addressSaving, setAddressSaving] = useState(false);
  const knownOrderIds = useRef<Set<string> | null>(null);
  const knownOrderStatuses = useRef<Map<string, string> | null>(null);
  const knownComplaintCount = useRef<number | null>(null);
  const alertAudioContext = useRef<AudioContext | null>(null);
  const pollingInFlight = useRef(false);
  const orderMutationInFlight = useRef(false);
  const adjustmentIdempotencyKeys = useRef<Record<string,string>>({});

  const emptyForm = { title: '', category: PRODUCT_CATEGORIES[0], mrp: '', sellerPrice: '', additionalDiscount: '0', stock: '25', unit: '1 kg', image: '', description: '' };
  const [form, setForm] = useState(emptyForm);

  const load = async () => {
    if (inventoryRequest.current || orderMutationInFlight.current) return;
    const revision = ++orderRevision.current;
    if (saving || productRemovalBusy) {
      showToast('Wait for the inventory update before refreshing.', 'info');
      return;
    }
    inventoryRequest.current = true;
    if (!seller) setLoading(true);
    else setRefreshing(true);
    try {
      const results = await Promise.allSettled([
        sellerApi.getCurrentSeller(),
        sellerApi.getSellerProducts(),
        sellerApi.getSellerOrders(),
        sellerApi.getSellerDiscounts(),
        sellerApi.getMySellerDocuments(),
        sellerApi.getSellerOnboardingStatus(),
        sellerPaymentsApi.getPayments(),
        sellerApi.getSellerOrderAdjustments(),
        sellerPaymentsApi.getComplaintSummary(),
      ]);
      const [sellerResult, productsResult, ordersResult, discountsResult, documentsResult, onboardingResult, paymentsResult, adjustmentsResult, complaintSummaryResult] = results;
      const remoteSeller = sellerResult.status === 'fulfilled' ? sellerResult.value : null;
      if (typeof remoteSeller?.sellerId !== 'string' || !remoteSeller.sellerId.trim()
        || (remoteSeller.status !== null && (typeof remoteSeller.status !== 'string' || !remoteSeller.status.trim()))
        || (seller?.sellerId && seller.sellerId !== remoteSeller.sellerId)) {
        setProfileUnavailable(true);
        setInventoryUnavailable(true);
        return;
      }
      setProfileUnavailable(false);
      const remoteProducts = productsResult.status === 'fulfilled' ? productsResult.value : null;
      const remoteOrders = ordersResult.status === 'fulfilled' && ordersResult.value.every(row => row.sellerId === remoteSeller.sellerId)
        ? ordersResult.value : null;
      const remoteDiscounts = discountsResult.status === 'fulfilled' ? discountsResult.value : [];
      const remoteDocuments = documentsResult.status === 'fulfilled' ? documentsResult.value : [];
      const remoteOnboarding = onboardingResult.status === 'fulfilled' ? onboardingResult.value : null;
      const remotePayments = paymentsResult.status === 'fulfilled' ? paymentsResult.value : null;
      const remoteAdjustments = adjustmentsResult.status === 'fulfilled' ? adjustmentsResult.value : null;
      const remoteComplaintSummary = complaintSummaryResult.status === 'fulfilled' ? complaintSummaryResult.value : null;
      const partialFailures = results.slice(2).filter(result => result.status === 'rejected').length;
      setSeller(remoteSeller);
      setInventoryUnavailable(!remoteProducts);
      if (remoteProducts) setProducts(remoteProducts.map(p => mapSellerProduct(p, remoteSeller)));
      if (revision === orderRevision.current) {
        setOrdersUnavailable(!remoteOrders);
        if (remoteOrders) {
          setOrders(remoteOrders);
          knownOrderIds.current = new Set(remoteOrders.map(row => row.orderId));
          knownOrderStatuses.current = new Map(remoteOrders.map(row => [row.orderId, String(row.status).toUpperCase()]));
        }
        acceptPayments(remotePayments, remoteOrders);
        setQueueUnavailable(!remoteAdjustments);
        if (remoteAdjustments) setOrderAdjustments(remoteAdjustments);
      }
      setComplaintSummary(remoteComplaintSummary);
      knownComplaintCount.current = Number(remoteComplaintSummary?.unresolvedComplaintCount || 0);
      setDiscounts((remoteDiscounts || []).map((d: any) => ({ ...d })));
      setSellerDocuments(remoteDocuments || []);
      setOnboardingStatus(remoteOnboarding || null);
      setOnboardingError('');
      setLoadWarning(partialFailures ? 'Some seller information could not be refreshed. Retry to load the missing sections.' : '');
    } catch {
      setProfileUnavailable(true);
      setInventoryUnavailable(true);
      setLoadWarning('Store information could not be loaded. Try again.');
    } finally {
      inventoryRequest.current = false;
      setLoading(false);
      setRefreshing(false);
    }
  };

  useEffect(() => { load(); }, []);

  useEffect(() => {
    try {
      if (activeTab === 'add') window.sessionStorage.removeItem(SELLER_WORKSPACE_SESSION_KEY);
      else window.sessionStorage.setItem(SELLER_WORKSPACE_SESSION_KEY, activeTab);
    } catch {
      // Storage may be disabled; navigation remains fully usable for this session.
    }
  }, [activeTab]);

  useEffect(() => {
    if (!seller?.sellerId) return;
    const poll = async () => {
      if (pollingInFlight.current || orderMutationInFlight.current) return;
      if (inventoryRequest.current) return;
      const revision = orderRevision.current;
      pollingInFlight.current = true;
      try {
        const latest = await sellerApi.getSellerOrders(seller.sellerId);
        if (revision !== orderRevision.current) return;
        setOrdersUnavailable(false);
        const nextIds = new Set((latest || []).map((order: any) => String(order.orderId || order.id)));
        const statusChanges = (latest || []).filter((order: any) => {
          const id = String(order.orderId || order.id);
          return knownOrderStatuses.current?.has(id) && knownOrderStatuses.current.get(id) !== String(order.status || '').toUpperCase() && String(order.status || '').toUpperCase() === 'CANCELLED';
        });
        if (knownOrderIds.current) {
          const newOrders = (latest || []).filter((order: any) => !knownOrderIds.current!.has(String(order.orderId || order.id)));
          /* status transitions are evaluated independently of new-order discovery. */
          newOrders.forEach((order: any) => {
            const orderNumber = String(order.orderId || order.id);
            showToast(`New order received: #${orderNumber}`, 'success');
            setPendingSellerAlerts(current => current.some(alert => alert.id === `order-${orderNumber}`) ? current : [...current, { id: `order-${orderNumber}`, kind: 'order', message: `New order #${orderNumber} is waiting for your acceptance.` }]);
            if (typeof window !== 'undefined' && 'Notification' in window && document.visibilityState === 'hidden' && Notification.permission === 'granted') {
              try {
                const notice = new Notification('New KuraliUpdates order', { body: `Order #${orderNumber} is waiting for your review.`, tag: `seller-order-${orderNumber}` });
                notice.onclick = () => { window.focus(); setActiveTab('orders'); notice.close(); };
              } catch {
                // The in-portal toast has already been shown; browser notification is best-effort.
              }
            }
          });
        }
        statusChanges.forEach((order: any) => {
          const orderNumber = String(order.orderId || order.id);
          setPendingSellerAlerts(current => current.some(alert => alert.id === `cancel-${orderNumber}`) ? current : [...current, { id: `cancel-${orderNumber}`, kind: 'cancel', message: `Order #${orderNumber} was cancelled.` }]);
          showToast(`Order #${orderNumber} was cancelled.`, 'error');
          if (typeof window !== 'undefined' && 'Notification' in window && document.visibilityState === 'hidden' && Notification.permission === 'granted') {
            try { new Notification('KuraliUpdates order cancelled', { body: `Order #${orderNumber} was cancelled.`, tag: `seller-cancel-${orderNumber}` }); } catch { /* Best-effort browser alert. */ }
          }
        });
        knownOrderIds.current = nextIds;
        knownOrderStatuses.current = new Map((latest || []).map((order: any) => [String(order.orderId || order.id), String(order.status || '').toUpperCase()]));
        setOrders(latest || []);
        const [latestPayments, latestAdjustments, latestComplaintSummary] = await Promise.allSettled([
          sellerPaymentsApi.getPayments(), sellerApi.getSellerOrderAdjustments(), sellerPaymentsApi.getComplaintSummary(),
        ]);
        if (revision !== orderRevision.current) return;
        acceptPayments(latestPayments.status === 'fulfilled' ? latestPayments.value : null, latest);
        setQueueUnavailable(latestAdjustments.status !== 'fulfilled');
        if (latestAdjustments.status === 'fulfilled') setOrderAdjustments(latestAdjustments.value);
        if (latestComplaintSummary.status === 'fulfilled') {
          const nextComplaintCount = Number(latestComplaintSummary.value?.unresolvedComplaintCount || 0);
          if (knownComplaintCount.current !== null && nextComplaintCount > knownComplaintCount.current) {
            const difference = nextComplaintCount - knownComplaintCount.current;
            setPendingSellerAlerts(current => current.some(alert => alert.id === `issues-${nextComplaintCount}`) ? current : [...current, { id: `issues-${nextComplaintCount}`, kind: 'issue', message: `${difference} new customer issue${difference > 1 ? 's' : ''} need your attention.` }]);
            showToast('A new customer issue needs your attention.', 'error');
            if (typeof window !== 'undefined' && 'Notification' in window && document.visibilityState === 'hidden' && Notification.permission === 'granted') {
              try { new Notification('KuraliUpdates customer issue', { body: `${difference} new customer issue${difference > 1 ? 's' : ''} need your attention.`, tag: `seller-issues-${nextComplaintCount}` }); } catch { /* Best-effort browser alert. */ }
            }
          }
          knownComplaintCount.current = nextComplaintCount;
          setComplaintSummary(latestComplaintSummary.value);
        }
      } catch {
        if (revision === orderRevision.current) setOrdersUnavailable(true);
      }
      finally { pollingInFlight.current = false; }
    };
    const timer = window.setInterval(() => { void poll(); }, 15000);
    return () => window.clearInterval(timer);
  }, [seller?.sellerId, showToast, setActiveTab]);

  const uploadCorrectionDocument = async () => {
    if (!documentUploadType || !documentUploadFile || documentUploadBusy) return;
    setDocumentUploadBusy(true);
    try {
      await sellerApi.uploadMySellerDocument(documentUploadType, documentUploadFile);
      const [documents, status] = await Promise.all([sellerApi.getMySellerDocuments(), sellerApi.getSellerOnboardingStatus()]);
      setSellerDocuments(documents);
      setOnboardingStatus(status);
      setDocumentUploadFile(null);
      showToast('Replacement document uploaded for admin review.', 'success');
    } catch (error: any) {
      let reconciled = false;
      try {
        const [documents, status] = await Promise.all([sellerApi.getMySellerDocuments(), sellerApi.getSellerOnboardingStatus()]);
        setSellerDocuments(documents);
        setOnboardingStatus(status);
        reconciled = true;
      } catch { /* Keep the draft and last-known state; manual refresh remains available. */ }
      showToast((error?.message || 'Unable to confirm document upload.') + (reconciled
        ? ' Document status was refreshed; verify whether the replacement is listed before uploading again.'
        : ' Current document status could not be refreshed. Retry only after checking the document list.'), 'error');
    } finally { setDocumentUploadBusy(false); }
  };

  const saveShopAddress = async (payload: { address: string; locality: string; latitude: number; longitude: number; placeId: string }) => {
    if (addressSaving) return;
    setAddressSaving(true);
    try {
      const updated = await sellerApi.updateMyAddress(payload);
      setSeller(updated);
      setAddressEditorOpen(false);
      showToast('Shop address saved. Admin re-verification is required before delivery resumes from the new location.', 'success');
    } catch (error: any) {
      let reconciled = false;
      try { setSeller(await sellerApi.getCurrentSeller()); reconciled = true; }
      catch { /* Keep the editor open and preserve the entered address. */ }
      showToast((error?.message || 'Unable to confirm shop address update.') + (reconciled
        ? ' Store details were refreshed; verify the saved address before submitting again.'
        : ' Store details could not be refreshed. Keep this form open and verify the address before retrying.'), 'error');
    } finally { setAddressSaving(false); }
  };

  const toggleStoreAvailability = async () => {
    if (!seller || availabilitySaving) return;
    setAvailabilitySaving(true);
    try {
      const updated = await sellerApi.setStoreAvailability(Boolean(seller.storeOpen) === false);
      setSeller(updated);
      showToast(updated.storeOpen ? 'Your store is now open for new orders.' : 'Your store is closed. Existing orders remain active.', 'success');
    } catch (error: any) {
      let reconciled = false;
      try { setSeller(await sellerApi.getCurrentSeller()); reconciled = true; }
      catch { /* Keep the last known store status. */ }
      showToast((error?.message || 'Unable to confirm store availability.') + (reconciled
        ? ' Store status was refreshed; check whether it is open or closed before trying again.'
        : ' Store status could not be refreshed. Manually verify it before retrying.'), 'error');
    }
    finally { setAvailabilitySaving(false); }
  };

  const playSellerAlertTone = () => {
    try {
      const AudioContextConstructor = window.AudioContext || (window as any).webkitAudioContext;
      if (!AudioContextConstructor) return;
      const context = alertAudioContext.current || new AudioContextConstructor();
      alertAudioContext.current = context;
      if (context.state === 'suspended') void context.resume();
      const now = context.currentTime;
      [0, 0.24, 0.48].forEach((offset, index) => {
        const oscillator = context.createOscillator();
        const gain = context.createGain();
        oscillator.type = 'sine';
        oscillator.frequency.value = index === 1 ? 1046 : 880;
        gain.gain.setValueAtTime(0.0001, now + offset);
        gain.gain.exponentialRampToValueAtTime(0.16, now + offset + 0.02);
        gain.gain.exponentialRampToValueAtTime(0.0001, now + offset + 0.16);
        oscillator.connect(gain); gain.connect(context.destination);
        oscillator.start(now + offset); oscillator.stop(now + offset + 0.18);
      });
    } catch { /* Audio is best-effort; visual and browser notifications remain available. */ }
  };

  useEffect(() => {
    if (pendingSellerAlerts.length === 0 || !soundAlertsEnabled) return;
    playSellerAlertTone();
    const timer = window.setInterval(playSellerAlertTone, 8000);
    return () => window.clearInterval(timer);
  }, [pendingSellerAlerts.length, soundAlertsEnabled]);

  const acknowledgeSellerAlert = (id: string) => setPendingSellerAlerts(current => current.filter(alert => alert.id !== id));

  const enableDesktopAlerts = async () => {
    playSellerAlertTone();
    setSoundAlertsEnabled(true);
    if (!('Notification' in window)) {
      showToast('Sound alerts are enabled. This browser does not support desktop notifications; keep the seller portal open.', 'success');
      return;
    }
    try {
      const permission = await Notification.requestPermission();
      const enabled = permission === 'granted';
      setDesktopAlertsEnabled(enabled);
      showToast(enabled ? 'Desktop order alerts are enabled while this seller portal is open.' : 'Desktop alerts were not enabled. You can still see new-order alerts inside the portal.', enabled ? 'success' : 'error');
    } catch {
      showToast('Unable to enable desktop alerts in this browser.', 'error');
    }
  };

  const sellerStatus = profileUnavailable ? 'unverified' : String(seller?.status || 'PENDING').toLowerCase();
  const isApproved = sellerStatus === 'approved';

  const inventoryBusy = refreshing || saving || !!productRemovalBusy;
  const reconcileInventory = async () => {
    try {
      const latest = await sellerApi.getSellerProducts();
      setProducts(latest.map(product => mapSellerProduct(product, seller)));
      setInventoryUnavailable(false);
      return true;
    } catch {
      setInventoryUnavailable(true);
      return false;
    }
  };

  const retryInventory = async () => {
    if (profileUnavailable || !seller) return load();
    if (inventoryBusy || inventoryRequest.current) return;
    inventoryRequest.current = true;
    setRefreshing(true);
    try {
      if (!await reconcileInventory()) showToast('Inventory is still unavailable. Try again later.', 'error');
    } finally {
      inventoryRequest.current = false;
      setRefreshing(false);
    }
  };

  const startEdit = (p: Product) => {
    if (!isApproved || inventoryBusy || inventoryUnavailable) return;
    setEditingId(p.id);
    setForm({
      title: p.title, category: p.category, mrp: String(p.mrp), sellerPrice: String(p.sellerPrice),
      additionalDiscount: String(p.additionalDiscountPercent || 0), stock: String(p.stock), unit: p.unit,
      image: p.image || '', description: p.description || '',
    });
    setActiveTab('add');
  };

  const submitProduct = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!isApproved || inventoryBusy || inventoryUnavailable || inventoryRequest.current) return;
    const mrp = Number(form.mrp), price = Number(form.sellerPrice), stock = Number(form.stock), discount = Number(form.additionalDiscount || 0);
    if (!form.title.trim() || !Number.isFinite(mrp) || !Number.isFinite(price) || mrp <= 0 || price <= 0) {
      showToast('Enter a valid product name, MRP and selling price.', 'error'); return;
    }
    if (price > mrp) { showToast('Seller price cannot be higher than MRP.', 'error'); return; }
    if (discount < 0 || discount > 100 || stock < 0) { showToast('Check discount and stock values.', 'error'); return; }

    const payload = {
      title: form.title.trim(), category: form.category, description: form.description.trim(),
      imageUrl: form.image.trim() || null, mrp, sellerPrice: price,
      additionalDiscountPercent: discount, stock: Math.floor(stock), unit: form.unit.trim() || '1 pc',
      tags: ['Kurali', form.category], isFeatured: false,
    };

    inventoryRequest.current = true;
    setSaving(true);
    try {
      const saved = editingId
        ? await sellerApi.updateSellerProduct(editingId, payload)
        : await sellerApi.createSellerProduct(payload);
      if (!saved) throw new Error('No response from seller service');
      const mapped = mapSellerProduct(saved, seller);
      setProducts(prev => editingId ? prev.map(p => p.id === mapped.id ? mapped : p) : [mapped, ...prev]);
      showToast(editingId ? 'Product updated successfully.' : 'Product published successfully.', 'success');
      setForm(emptyForm); setEditingId(null); setActiveTab('inventory');
    } catch (err: any) {
      const reconciled = await reconcileInventory();
      showToast((err?.message || 'Unable to confirm product save.') + (reconciled
        ? ' Your catalogue was refreshed. Check whether the product was saved before submitting again.'
        : ' Your catalogue could not be refreshed. Keep the form and verify the product list before retrying.'), 'error');
    } finally { inventoryRequest.current = false; setSaving(false); }
  };

  const removeProduct = async (id: string) => {
    if (!isApproved || inventoryBusy || inventoryUnavailable || inventoryRequest.current || !window.confirm('Remove this product from your store?')) return;
    inventoryRequest.current = true;
    setProductRemovalBusy(id);
    try {
      await sellerApi.deleteSellerProduct(id);
      setProducts(prev => prev.filter(p => p.id !== id));
      showToast('Product removed from inventory.', 'success');
    } catch (err: any) {
      const reconciled = await reconcileInventory();
      showToast((err?.message || 'Unable to confirm product removal.') + (reconciled
        ? ' Inventory was refreshed; verify whether the product is still listed before trying again.'
        : ' Inventory could not be refreshed. Verify the product status before retrying.'), 'error');
    }
    finally { inventoryRequest.current = false; setProductRemovalBusy(null); }
  };

  const addDiscount = async (e: React.FormEvent) => {
    e.preventDefault();
    if (discountActionBusy) return;
    const minBillAmount = Number(discountMin), value = Number(discountValue);
    if (!Number.isFinite(minBillAmount) || minBillAmount < 0 || !Number.isFinite(value) || value <= 0) {
      showToast('Enter valid discount values.', 'error'); return;
    }
    if (discountType === 'percentage' && value > 100) { showToast('Percentage cannot exceed 100%.', 'error'); return; }
    setDiscountActionBusy('create');
    try {
      const saved = await sellerApi.createSellerDiscount({
        minBillAmount,
        discountPercentage: discountType === 'percentage' ? value : null,
        flatDiscount: discountType === 'flat' ? value : null,
        description: discountDescription.trim() || (discountType === 'percentage' ? `${value}% OFF` : `₹${value} OFF`),
      });
      setDiscounts(prev => [...prev, saved].sort((a,b) => Number(a.minBillAmount)-Number(b.minBillAmount)));
      setDiscountDescription('');
      showToast('Bill discount rule added.', 'success');
    } catch (err: any) {
      let reconciled = false;
      try { setDiscounts((await sellerApi.getSellerDiscounts()) || []); reconciled = true; }
      catch { /* Keep last-known discount rules. */ }
      showToast((err?.message || 'Unable to confirm discount rule creation.') + (reconciled
        ? ' Discount rules were refreshed; check whether the rule exists before adding it again.'
        : ' Discount rules could not be refreshed. Verify the current rules before retrying.'), 'error');
    }
    finally { setDiscountActionBusy(null); }
  };

  const removeDiscount = async (ruleId: string) => {
    if (discountActionBusy) return;
    setDiscountActionBusy(ruleId);
    try {
      await sellerApi.deleteSellerDiscount(ruleId);
      setDiscounts(prev => prev.filter(d => d.ruleId !== ruleId));
      showToast('Discount rule removed.', 'success');
    } catch (err: any) {
      let reconciled = false;
      try { setDiscounts((await sellerApi.getSellerDiscounts()) || []); reconciled = true; }
      catch { /* Keep last-known discount rules. */ }
      showToast((err?.message || 'Unable to confirm discount rule removal.') + (reconciled
        ? ' Discount rules were refreshed; verify whether this rule remains before trying again.'
        : ' Discount rules could not be refreshed. Verify the rule status before retrying.'), 'error');
    }
    finally { setDiscountActionBusy(null); }
  };

  const canMutateOwnedRecord = () => {
    if (inventoryRequest.current) {
      showToast('Wait for the seller refresh or inventory update before continuing.', 'info');
      return false;
    }
    return !orderMutationInFlight.current && !ordersUnavailable && !profileUnavailable &&
      !!seller?.sellerId && (!user.sellerId || user.sellerId === seller.sellerId);
  };

  // A store approval decision stops new fulfilment, not resolution of the
  // seller's already-owned payments and refunds. Backend role/state checks remain authoritative.
  const canMutateOrder = () => isApproved && canMutateOwnedRecord();

  const decideOrderPayment = async (selection: {paymentId: string}, confirm: boolean) => {
    const payment = sellerPayments?.find(row => row === selection);
    if (!payment || paymentActionBusy || !canMutateOwnedRecord() ||
        payment.paymentStatus !== 'AWAITING_SELLER_CONFIRMATION' ||
        !isSubmissionRevision(payment.submissionRevision) || reviewed.current.has(payment.submissionRevision) ||
        pendingRevisions.current.get(payment.paymentId) !== payment.submissionRevision ||
        !orders.some(order => order.orderId === payment.orderId && order.sellerId === seller.sellerId)) return;
    orderMutationInFlight.current = true;
    orderRevision.current++;
    setPaymentActionBusy(payment.paymentId);
    const expected = confirm ? 'PAYMENT_CONFIRMED' : 'PAYMENT_REJECTED';
    const matches = (row: SellerPaymentRecord) => row?.paymentId === payment.paymentId &&
      row.orderId === payment.orderId && row.paymentStatus === expected &&
      row.expectedAmount === payment.expectedAmount && row.utrReference === payment.utrReference;
    const revision = payment.submissionRevision;
    let acknowledged = false;
    let message = 'Unable to confirm payment status.';
    try {
      const result = await sellerPaymentsApi.decidePayment(payment.paymentId, confirm, revision, confirm ? '' : 'Seller could not verify this UTR. Contact buyer for clarification.');
      acknowledged = matches(result);
      if (acknowledged) {
        reviewed.current.add(revision);
        if (confirm) confirmedPayments.current.add(payment.paymentId);
      }
    } catch (error: any) {
      if (error?.status === 409 || error?.status === 410) reviewed.current.add(revision);
      message = error?.message || message;
    }
    try {
      const latest = await sellerPaymentsApi.getPayments();
      const current = Array.isArray(latest) && latest.find(row => row?.paymentId === payment.paymentId);
      if (!current || current.orderId !== payment.orderId || !acceptPayments(latest, orders)) {
        throw new Error('Payment record unavailable');
      }
      if (acknowledged && matches(current)) {
        showToast(confirm ? 'Payment marked as received.' : 'Payment reference rejected.', 'success');
      } else {
        showToast(message + ' Payment records were refreshed; verify the current status before retrying.', 'error');
      }
    } catch {
      setSellerPayments(null);
      showToast('Unable to verify payment status. Refresh payment records before taking action.', 'error');
    } finally {
      orderMutationInFlight.current = false;
      setPaymentActionBusy(null);
    }
  };

  const refundPayment = async (paymentId: string, action: 'INITIATE'|'COMPLETE'|'REJECT', reference?: string) => {
    const payment = sellerPayments?.find(row => row.paymentId === paymentId);
    if (!canMutateOwnedRecord() || !payment ||
        !orders.some(order => order.orderId === payment.orderId && order.sellerId === seller.sellerId)) {
      throw new Error('Check the current seller and refresh before retrying.');
    }
    orderMutationInFlight.current = true;
    orderRevision.current++;
    setPaymentActionBusy(paymentId);
    try {
      let failure = '';
      try { await sellerPaymentsApi.updateRefund(paymentId, action, reference); }
      catch (error: any) { failure = error?.message || 'Unable to confirm refund status.'; }
      const records = await sellerPaymentsApi.getPayments().catch(() => null);
      if (!acceptPayments(records, orders)) throw new Error('Refresh and verify the refund status before retrying.');
      if (failure) showToast(failure, 'error');
      return !failure;
    } finally {
      orderMutationInFlight.current = false;
      setPaymentActionBusy(null);
    }
  };

  const advanceOrder = async (order: any) => {
    if (!canMutateOrder() || order.sellerId !== seller.sellerId) return;
    orderMutationInFlight.current = true;
    const current = String(order.status).toUpperCase();
    const next = current === 'PLACED' ? 'ACCEPTED_BY_SELLER'
      : current === 'ACCEPTED_BY_SELLER' ? 'READY_FOR_PICKUP'
      : current === 'PICKED_UP' ? 'CANCELLED' : null;
    if (!next) { orderMutationInFlight.current = false; return; }
    if (next === 'CANCELLED' && !window.confirm(
      'Cancel this order after rider pickup? The buyer will be refunded the full paid amount and the seller remains responsible only for the rider payout. Continue?'
    )) { orderMutationInFlight.current = false; return; }
    orderRevision.current++;
    setOrderActionBusy(String(order.orderId));
    try {
      const saved = await sellerApi.updateSellerOrderStatus(order.orderId, next);
      if (saved?.orderId !== order.orderId || saved?.sellerId !== seller.sellerId || saved?.status !== next ||
          !Array.isArray(saved?.items)) throw new Error('Order update not confirmed.');
      setOrders(prev => prev.map(o => o.orderId === order.orderId ? saved : o));
      showToast(next === 'ACCEPTED_BY_SELLER' ? 'Order accepted.'
        : next === 'READY_FOR_PICKUP' ? 'Order marked ready for pickup.'
        : 'Seller-fault cancellation recorded. Full buyer refund requested; rider payout remains payable.', 'success');
    } catch (err: any) {
      try {
        const latest = await sellerApi.getSellerOrders(seller.sellerId);
        setOrders(latest);
        showToast((err?.message || 'Unable to confirm order status.') + ' Orders were refreshed; verify the current status before retrying.', 'error');
      } catch {
        setOrdersUnavailable(true);
        showToast('Order update uncertain. Refresh orders before retrying.', 'error');
      }
    }
    finally { orderMutationInFlight.current = false; setOrderActionBusy(null); }
  };

  const markOrderItemsUnavailable = async (order: any, items: Array<{itemId:string;unavailableQuantity:number}>, reason: string): Promise<boolean> => {
    const orderId = String(order.orderId);
    if (adjustmentActionBusy || !canMutateOrder() || order.sellerId !== seller.sellerId ||
        order.status !== 'ACCEPTED_BY_SELLER') return false;
    if (queueUnavailable) {
      showToast('Refresh the refund queue before reporting unavailable items.', 'error');
      return false;
    }
    if (!adjustmentIdempotencyKeys.current[orderId]) {
      adjustmentIdempotencyKeys.current[orderId] = typeof crypto !== 'undefined' && 'randomUUID' in crypto
        ? crypto.randomUUID()
        : `seller-adjust-${orderId}-${Date.now()}`;
    }
    orderMutationInFlight.current = true;
    orderRevision.current++;
    setAdjustmentActionBusy(orderId);
    try {
      let confirmed = false;
      let message = 'Unable to confirm unavailable items.';
      try {
        const saved = await sellerApi.createSellerOrderAdjustment(orderId, items, reason, adjustmentIdempotencyKeys.current[orderId]);
        confirmed = saved?.orderId === orderId && typeof saved.batchId === 'string' && !!saved.batchId.trim();
        if (confirmed) delete adjustmentIdempotencyKeys.current[orderId];
      } catch (error: any) {
        // Keep the original key for a deliberate retry after an uncertain write.
        message = error?.message || message;
      }
      const [list, queue] = await Promise.allSettled([
        sellerApi.getSellerOrders(seller.sellerId), sellerApi.getSellerOrderAdjustments(),
      ]);
      setOrdersUnavailable(list.status !== 'fulfilled');
      setQueueUnavailable(queue.status !== 'fulfilled');
      if (list.status === 'fulfilled') setOrders(list.value);
      if (queue.status === 'fulfilled') setOrderAdjustments(queue.value);
      const refreshed = list.status === 'fulfilled' && queue.status === 'fulfilled';
      if (confirmed && refreshed) showToast('Unavailable item quantities saved.', 'success');
      else showToast((confirmed ? 'Unavailable item quantities saved.' : message) + (refreshed
        ? ' Check the refreshed order and refund queue before retrying the same selection.'
        : ' Refresh and verify the order and refund queue before continuing.'), confirmed ? 'info' : 'error');
      return confirmed;
    } finally {
      orderMutationInFlight.current = false;
      setAdjustmentActionBusy(null);
    }
  };

  const mutateOrderRefund = async (batchId: string, action: 'start'|'complete'|'failed', value = '') => {
    if (adjustmentActionBusy || queueUnavailable || !canMutateOrder()) return;
    orderMutationInFlight.current = true;
    orderRevision.current++;
    setAdjustmentActionBusy(batchId);
    let failure = '';
    try {
      if (action === 'start') await sellerApi.startSellerOrderRefund(batchId, value);
      else if (action === 'complete') await sellerApi.completeSellerOrderRefund(batchId, value);
      else await sellerApi.failSellerOrderRefund(batchId, value, true);
    } catch (error: any) {
      failure = error?.message || 'Unable to confirm refund status.';
    }
    try {
      setOrderAdjustments(await sellerApi.getSellerOrderAdjustments());
      if (failure) {
        showToast(failure + ' Refund records were refreshed; verify the current state before retrying.', 'error');
        return;
      }
      showToast(action === 'complete' ? 'Seller-reported refund reference recorded.' : action === 'failed' ? 'Refund attempt returned to ready after confirming no transfer completed.' : 'Refund attempt started. Execute the transfer outside KuraliUpdates.', 'success');
    } catch {
      setQueueUnavailable(true);
      showToast((failure || 'Refund update submitted.') + ' Refresh and verify the queue before continuing.', failure ? 'error' : 'info');
    } finally {
      orderMutationInFlight.current = false;
      setAdjustmentActionBusy(null);
    }
  };

  const sellerProducts = useMemo(() => products, [products]);
  const filteredProducts = useMemo(
    () => filterSellerProducts(sellerProducts, inventorySearch, inventoryStockFilter),
    [sellerProducts, inventorySearch, inventoryStockFilter],
  );
  const orderBuckets = useMemo(() => sellerOrderBuckets(orders), [orders]);
  const hideOrders = ordersUnavailable || profileUnavailable || !!(user.sellerId && user.sellerId !== seller?.sellerId);
  const { completed: completedOrders, incoming: incomingOrders, awaitingAcceptance, awaitingPickup } = orderBuckets;
  const sellerChats = useMemo(() => chats.filter(chat => chat.sellerId === (seller?.sellerId || seller?.id || user.sellerId)
    && ['PENDING_SELLER', 'PENDING_BUYER', 'ACCEPTED'].includes(String(chat.bargainStatus || (chat.currentAgreedPrice != null ? 'ACCEPTED' : 'PENDING_SELLER')).toUpperCase())), [chats, seller?.sellerId, seller?.id, user.sellerId]);
  const pendingOffers = useMemo(() => sellerChats.reduce((count, chat) => count + chat.messages.filter(message => message.offer?.status === 'pending' && message.offer.senderRole === 'buyer').length, 0), [sellerChats]);
  const { lowStock: lowStockProducts, outOfStock: outOfStockProducts } = useMemo(() => sellerStockBuckets(products), [products]);
  const filteredOrders = useMemo(
    () => filterSellerOrders(orders, orderSearch, orderStatusFilter),
    [orders, orderSearch, orderStatusFilter],
  );

  if (loading) return <div className="p-10 text-center text-sm font-bold text-slate-500">Loading your store…</div>;

  return (
    <div className="seller-experience w-full min-w-0 space-y-6 overflow-x-clip">
      {loadWarning && (
        <div role="status" aria-live="polite" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
          <span>{loadWarning}</span>
          <SellerActionButton type="button" onClick={() => void load()} pending={refreshing} pendingLabel="Refreshing…" className="rounded-lg border border-amber-300 bg-white px-3 py-2 font-bold">Retry</SellerActionButton>
        </div>
      )}
      {!profileUnavailable && !isApproved && (
        <section className="rounded-2xl border border-amber-200 bg-amber-50 p-4 sm:p-5">
          <div className="flex flex-wrap items-center justify-between gap-3"><div><h2 className="text-sm font-extrabold text-amber-950">Seller application · {String(onboardingStatus?.status || seller?.status || 'PENDING').replaceAll('_',' ')}</h2><p className="mt-1 text-xs text-amber-900">Your shop remains inactive until admin approval and verification of applicable documents.</p></div><button type="button" onClick={()=>void load()} className="rounded-lg border border-amber-300 bg-white px-3 py-2 text-xs font-bold text-amber-900">Refresh status</button></div>
          {onboardingError && <p role="alert" className="mt-2 text-xs text-rose-800">{onboardingError}</p>}
          <div className="mt-3 space-y-2">{sellerDocuments.map((doc:any)=><div key={doc.documentId} className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-white p-3"><div><p className="text-xs font-bold text-slate-800">{String(doc.documentType).replaceAll('_',' ')}</p><p className="text-[10px] text-slate-500">{doc.fileName}</p>{doc.rejectionReason&&<p className="mt-1 text-xs text-rose-700">Correction requested: {doc.rejectionReason}</p>}</div><span className="rounded-full bg-slate-100 px-2 py-1 text-[10px] font-bold">{doc.verificationStatus || 'PENDING'}</span></div>)}</div>
          {sellerDocuments.some((doc:any)=>doc.verificationStatus==='REJECTED') && <div className="mt-3 rounded-xl border border-rose-200 bg-white p-3"><p className="text-xs font-bold">Upload a corrected document</p><div className="mt-2 grid gap-2 sm:grid-cols-3"><select value={documentUploadType} onChange={event=>setDocumentUploadType(event.target.value)} className="min-h-10 rounded-lg border px-2 text-xs"><option value="">Document type</option>{[...new Set(sellerDocuments.filter((doc:any)=>doc.verificationStatus==='REJECTED').map((doc:any)=>doc.documentType))].map((type:any)=><option key={type} value={type}>{String(type).replaceAll('_',' ')}</option>)}</select><input type="file" accept="application/pdf,image/jpeg,image/png" onChange={event=>setDocumentUploadFile(event.target.files?.[0]||null)} className="min-h-10 min-w-0 rounded-lg border p-1 text-xs"/><SellerActionButton type="button" onClick={() => void uploadCorrectionDocument()} disabled={!documentUploadType || !documentUploadFile} pending={documentUploadBusy} pendingLabel="Uploading document…" className="min-h-10 rounded-lg bg-slate-900 px-3 text-xs font-bold text-white">Upload correction</SellerActionButton></div></div>}
        </section>
      )}

      <SellerPortalHeader
        storeName={seller?.storeName || 'Your Store'} status={sellerStatus}
        ownerName={seller?.ownerName || user.name} locality={seller?.locality || user.locality}
        isApproved={isApproved} storeOpen={seller?.storeOpen !== false}
        inventoryBusy={inventoryBusy}
        productCount={inventoryUnavailable ? null : sellerProducts.length} orderCount={hideOrders ? '—' : orders.length} rating={seller?.rating || 0}
        sellerId={seller?.sellerId} refreshing={refreshing}
        alertsEnabled={soundAlertsEnabled} desktopAlertsEnabled={desktopAlertsEnabled}
        onRefresh={() => void load()}
        onAddInventory={() => { setEditingId(null); setForm(emptyForm); setActiveTab('add'); }}
        onManageStore={() => setActiveTab('settings')}
        onEnableAlerts={() => void enableDesktopAlerts()}
      />

      {pendingSellerAlerts.length > 0 && <section aria-live="assertive" aria-label="Seller alerts" className="mb-4 space-y-2 rounded-2xl border-2 border-amber-400 bg-amber-50 p-4">
        <div className="flex flex-wrap items-center justify-between gap-2"><h2 className="text-sm font-black text-amber-950">New activity needs your attention</h2><span className="rounded-full bg-amber-200 px-2 py-1 text-[10px] font-extrabold text-amber-950">{pendingSellerAlerts.length} alert{pendingSellerAlerts.length === 1 ? '' : 's'}</span></div>
        <p className="text-xs text-amber-900">{soundAlertsEnabled ? 'This alert will ring every 8 seconds until you acknowledge it. Keep this page open for live alerts.' : 'Tap Enable sound & desktop alerts once to allow ringing. Keep this page open for live alerts.'}</p>
        {pendingSellerAlerts.map(alert => <div key={alert.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-amber-200 bg-white p-3"><p className="text-xs font-bold text-slate-900">{alert.message}</p><div className="flex gap-2"><button type="button" onClick={() => { setActiveTab(alert.kind === 'issue' ? 'complaints' : 'orders'); acknowledgeSellerAlert(alert.id); }} className="min-h-9 rounded-lg bg-amber-800 px-3 py-2 text-xs font-bold text-white">View</button><button type="button" onClick={() => acknowledgeSellerAlert(alert.id)} className="min-h-9 rounded-lg border border-slate-300 px-3 py-2 text-xs font-bold text-slate-700">Acknowledge</button></div></div>)}
      </section>}
      {complaintSummary?.complaintSuspended && <div role="alert" className="rounded-2xl border border-rose-300 bg-rose-50 p-4 text-rose-900"><p className="text-sm font-extrabold">New orders are suspended due to unresolved customer issues</p><p className="mt-1 text-xs">You have {complaintSummary.unresolvedComplaintCount} unresolved complaints. Resolve or respond to cases in Customer issues. Existing orders remain available.</p><button type="button" onClick={() => setActiveTab('complaints')} className="mt-3 rounded-lg bg-rose-700 px-3 py-2 text-xs font-bold text-white">Open customer issues</button></div>}
      {!complaintSummary?.complaintSuspended && complaintSummary && complaintSummary.unresolvedComplaintCount > 0 && complaintSummary.unresolvedComplaintCount >= complaintSummary.suspensionThreshold - 1 && <div role="status" className="rounded-2xl border border-amber-300 bg-amber-50 p-3 text-xs text-amber-900"><strong>Customer issue warning:</strong> {complaintSummary.unresolvedComplaintCount} of {complaintSummary.suspensionThreshold} unresolved complaints. Your store is close to new-order suspension. <button type="button" onClick={() => setActiveTab('complaints')} className="font-extrabold underline">Review issues</button></div>}
      <SellerWorkspaceNavigation
        activeTab={activeTab}
        onChange={setActiveTab}
        orderCount={hideOrders ? 0 : incomingOrders.length}
        productCount={inventoryUnavailable ? undefined : sellerProducts.length}
        chatCount={sellerChats.length}
        complaintCount={complaintSummary?.unresolvedComplaintCount || 0}
        isEditing={!!editingId}
      />


      {['payments', 'orders'].includes(activeTab) && (!sellerPayments || hideOrders) && (!hideOrders || activeTab !== 'orders') && (
        <div role="alert" className="flex flex-wrap items-center gap-3 rounded-xl bg-amber-50 p-4 text-sm text-amber-950">
          Payment records unavailable. Verify the latest status before making a decision.
          <button type="button" disabled={refreshing || !!paymentActionBusy} onClick={() => void load()}
            className="min-h-11 rounded-xl border border-amber-800 px-4 font-bold focus-visible:outline-2">Retry payments</button>
        </div>
      )}
      {(hideOrders || queueUnavailable) && ['orders', 'overview'].includes(activeTab) && (
        <div role="alert" className="flex flex-wrap items-center gap-3 rounded-xl bg-amber-50 p-4 text-sm text-amber-950">
          {hideOrders ? 'Order status unavailable. Refresh before taking action.' : 'Refund queue unavailable. Refresh before adjusting items or refunds.'}
          <button type="button" disabled={refreshing} onClick={() => void load()}
            className="min-h-11 rounded-xl border border-amber-800 px-4 font-bold focus-visible:outline-2">
            {refreshing ? 'Refreshing…' : 'Retry orders'}
          </button>
        </div>
      )}
      {activeTab === 'overview' && (
        <SellerWorkspaceLoader>
        <SellerOverviewWorkspace
          ordersUnavailable={hideOrders}
          inventoryUnavailable={inventoryUnavailable}
          inventoryBusy={inventoryBusy || !isApproved}
          onStockFilter={filter => { setInventorySearch(''); setInventoryStockFilter(filter); setActiveTab('inventory'); }}
          preparing={awaitingPickup}
          awaitingAcceptance={awaitingAcceptance}
          awaitingPickup={orderBuckets.readyForPickup}
          lowStockProducts={lowStockProducts}
          outOfStockProducts={outOfStockProducts}
          onNavigate={setActiveTab}
          onEditProduct={startEdit}
          onFilterOrders={(status, search = '') => { setOrderSearch(search); setOrderStatusFilter(status); setActiveTab('orders'); }}
        />
        </SellerWorkspaceLoader>
      )}

      {activeTab === 'chats' && (
        <SellerWorkspaceLoader>
          <SellerChatsWorkspace chats={sellerChats} onOpenChat={setActiveChatId} />
        </SellerWorkspaceLoader>
      )}

      <NegotiationChatModal />

      {inventoryUnavailable && (
        <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-amber-50 p-3 text-sm text-amber-950">
          <span>{profileUnavailable
            ? 'Seller profile unverified. Refresh to check approval and inventory before making changes.'
            : 'Inventory unavailable. Refresh to verify stock before making changes.'}</span>
          <SellerActionButton onClick={() => void retryInventory()} pending={refreshing} pendingLabel="Refreshing…" className="ku-ui-control rounded-xl border bg-white px-3 font-bold">Retry inventory</SellerActionButton>
        </div>
      )}
      {activeTab === 'inventory' && !inventoryUnavailable && (
        <SellerWorkspaceLoader>
        <SellerInventoryWorkspace
          products={filteredProducts}
          totalProducts={sellerProducts.length}
          search={inventorySearch}
          stockFilter={inventoryStockFilter}
          isApproved={isApproved}
          busy={inventoryBusy}
          removalBusy={productRemovalBusy}
          lowStockCount={lowStockProducts.length}
          outOfStockCount={outOfStockProducts.length}
          onSearchChange={setInventorySearch}
          onStockFilterChange={setInventoryStockFilter}
          onAddProduct={() => { setEditingId(null); setForm(emptyForm); setActiveTab('add'); }}
          onEditProduct={startEdit}
          onRemoveProduct={id => void removeProduct(id)}
        />
        </SellerWorkspaceLoader>
      )}

      {activeTab === 'add' && (
        <SellerProductFormWorkspace form={form} editing={!!editingId} saving={saving} isApproved={isApproved && !inventoryUnavailable && !inventoryBusy}
          onChange={patch => setForm(current => ({ ...current, ...patch }))} onSubmit={submitProduct}
          onCancel={() => { setEditingId(null); setForm(emptyForm); setActiveTab('inventory'); }} />
      )}

      <SellerPaymentContext.Provider value={{payments: hideOrders ? null : sellerPayments, pending: paymentActionBusy,
        refreshing, refresh: load, decide: decideOrderPayment, refund: refundPayment}}>
        {activeTab === 'payments' && <SellerWorkspaceLoader><SellerPaymentWorkspace /></SellerWorkspaceLoader>}
      </SellerPaymentContext.Provider>
      {activeTab === 'returns' && <SellerWorkspaceLoader><SellerReturnsWorkspace /></SellerWorkspaceLoader>}
      {activeTab === 'complaints' && <SellerWorkspaceLoader><SellerComplaintsWorkspace /></SellerWorkspaceLoader>}
      {activeTab === 'purchase' && <SellerWorkspaceLoader><SellerPurchaseInvoiceWorkspace /></SellerWorkspaceLoader>}
      {activeTab === 'billing' && <SellerWorkspaceLoader><SellerBillingWorkspace /></SellerWorkspaceLoader>}

      {activeTab === 'settings' && (
        <SellerWorkspaceLoader>
          <SellerStoreSettingsWorkspace
            storeOpen={seller?.storeOpen !== false}
            address={seller?.address}
            locality={seller?.locality || user.locality}
            availabilitySaving={availabilitySaving}
            isApproved={isApproved}
            onToggleStore={() => void toggleStoreAvailability()}
            onEditAddress={() => setAddressEditorOpen(true)}
            onOpenPayments={() => setActiveTab('payments')}
          />
        </SellerWorkspaceLoader>
      )}

      {activeTab === 'orders' && !hideOrders && (
        <SellerWorkspaceLoader>
        <SellerOrdersWorkspace
          incomingOrders={incomingOrders}
          completedOrders={completedOrders}
          filteredOrders={filteredOrders}
          sellerPayments={sellerPayments}
          orderSearch={orderSearch}
          orderStatusFilter={orderStatusFilter}
          canAdvanceOrders={isApproved && !refreshing}
          orderActionBusy={orderActionBusy}
          paymentActionBusy={paymentActionBusy}
          onSearchChange={setOrderSearch}
          onStatusChange={setOrderStatusFilter}
          onAdvanceOrder={advanceOrder}
          onDecidePayment={decideOrderPayment}
          orderAdjustments={queueUnavailable ? [] : orderAdjustments}
          adjustmentActionBusy={adjustmentActionBusy}
          onMarkUnavailable={markOrderItemsUnavailable}
          onRevealRefund={async batchId => {
            try { return await sellerApi.revealSellerOrderRefundDestination(batchId); }
            catch (error: any) { showToast(error?.message || 'Unable to reveal refund destination.', 'error'); return {}; }
          }}
          onStartRefund={(batchId,version) => void mutateOrderRefund(batchId,'start',version)}
          onCompleteRefund={(batchId,reference) => void mutateOrderRefund(batchId,'complete',reference)}
          onFailRefund={(batchId,reason) => void mutateOrderRefund(batchId,'failed',reason)}
        />
        </SellerWorkspaceLoader>
      )}

      {addressEditorOpen && <SellerAddressEditor seller={seller} saving={addressSaving} onClose={() => setAddressEditorOpen(false)} onSave={saveShopAddress} />}

      {activeTab === 'discounts' && (
        <SellerWorkspaceLoader>
          <SellerDiscountsWorkspace
            discounts={discounts}
            discountMin={discountMin}
            discountType={discountType}
            discountValue={discountValue}
            discountDescription={discountDescription}
            discountActionBusy={discountActionBusy}
            isApproved={isApproved}
            onDiscountMinChange={setDiscountMin}
            onDiscountTypeChange={setDiscountType}
            onDiscountValueChange={setDiscountValue}
            onDiscountDescriptionChange={setDiscountDescription}
            onAddDiscount={addDiscount}
            onRemoveDiscount={ruleId => void removeDiscount(ruleId)}
          />
        </SellerWorkspaceLoader>
      )}
    </div>
  );
};