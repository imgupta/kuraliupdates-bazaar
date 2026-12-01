import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Store, PlusCircle, Package, ShoppingBag, Percent, Trash2, Pencil, RefreshCw, MessageSquare, Wallet, FileText } from 'lucide-react';
import { useApp } from '../../context/AppContext';
import { PRODUCT_CATEGORIES } from '../../data/initialData';
import { Product, Seller } from '../../types';
import { sellerApi } from '../../services/domains/sellerApi';
import { mapSellerProduct } from '../../entities/sellerProduct';
import { NegotiationChatModal } from '../../components/Buyer/NegotiationChatModal';





import { sellerPaymentsApi } from '../../services/domains/sellerPaymentsApi';
import { SellerAddressEditor } from '../../components/Seller/SellerAddressEditor';
import { SellerActionButton } from '../../components/Seller/SellerActionButton';
import { SellerWorkspaceNavigation } from '../../components/Seller/SellerWorkspaceNavigation';



import { SellerProductPricePreview } from '../../components/Seller/SellerProductPricePreview';
import { filterSellerOrders, filterSellerProducts, sellerOrderBuckets, sellerStockBuckets } from '../../entities/sellerDashboardSelectors';

const SellerOverviewWorkspace = React.lazy(() => import('../../components/Seller/SellerOverviewWorkspace').then(module => ({ default: module.SellerOverviewWorkspace })));
const SellerOrdersWorkspace = React.lazy(() => import('../../components/Seller/SellerOrdersWorkspace').then(module => ({ default: module.SellerOrdersWorkspace })));
const SellerInventoryWorkspace = React.lazy(() => import('../../components/Seller/SellerInventoryWorkspace').then(module => ({ default: module.SellerInventoryWorkspace })));
const SellerPaymentWorkspace = React.lazy(() => import('../../components/Seller/SellerPaymentWorkspace').then(module => ({ default: module.SellerPaymentWorkspace })));
const SellerReturnsWorkspace = React.lazy(() => import('../../components/Seller/SellerReturnsWorkspace').then(module => ({ default: module.SellerReturnsWorkspace })));
const SellerComplaintsWorkspace = React.lazy(() => import('../../components/Seller/SellerComplaintsWorkspace').then(module => ({ default: module.SellerComplaintsWorkspace })));
const SellerPurchaseInvoiceWorkspace = React.lazy(() => import('../../components/Seller/SellerPurchaseInvoiceWorkspace').then(module => ({ default: module.SellerPurchaseInvoiceWorkspace })));
const SellerBillingWorkspace = React.lazy(() => import('../../components/Seller/SellerBillingWorkspace').then(module => ({ default: module.SellerBillingWorkspace })));

const SellerWorkspaceLoading: React.FC = () => (
  <div role="status" aria-live="polite" className="rounded-2xl border border-slate-200 bg-white p-6 text-sm text-slate-600">
    Loading workspace…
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

export const SellerDashboard: React.FC = () => {
  const { user, setIsSellerRegisterOpen, showToast, chats, setActiveChatId } = useApp();
  const [seller, setSeller] = useState<any | null>(null);
  const [products, setProducts] = useState<Product[]>([]);
  const [orders, setOrders] = useState<any[]>([]);
  const [sellerPayments, setSellerPayments] = useState<any[]>([]);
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
      if (sellerResult.status === 'rejected') throw sellerResult.reason;
      const remoteProducts = productsResult.status === 'fulfilled' ? productsResult.value : [];
      const remoteOrders = ordersResult.status === 'fulfilled' ? ordersResult.value : [];
      const remoteDiscounts = discountsResult.status === 'fulfilled' ? discountsResult.value : [];
      const remoteDocuments = documentsResult.status === 'fulfilled' ? documentsResult.value : [];
      const remoteOnboarding = onboardingResult.status === 'fulfilled' ? onboardingResult.value : null;
      const remotePayments = paymentsResult.status === 'fulfilled' ? paymentsResult.value : [];
      const remoteAdjustments = adjustmentsResult.status === 'fulfilled' ? adjustmentsResult.value : [];
      const remoteComplaintSummary = complaintSummaryResult.status === 'fulfilled' ? complaintSummaryResult.value : null;
      const partialFailures = results.slice(1).filter(result => result.status === 'rejected').length;
      setSeller(remoteSeller);
      setProducts((remoteProducts || []).map((p: any) => mapSellerProduct(p, remoteSeller)));
      setOrders(remoteOrders || []);
      setSellerPayments(remotePayments || []);
      setOrderAdjustments(remoteAdjustments || []);
      setComplaintSummary(remoteComplaintSummary);
      knownOrderIds.current = new Set((remoteOrders || []).map((order: any) => String(order.orderId || order.id)));
      knownOrderStatuses.current = new Map((remoteOrders || []).map((order: any) => [String(order.orderId || order.id), String(order.status || '').toUpperCase()]));
      knownComplaintCount.current = Number(remoteComplaintSummary?.unresolvedComplaintCount || 0);
      setDiscounts((remoteDiscounts || []).map((d: any) => ({ ...d })));
      setSellerDocuments(remoteDocuments || []);
      setOnboardingStatus(remoteOnboarding || null);
      setOnboardingError('');
      setLoadWarning(partialFailures ? 'Some seller information could not be refreshed. Retry to load the missing sections.' : '');
      if (!remoteSeller) showToast('Seller store profile could not be loaded. Please sign in again.', 'error');
    } finally {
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
      pollingInFlight.current = true;
      try {
        const latest = await sellerApi.getSellerOrders();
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
        if (latestPayments.status === 'fulfilled') setSellerPayments(latestPayments.value || []);
        if (latestAdjustments.status === 'fulfilled') setOrderAdjustments(latestAdjustments.value || []);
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
      } catch (error) { console.warn('Seller order notification refresh failed:', error); }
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

  const sellerStatus = String(seller?.status || 'PENDING').toLowerCase();
  const isApproved = sellerStatus === 'approved';

  const startEdit = (p: Product) => {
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
      let reconciled = false;
      try {
        const latest = await sellerApi.getSellerProducts();
        setProducts((latest || []).map((product: any) => mapSellerProduct(product, seller)));
        reconciled = true;
      } catch { /* Preserve the form and last-known catalogue. */ }
      showToast((err?.message || 'Unable to confirm product save.') + (reconciled
        ? ' Your catalogue was refreshed. Check whether the product was saved before submitting again.'
        : ' Your catalogue could not be refreshed. Keep the form and verify the product list before retrying.'), 'error');
    } finally { setSaving(false); }
  };

  const removeProduct = async (id: string) => {
    if (productRemovalBusy || !window.confirm('Remove this product from your store?')) return;
    setProductRemovalBusy(id);
    try {
      await sellerApi.deleteSellerProduct(id);
      setProducts(prev => prev.filter(p => p.id !== id));
      showToast('Product removed from inventory.', 'success');
    } catch (err: any) {
      let reconciled = false;
      try {
        const latest = await sellerApi.getSellerProducts();
        setProducts((latest || []).map((product: any) => mapSellerProduct(product, seller)));
        reconciled = true;
      } catch { /* Keep the last-known catalogue. */ }
      showToast((err?.message || 'Unable to confirm product removal.') + (reconciled
        ? ' Inventory was refreshed; verify whether the product is still listed before trying again.'
        : ' Inventory could not be refreshed. Verify the product status before retrying.'), 'error');
    }
    finally { setProductRemovalBusy(null); }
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

  const decideOrderPayment = async (payment: any, confirm: boolean) => {
    if (paymentActionBusy) return;
    setPaymentActionBusy(payment.paymentId);
    try {
      await sellerPaymentsApi.decidePayment(payment.paymentId, confirm, confirm ? '' : 'Seller could not verify this UTR. Contact buyer for clarification.');
      const latest = await sellerPaymentsApi.getPayments();
      setSellerPayments(latest || []);
      showToast(confirm ? 'Payment marked as received.' : 'Payment reference rejected.', 'success');
    } catch (error: any) {
      try { setSellerPayments((await sellerPaymentsApi.getPayments()) || []); } catch { /* Keep the last known state and require a manual refresh. */ }
      showToast((error?.message || 'Unable to confirm payment status.') + ' Payment records were refreshed; verify the current status before retrying.', 'error');
    }
    finally { setPaymentActionBusy(null); }
  };

  const advanceOrder = async (order: any) => {
    if (orderMutationInFlight.current) return;
    orderMutationInFlight.current = true;
    const next = String(order.status).toUpperCase() === 'PLACED' ? 'ACCEPTED_BY_SELLER' : 'READY_FOR_PICKUP';
    setOrderActionBusy(String(order.orderId));
    try {
      const saved = await sellerApi.updateSellerOrderStatus(order.orderId, next);
      setOrders(prev => prev.map(o => o.orderId === order.orderId ? saved : o));
      showToast(next === 'ACCEPTED_BY_SELLER' ? 'Order accepted.' : 'Order marked ready for pickup.', 'success');
    } catch (err: any) {
      try { setOrders((await sellerApi.getSellerOrders()) || []); } catch { /* Keep the last known state and require a manual refresh. */ }
      showToast((err?.message || 'Unable to confirm order status.') + ' Orders were refreshed; verify the current status before retrying.', 'error');
    }
    finally { orderMutationInFlight.current = false; setOrderActionBusy(null); }
  };

  const markOrderItemsUnavailable = async (order: any, items: Array<{itemId:string;unavailableQuantity:number}>, reason: string): Promise<boolean> => {
    const orderId = String(order.orderId);
    if (adjustmentActionBusy || orderMutationInFlight.current) return false;
    if (!adjustmentIdempotencyKeys.current[orderId]) {
      adjustmentIdempotencyKeys.current[orderId] = typeof crypto !== 'undefined' && 'randomUUID' in crypto
        ? crypto.randomUUID()
        : `seller-adjust-${orderId}-${Date.now()}`;
    }
    orderMutationInFlight.current = true;
    setAdjustmentActionBusy(orderId);
    try {
      await sellerApi.createSellerOrderAdjustment(orderId, items, reason, adjustmentIdempotencyKeys.current[orderId]);
      delete adjustmentIdempotencyKeys.current[orderId];
      try {
        const [latestOrders, latestAdjustments] = await Promise.all([
          sellerApi.getSellerOrders(), sellerApi.getSellerOrderAdjustments(),
        ]);
        setOrders(latestOrders || []);
        setOrderAdjustments(latestAdjustments || []);
        showToast('Unavailable item quantities saved.', 'success');
      } catch {
        showToast('Unavailable item quantities were submitted. Refresh the order and refund queue to confirm the updated server state.', 'info');
      }
      return true;
    } catch (error: any) {
      try {
        const [latestOrders, latestAdjustments] = await Promise.all([
          sellerApi.getSellerOrders(), sellerApi.getSellerOrderAdjustments(),
        ]);
        setOrders(latestOrders || []);
        setOrderAdjustments(latestAdjustments || []);
      } catch { /* Keep the idempotency key so an uncertain retry cannot create a second adjustment. */ }
      showToast((error?.message || 'Unable to confirm unavailable items.') + ' The order and adjustment list were refreshed. Retry with the same selection only after checking the current status.', 'error');
      return false;
    } finally {
      orderMutationInFlight.current = false;
      setAdjustmentActionBusy(null);
    }
  };

  const mutateOrderRefund = async (batchId: string, action: 'start'|'complete'|'failed', value = '') => {
    if (adjustmentActionBusy) return;
    setAdjustmentActionBusy(batchId);
    try {
      if (action === 'start') await sellerApi.startSellerOrderRefund(batchId, value);
      else if (action === 'complete') await sellerApi.completeSellerOrderRefund(batchId, value);
      else await sellerApi.failSellerOrderRefund(batchId, value, true);
      setOrderAdjustments((await sellerApi.getSellerOrderAdjustments()) || []);
      showToast(action === 'complete' ? 'Seller-reported refund reference recorded.' : action === 'failed' ? 'Refund attempt returned to ready after confirming no transfer completed.' : 'Refund attempt started. Execute the transfer outside KuraliUpdates.', 'success');
    } catch (error: any) {
      try { setOrderAdjustments((await sellerApi.getSellerOrderAdjustments()) || []); } catch { /* Keep last-known state. */ }
      showToast((error?.message || 'Unable to confirm refund status.') + ' Refund records were refreshed; verify the current state before retrying.', 'error');
    } finally { setAdjustmentActionBusy(null); }
  };

  const sellerProducts = useMemo(() => products, [products]);
  const filteredProducts = useMemo(
    () => filterSellerProducts(sellerProducts, inventorySearch, inventoryStockFilter),
    [sellerProducts, inventorySearch, inventoryStockFilter],
  );
  const orderBuckets = useMemo(() => sellerOrderBuckets(orders), [orders]);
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
      {!isApproved && (
        <section className="rounded-2xl border border-amber-200 bg-amber-50 p-4 sm:p-5">
          <div className="flex flex-wrap items-center justify-between gap-3"><div><h2 className="text-sm font-extrabold text-amber-950">Seller application · {String(onboardingStatus?.status || seller?.status || 'PENDING').replaceAll('_',' ')}</h2><p className="mt-1 text-xs text-amber-900">Your shop remains inactive until admin approval and verification of applicable documents.</p></div><button type="button" onClick={()=>void load()} className="rounded-lg border border-amber-300 bg-white px-3 py-2 text-xs font-bold text-amber-900">Refresh status</button></div>
          {onboardingError && <p role="alert" className="mt-2 text-xs text-rose-800">{onboardingError}</p>}
          <div className="mt-3 space-y-2">{sellerDocuments.map((doc:any)=><div key={doc.documentId} className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-white p-3"><div><p className="text-xs font-bold text-slate-800">{String(doc.documentType).replaceAll('_',' ')}</p><p className="text-[10px] text-slate-500">{doc.fileName}</p>{doc.rejectionReason&&<p className="mt-1 text-xs text-rose-700">Correction requested: {doc.rejectionReason}</p>}</div><span className="rounded-full bg-slate-100 px-2 py-1 text-[10px] font-bold">{doc.verificationStatus || 'PENDING'}</span></div>)}</div>
          {sellerDocuments.some((doc:any)=>doc.verificationStatus==='REJECTED') && <div className="mt-3 rounded-xl border border-rose-200 bg-white p-3"><p className="text-xs font-bold">Upload a corrected document</p><div className="mt-2 grid gap-2 sm:grid-cols-3"><select value={documentUploadType} onChange={event=>setDocumentUploadType(event.target.value)} className="min-h-10 rounded-lg border px-2 text-xs"><option value="">Document type</option>{[...new Set(sellerDocuments.filter((doc:any)=>doc.verificationStatus==='REJECTED').map((doc:any)=>doc.documentType))].map((type:any)=><option key={type} value={type}>{String(type).replaceAll('_',' ')}</option>)}</select><input type="file" accept="application/pdf,image/jpeg,image/png" onChange={event=>setDocumentUploadFile(event.target.files?.[0]||null)} className="min-h-10 min-w-0 rounded-lg border p-1 text-xs"/><SellerActionButton type="button" onClick={() => void uploadCorrectionDocument()} disabled={!documentUploadType || !documentUploadFile} pending={documentUploadBusy} pendingLabel="Uploading document…" className="min-h-10 rounded-lg bg-slate-900 px-3 text-xs font-bold text-white">Upload correction</SellerActionButton></div></div>}
        </section>
      )}

      <div className="bg-gradient-to-r from-blue-700 via-indigo-700 to-blue-800 rounded-3xl p-6 sm:p-8 text-white shadow-xl">
        <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            <div className="w-16 h-16 rounded-2xl bg-white/10 flex items-center justify-center"><Store className="w-8 h-8 text-blue-200" /></div>
            <div>
              <div className="flex items-center gap-2 flex-wrap">
                <h1 className="text-xl sm:text-2xl font-black">{seller?.storeName || 'Your Store'}</h1>
                <span className="text-[10px] font-extrabold uppercase px-2.5 py-0.5 rounded-full bg-white/10 border border-white/20">{sellerStatus}</span>
              </div>
              <p className="text-xs text-blue-100 mt-1">Owner: <strong>{seller?.ownerName || user.name}</strong> • Locality: <strong>{seller?.locality || user.locality}</strong></p>
              {isApproved && (
                <div className="mt-3 flex flex-wrap items-center gap-2">
                  <span className={`rounded-full px-3 py-1 text-[11px] font-extrabold ${seller?.storeOpen === false ? 'bg-rose-500/20 text-rose-100' : 'bg-emerald-400/20 text-emerald-100'}`}>
                    Store {seller?.storeOpen === false ? 'Closed' : 'Open'}
                  </span>
                  <span className="text-[10px] text-blue-100">Manage availability and shop details in Store & support.</span>
                </div>
              )}
              {!isApproved && <p className="text-xs text-amber-200 mt-2">Inventory publishing is enabled only after Admin approval.</p>}
            </div>
          </div>
          <div className="flex w-full flex-wrap gap-2 sm:w-auto">
            <SellerActionButton type="button" onClick={() => void load()} pending={refreshing} pendingLabel="Refreshing…" className="min-w-0 flex-1 basis-[calc(50%-0.25rem)] px-3 py-2.5 bg-blue-800/60 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5 sm:basis-auto sm:flex-none"><RefreshCw className="w-4 h-4" />Refresh</SellerActionButton>
            <button onClick={() => { setEditingId(null); setForm(emptyForm); setActiveTab('add'); }} disabled={!isApproved} className="min-w-0 flex-1 basis-[calc(50%-0.25rem)] px-3 py-2.5 bg-white text-blue-800 font-bold rounded-xl text-xs disabled:opacity-50 flex items-center justify-center gap-1.5 sm:basis-auto sm:flex-none"><PlusCircle className="w-4 h-4" />Add Inventory</button>
            <button type="button" onClick={() => setActiveTab('settings')} className="min-w-0 flex-1 basis-full px-3 py-2.5 bg-blue-800/60 rounded-xl text-xs font-bold sm:basis-auto sm:flex-none">Manage store</button>
            <button type="button" onClick={() => void enableDesktopAlerts()} aria-pressed={soundAlertsEnabled && desktopAlertsEnabled} className="min-w-0 flex-1 basis-full rounded-xl border border-white/30 bg-white/10 px-3 py-2.5 text-xs font-bold sm:basis-auto sm:flex-none">{soundAlertsEnabled ? (desktopAlertsEnabled ? 'Sound & desktop alerts enabled' : 'Sound alerts enabled') : 'Enable sound & desktop alerts'}</button>
          </div>
        </div>
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-6 pt-6 border-t border-white/10">
          <div className="bg-white/10 p-3 rounded-2xl"><span className="text-[10px] uppercase font-bold text-blue-200 block">Listed Products</span><span className="text-xl font-black">{sellerProducts.length}</span></div>
          <div className="bg-white/10 p-3 rounded-2xl"><span className="text-[10px] uppercase font-bold text-blue-200 block">Total Orders</span><span className="text-xl font-black">{orders.length}</span></div>
          <div className="bg-white/10 p-3 rounded-2xl"><span className="text-[10px] uppercase font-bold text-blue-200 block">Rating</span><span className="text-xl font-black">★ {seller?.rating || 0}</span></div>
          <div className="bg-white/10 p-3 rounded-2xl"><span className="text-[10px] uppercase font-bold text-blue-200 block">Store ID</span><span className="text-sm font-black mt-1 block">{seller?.sellerId || '—'}</span></div>
        </div>
      </div>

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
        orderCount={incomingOrders.length}
        productCount={sellerProducts.length}
        chatCount={sellerChats.length}
        complaintCount={complaintSummary?.unresolvedComplaintCount || 0}
        isEditing={!!editingId}
      />


      {activeTab === 'overview' && (
        <React.Suspense fallback={<SellerWorkspaceLoading />}>
        <SellerOverviewWorkspace
          orders={orders}
          awaitingAcceptance={awaitingAcceptance}
          awaitingPickup={awaitingPickup}
          lowStockProducts={lowStockProducts}
          outOfStockProducts={outOfStockProducts}
          onNavigate={setActiveTab}
          onEditProduct={startEdit}
          onFilterOrders={status => { setOrderStatusFilter(status); setActiveTab('orders'); }}
        />
        </React.Suspense>
      )}

      {activeTab === 'chats' && (
        <div className="space-y-3">
          <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4">
            <p className="text-sm font-extrabold text-amber-900">Buyer bargaining inbox</p>
            <p className="mt-1 text-xs text-amber-800">Open a conversation to reply, counter, accept, or decline a buyer's offer. An accepted price is applied to the buyer's cart item only; your catalogue price is not changed.</p>
          </div>
          {sellerChats.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center">
              <MessageSquare className="mx-auto mb-3 h-10 w-10 text-slate-300" />
              <p className="text-sm font-bold text-slate-700">No bargaining chats yet</p>
              <p className="mt-1 text-xs text-slate-500">Buyer conversations sent to your store appear here across signed-in devices.</p>
            </div>
          ) : sellerChats.map(chat => {
            const pending = chat.messages.filter(message => message.offer?.status === 'pending' && message.offer.senderRole === 'buyer').length;
            const latest = chat.messages[chat.messages.length - 1];
            return (
              <button key={chat.id} onClick={() => setActiveChatId(chat.id)} className="w-full rounded-2xl border border-slate-200 bg-white p-4 text-left transition hover:border-blue-300 hover:shadow-sm">
                <div className="flex items-start gap-3">
                  <img src={chat.productImage} alt="" className="h-12 w-12 rounded-xl border border-slate-100 object-cover" />
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <p className="truncate text-sm font-extrabold text-slate-900">{chat.productTitle}</p>
                      {pending > 0 && <span className="rounded-full bg-amber-100 px-2 py-1 text-[10px] font-extrabold text-amber-800">{pending} offer{pending > 1 ? 's' : ''} to review</span>}
                    </div>
                    <p className="mt-1 text-xs text-slate-600">Buyer: {chat.buyerName}</p>
                    <p className="mt-1 truncate text-xs text-slate-500">{latest?.text || 'Conversation started'}</p>
                    {chat.currentAgreedPrice != null && <p className="mt-1 text-xs font-bold text-emerald-700">Agreed price: ₹{chat.currentAgreedPrice}</p>}
                  </div>
                </div>
              </button>
            );
          })}
          
        </div>
      )}

      <NegotiationChatModal />

      {activeTab === 'inventory' && (
        <React.Suspense fallback={<SellerWorkspaceLoading />}>
        <SellerInventoryWorkspace
          products={filteredProducts}
          totalProducts={sellerProducts.length}
          search={inventorySearch}
          stockFilter={inventoryStockFilter}
          isApproved={isApproved}
          removalBusy={productRemovalBusy}
          lowStockCount={lowStockProducts.length}
          outOfStockCount={outOfStockProducts.length}
          onSearchChange={setInventorySearch}
          onStockFilterChange={setInventoryStockFilter}
          onAddProduct={() => { setEditingId(null); setForm(emptyForm); setActiveTab('add'); }}
          onEditProduct={startEdit}
          onRemoveProduct={id => void removeProduct(id)}
        />
        </React.Suspense>
      )}

      {activeTab === 'add' && (
        <section className="max-w-3xl space-y-4 rounded-3xl border border-slate-200 bg-white p-4 sm:p-6" aria-labelledby="seller-product-form-title">
          <header>
            <h2 id="seller-product-form-title" className="text-base font-extrabold text-slate-950">{editingId ? 'Edit product' : 'Add a product'}</h2>
            <p className="mt-1 text-xs leading-relaxed text-slate-600">Add the details customers need, set your price and keep stock up to date.</p>
          </header>
          <form onSubmit={submitProduct} className="space-y-4 text-sm">
            <fieldset className="space-y-3 rounded-2xl border border-slate-200 p-3 sm:p-4">
              <legend className="px-1 text-sm font-extrabold text-slate-900">1. Product details</legend>
              <label className="block text-xs font-semibold text-slate-800">Product name / brand *
                <input value={form.title} onChange={e => setForm({ ...form, title: e.target.value })} placeholder="e.g. Amul Taaza Milk" className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm" required />
              </label>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <label className="block text-xs font-semibold text-slate-800">Product category
                  <select value={form.category} onChange={e => setForm({ ...form, category: e.target.value })} className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm">
                    {PRODUCT_CATEGORIES.map(category => <option key={category}>{category}</option>)}
                  </select>
                </label>
                <label className="block text-xs font-semibold text-slate-800">Pack size / selling unit
                  <input value={form.unit} onChange={e => setForm({ ...form, unit: e.target.value })} placeholder="e.g. 1 kg, 500 ml, 1 piece" className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm" />
                </label>
              </div>
              <label className="block text-xs font-semibold text-slate-800">Product image URL (optional)
                <input type="url" value={form.image} onChange={e => setForm({ ...form, image: e.target.value })} placeholder="https://…" className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm" />
              </label>
              <label className="block text-xs font-semibold text-slate-800">Product description (optional)
                <textarea rows={3} value={form.description} onChange={e => setForm({ ...form, description: e.target.value })} placeholder="Add product details customers should know" className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-3 text-sm" />
              </label>
            </fieldset>

            <fieldset className="space-y-3 rounded-2xl border border-slate-200 p-3 sm:p-4">
              <legend className="px-1 text-sm font-extrabold text-slate-900">2. Selling price</legend>
              <p className="text-xs leading-relaxed text-slate-600">Enter the MRP printed on the pack, then your store price. Any extra discount is applied to your store price.</p>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <label className="block text-xs font-semibold text-slate-800">MRP (₹) *
                  <input type="number" inputMode="decimal" min="0.01" step="0.01" value={form.mrp} onChange={e => setForm({ ...form, mrp: e.target.value })} placeholder="Printed MRP" className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm" required />
                </label>
                <label className="block text-xs font-semibold text-slate-800">Your store price (₹) *
                  <input type="number" inputMode="decimal" min="0.01" step="0.01" value={form.sellerPrice} onChange={e => setForm({ ...form, sellerPrice: e.target.value })} placeholder="Your price before extra discount" className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm" required />
                </label>
                <label className="block text-xs font-semibold text-slate-800">Extra discount (%)
                  <input type="number" inputMode="decimal" min="0" max="100" step="0.01" value={form.additionalDiscount} onChange={e => setForm({ ...form, additionalDiscount: e.target.value })} placeholder="0 if none" className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm" />
                </label>
              </div>
              <SellerProductPricePreview mrp={form.mrp} sellerPrice={form.sellerPrice} additionalDiscountPercent={form.additionalDiscount} />
            </fieldset>

            <fieldset className="space-y-3 rounded-2xl border border-slate-200 p-3 sm:p-4">
              <legend className="px-1 text-sm font-extrabold text-slate-900">3. Available stock</legend>
              <label className="block text-xs font-semibold text-slate-800">Quantity available
                <input id="seller-product-stock" type="number" inputMode="numeric" min="0" step="1" value={form.stock} onChange={e => setForm({ ...form, stock: e.target.value })} aria-describedby="seller-product-stock-help" className="mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm" />
                <span id="seller-product-stock-help" className="mt-1 block font-normal leading-relaxed text-slate-600">Enter how many units you physically have ready to sell. Use 0 when none are available. Unit: {form.unit.trim() || 'piece'}.</span>
              </label>
            </fieldset>

            <div className="flex flex-col gap-2 sm:flex-row">
              <SellerActionButton type="submit" pending={saving} pendingLabel="Saving product…" disabled={!isApproved} className="min-h-11 flex-1 rounded-xl bg-blue-700 px-4 py-3 font-bold text-white">
                {editingId ? 'Save product changes' : 'Publish product'}
              </SellerActionButton>
              {editingId && (
                <button type="button" onClick={() => { setEditingId(null); setForm(emptyForm); setActiveTab('inventory'); }} className="min-h-11 rounded-xl border border-slate-300 px-4 py-3 font-bold text-slate-800">
                  Cancel
                </button>
              )}
            </div>
          </form>
        </section>
      )}

      {activeTab === 'payments' && <React.Suspense fallback={<SellerWorkspaceLoading />}><SellerPaymentWorkspace /></React.Suspense>}
      {activeTab === 'returns' && <React.Suspense fallback={<SellerWorkspaceLoading />}><SellerReturnsWorkspace /></React.Suspense>}
      {activeTab === 'complaints' && <React.Suspense fallback={<SellerWorkspaceLoading />}><SellerComplaintsWorkspace /></React.Suspense>}
      {activeTab === 'purchase' && <React.Suspense fallback={<SellerWorkspaceLoading />}><SellerPurchaseInvoiceWorkspace /></React.Suspense>}
      {activeTab === 'billing' && <React.Suspense fallback={<SellerWorkspaceLoading />}><SellerBillingWorkspace /></React.Suspense>}

      {activeTab === 'settings' && (
        <section className="max-w-3xl space-y-4" aria-labelledby="seller-store-settings-title">
          <header>
            <h2 id="seller-store-settings-title" className="text-lg font-black text-slate-950">Store settings</h2>
            <p className="mt-1 text-xs text-slate-500">Manage when customers can place new orders and keep your shop location accurate.</p>
          </header>
          <div className="rounded-2xl border border-slate-200 bg-white p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="text-sm font-extrabold text-slate-900">Store availability</h3>
                <p className="mt-1 text-xs text-slate-500">Closing your store stops new orders. Existing orders can still be completed.</p>
                <p className="mt-2 text-xs font-bold">Current status: {seller?.storeOpen === false ? 'Closed' : 'Open'}</p>
              </div>
              <SellerActionButton type="button" onClick={() => void toggleStoreAvailability()} pending={availabilitySaving} pendingLabel="Updating store…" disabled={!isApproved} className="min-h-11 rounded-xl bg-slate-900 px-4 py-2 text-xs font-bold text-white">
                {seller?.storeOpen === false ? 'Open store' : 'Close store'}
              </SellerActionButton>
            </div>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="text-sm font-extrabold text-slate-900">Shop address</h3>
                <p className="mt-1 text-xs text-slate-600">{seller?.address || 'Address not available'}</p>
                <p className="mt-1 text-xs text-slate-500">{seller?.locality || user.locality || 'Locality not available'}</p>
                <p className="mt-2 text-[11px] text-amber-700">Changing the address resets location verification and may pause delivery until Admin re-verifies it.</p>
              </div>
              <button type="button" onClick={() => setAddressEditorOpen(true)} className="min-h-11 rounded-xl border border-slate-300 px-4 py-2 text-xs font-bold text-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600">Update shop address</button>
            </div>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4">
            <h3 className="text-sm font-extrabold text-slate-900">Payments and customer support</h3>
            <p className="mt-1 text-xs text-slate-500">Manage seller-direct UPI details and refund records under Payments & refunds. Customer complaints and buyer bargaining conversations are grouped under Store & support.</p>
            <button type="button" onClick={() => setActiveTab('payments')} className="mt-3 min-h-10 rounded-lg bg-blue-700 px-3 py-2 text-xs font-bold text-white">Open payments & refunds</button>
          </div>
        </section>
      )}

      {activeTab === 'orders' && (
        <React.Suspense fallback={<SellerWorkspaceLoading />}>
        <SellerOrdersWorkspace
          incomingOrders={incomingOrders}
          completedOrders={completedOrders}
          filteredOrders={filteredOrders}
          sellerPayments={sellerPayments}
          orderSearch={orderSearch}
          orderStatusFilter={orderStatusFilter}
          orderActionBusy={orderActionBusy}
          paymentActionBusy={paymentActionBusy}
          onSearchChange={setOrderSearch}
          onStatusChange={setOrderStatusFilter}
          onAdvanceOrder={advanceOrder}
          onDecidePayment={decideOrderPayment}
          orderAdjustments={orderAdjustments}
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
        </React.Suspense>
      )}

      {addressEditorOpen && <SellerAddressEditor seller={seller} saving={addressSaving} onClose={() => setAddressEditorOpen(false)} onSave={saveShopAddress} />}

      {activeTab === 'discounts' && (
        <div className="bg-white rounded-3xl border border-slate-200 p-6 max-w-xl space-y-5">
          <div className="flex items-center gap-3"><div className="w-10 h-10 rounded-2xl bg-amber-50 flex items-center justify-center"><Percent className="w-5 h-5 text-amber-600" /></div><div><h3 className="font-extrabold text-sm">Bill Discount Configuration</h3><p className="text-xs text-slate-500">These rules are stored against your seller account.</p></div></div>
          <form onSubmit={addDiscount} className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <label className="block text-xs font-semibold text-slate-700">Minimum bill amount (₹)
              <input type="number" min="0" step="1" value={discountMin} onChange={e=>setDiscountMin(e.target.value)} placeholder="e.g. 500" className="mt-1 w-full px-3 py-2 bg-slate-50 border rounded-xl text-xs" />
            </label>
            <label className="block text-xs font-semibold text-slate-700">Discount type
              <select value={discountType} onChange={e=>setDiscountType(e.target.value as any)} className="mt-1 w-full px-3 py-2 bg-slate-50 border rounded-xl text-xs"><option value="percentage">Percentage OFF</option><option value="flat">Flat ₹ OFF</option></select>
            </label>
            <label className="block text-xs font-semibold text-slate-700">Discount value ({discountType === 'percentage' ? '%' : '₹'})
              <input type="number" min="0.01" step="0.01" value={discountValue} onChange={e=>setDiscountValue(e.target.value)} placeholder={discountType === 'percentage' ? 'e.g. 5' : 'e.g. 50'} className="mt-1 w-full px-3 py-2 bg-slate-50 border rounded-xl text-xs" />
            </label>
            <label className="block text-xs font-semibold text-slate-700">Description (optional)
              <input value={discountDescription} onChange={e=>setDiscountDescription(e.target.value)} placeholder="e.g. Weekend offer" className="mt-1 w-full px-3 py-2 bg-slate-50 border rounded-xl text-xs" />
            </label>
            <SellerActionButton type="submit" pending={discountActionBusy==='create'} disabled={!isApproved || !!discountActionBusy} pendingLabel="Adding discount…" className="sm:col-span-2 py-2.5 bg-blue-600 text-white rounded-xl text-xs font-bold">Add Discount Rule</SellerActionButton>
          </form>
          <div className="space-y-2">{discounts.length === 0 ? <p className="text-xs text-slate-400 bg-slate-50 rounded-xl p-3">No discount rules configured.</p> : discounts.map(d=><div key={d.ruleId} className="flex items-center justify-between p-3 bg-slate-50 rounded-xl border"><div><p className="text-xs font-bold">Orders above ₹{Number(d.minBillAmount).toFixed(0)} → {d.discountPercentage != null ? `${d.discountPercentage}% OFF` : `₹${d.flatDiscount} OFF`}</p><p className="text-[11px] text-slate-500">{d.description}</p></div><SellerActionButton type="button" onClick={() => void removeDiscount(d.ruleId)} disabled={!!discountActionBusy && discountActionBusy !== d.ruleId} pending={discountActionBusy===d.ruleId} pendingLabel="Removing…" className="p-2 text-rose-600 hover:bg-rose-50 rounded-lg"><Trash2 className="w-4 h-4"/></SellerActionButton></div>)}</div>
        </div>
      )}
    </div>
  );
};