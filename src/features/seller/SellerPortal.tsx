import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Store, PlusCircle, Package, ShoppingBag, Percent, Trash2, Pencil, RefreshCw, MessageSquare, Wallet, FileText } from 'lucide-react';
import { useApp } from '../../context/AppContext';
import { PRODUCT_CATEGORIES } from '../../data/initialData';
import { Product, Seller } from '../../types';
import { sellerApi } from '../../services/domains/sellerApi';
import { mapSellerProduct } from '../../entities/sellerProduct';
import { NegotiationChatModal } from '../../components/Buyer/NegotiationChatModal';
import { SellerPaymentWorkspace } from '../../components/Seller/SellerPaymentWorkspace';
import { SellerReturnsWorkspace } from '../../components/Seller/SellerReturnsWorkspace';
import { SellerComplaintsWorkspace } from '../../components/Seller/SellerComplaintsWorkspace';
import { SellerPurchaseInvoiceWorkspace } from '../../components/Seller/SellerPurchaseInvoiceWorkspace';
import { sellerPaymentsApi } from '../../services/domains/sellerPaymentsApi';
import { SellerAddressEditor } from '../../components/Seller/SellerAddressEditor';
import { SellerActionButton } from '../../components/Seller/SellerActionButton';
import { SellerWorkspaceNavigation } from '../../components/Seller/SellerWorkspaceNavigation';
import { filterSellerOrders, filterSellerProducts, sellerOrderBuckets, sellerStockBuckets } from '../../entities/sellerDashboardSelectors';


export const SellerDashboard: React.FC = () => {
  const { user, setIsSellerRegisterOpen, showToast, chats, setActiveChatId } = useApp();
  const [seller, setSeller] = useState<any | null>(null);
  const [products, setProducts] = useState<Product[]>([]);
  const [orders, setOrders] = useState<any[]>([]);
  const [sellerPayments, setSellerPayments] = useState<any[]>([]);
  const [paymentActionBusy, setPaymentActionBusy] = useState<string | null>(null);
  const [discounts, setDiscounts] = useState<any[]>([]);
  const [sellerDocuments, setSellerDocuments] = useState<any[]>([]);
  const [onboardingStatus, setOnboardingStatus] = useState<any | null>(null);
  const [onboardingError, setOnboardingError] = useState('');
  const [documentUploadType, setDocumentUploadType] = useState('');
  const [documentUploadFile, setDocumentUploadFile] = useState<File | null>(null);
  const [documentUploadBusy, setDocumentUploadBusy] = useState(false);
  const [discountMin, setDiscountMin] = useState('500');
  const [discountType, setDiscountType] = useState<'percentage' | 'flat'>('percentage');
  const [discountValue, setDiscountValue] = useState('5');
  const [discountDescription, setDiscountDescription] = useState('');
  const [activeTab, setActiveTab] = useState<'overview' | 'inventory' | 'orders' | 'add' | 'discounts' | 'chats' | 'payments' | 'returns' | 'complaints' | 'purchase'>('overview');
  const [orderSearch, setOrderSearch] = useState('');
  const [orderStatusFilter, setOrderStatusFilter] = useState('ALL');
  const [inventorySearch, setInventorySearch] = useState('');
  const [inventoryStockFilter, setInventoryStockFilter] = useState<'ALL' | 'IN_STOCK' | 'LOW' | 'OUT'>('ALL');
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [orderActionBusy, setOrderActionBusy] = useState<string | null>(null);
  const [productRemovalBusy, setProductRemovalBusy] = useState<string | null>(null);
  const [discountActionBusy, setDiscountActionBusy] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [availabilitySaving, setAvailabilitySaving] = useState(false);
  const [addressEditorOpen, setAddressEditorOpen] = useState(false);
  const [addressSaving, setAddressSaving] = useState(false);
  const knownOrderIds = useRef<Set<string> | null>(null);
  const pollingInFlight = useRef(false);
  const orderMutationInFlight = useRef(false);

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
      ]);
      const [sellerResult, productsResult, ordersResult, discountsResult, documentsResult, onboardingResult, paymentsResult] = results;
      const remoteSeller = sellerResult.status === 'fulfilled' ? sellerResult.value : null;
      if (sellerResult.status === 'rejected') throw sellerResult.reason;
      const remoteProducts = productsResult.status === 'fulfilled' ? productsResult.value : [];
      const remoteOrders = ordersResult.status === 'fulfilled' ? ordersResult.value : [];
      const remoteDiscounts = discountsResult.status === 'fulfilled' ? discountsResult.value : [];
      const remoteDocuments = documentsResult.status === 'fulfilled' ? documentsResult.value : [];
      const remoteOnboarding = onboardingResult.status === 'fulfilled' ? onboardingResult.value : null;
      const remotePayments = paymentsResult.status === 'fulfilled' ? paymentsResult.value : [];
      const partialFailures = results.slice(1).filter(result => result.status === 'rejected').length;
      setSeller(remoteSeller);
      setProducts((remoteProducts || []).map((p: any) => mapSellerProduct(p, remoteSeller)));
      setOrders(remoteOrders || []);
      setSellerPayments(remotePayments || []);
      knownOrderIds.current = new Set((remoteOrders || []).map((order: any) => String(order.orderId || order.id)));
      setDiscounts((remoteDiscounts || []).map((d: any) => ({ ...d })));
      setSellerDocuments(remoteDocuments || []);
      setOnboardingStatus(remoteOnboarding || null);
      setOnboardingError(partialFailures ? 'Some seller information could not be refreshed. Retry to load the missing sections.' : '');
      if (!remoteSeller) showToast('Seller store profile could not be loaded. Please sign in again.', 'error');
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  };

  useEffect(() => { load(); }, []);

  useEffect(() => {
    if (!seller?.sellerId) return;
    const poll = async () => {
      if (pollingInFlight.current || orderMutationInFlight.current) return;
      pollingInFlight.current = true;
      try {
        const latest = await sellerApi.getSellerOrders();
        const nextIds = new Set((latest || []).map((order: any) => String(order.orderId || order.id)));
        if (knownOrderIds.current) {
          const newOrders = (latest || []).filter((order: any) => !knownOrderIds.current!.has(String(order.orderId || order.id)));
          newOrders.forEach((order: any) => showToast(`New order received: #${order.orderId || order.id}`, 'success'));
        }
        knownOrderIds.current = nextIds;
        setOrders(latest || []);
        const latestPayments = await sellerPaymentsApi.getPayments();
        setSellerPayments(latestPayments || []);
      } catch (error) { console.warn('Seller order notification refresh failed:', error); }
      finally { pollingInFlight.current = false; }
    };
    const timer = window.setInterval(() => { void poll(); }, 15000);
    return () => window.clearInterval(timer);
  }, [seller?.sellerId, showToast]);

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
      showToast(error?.message || 'Unable to upload replacement document.', 'error');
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
      showToast(error?.message || 'Unable to update shop address.', 'error');
    } finally { setAddressSaving(false); }
  };

  const toggleStoreAvailability = async () => {
    if (!seller || availabilitySaving) return;
    setAvailabilitySaving(true);
    try {
      const updated = await sellerApi.setStoreAvailability(Boolean(seller.storeOpen) === false);
      setSeller(updated);
      showToast(updated.storeOpen ? 'Your store is now open for new orders.' : 'Your store is closed. Existing orders remain active.', 'success');
    } catch (error: any) { showToast(error?.message || 'Unable to update store availability.', 'error'); }
    finally { setAvailabilitySaving(false); }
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
      showToast(err?.message || 'Unable to save product.', 'error');
    } finally { setSaving(false); }
  };

  const removeProduct = async (id: string) => {
    if (productRemovalBusy || !window.confirm('Remove this product from your store?')) return;
    setProductRemovalBusy(id);
    try {
      await sellerApi.deleteSellerProduct(id);
      setProducts(prev => prev.filter(p => p.id !== id));
      showToast('Product removed from inventory.', 'success');
    } catch (err: any) { showToast(err?.message || 'Unable to remove product.', 'error'); }
    finally { setProductRemovalBusy(null); }
  };

  const addDiscount = async (e: React.FormEvent) => {
    e.preventDefault();
    if (discountActionBusy) return;
    setDiscountActionBusy('create');
    const minBillAmount = Number(discountMin), value = Number(discountValue);
    if (!Number.isFinite(minBillAmount) || minBillAmount < 0 || !Number.isFinite(value) || value <= 0) {
      showToast('Enter valid discount values.', 'error'); return;
    }
    if (discountType === 'percentage' && value > 100) { showToast('Percentage cannot exceed 100%.', 'error'); return; }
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
    } catch (err: any) { showToast(err?.message || 'Unable to add discount.', 'error'); }
    finally { setDiscountActionBusy(null); }
  };

  const removeDiscount = async (ruleId: string) => {
    if (discountActionBusy) return;
    setDiscountActionBusy(ruleId);
    try {
      await sellerApi.deleteSellerDiscount(ruleId);
      setDiscounts(prev => prev.filter(d => d.ruleId !== ruleId));
      showToast('Discount rule removed.', 'success');
    } catch (err: any) { showToast(err?.message || 'Unable to remove discount.', 'error'); }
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
    } catch (error: any) { showToast(error?.message || 'Unable to update payment status.', 'error'); }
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
    } catch (err: any) { showToast(err?.message || 'Unable to update order.', 'error'); }
    finally { orderMutationInFlight.current = false; setOrderActionBusy(null); }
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
    <div className="w-full min-w-0 space-y-6 overflow-x-clip">
      {onboardingError && isApproved && (
        <div role="status" aria-live="polite" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
          <span>{onboardingError}</span>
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
                  <SellerActionButton type="button" onClick={() => void toggleStoreAvailability()} pending={availabilitySaving} pendingLabel="Updating store…" className="rounded-xl border border-white/30 bg-white/10 px-3 py-1.5 text-xs font-bold text-white hover:bg-white/20">
                    {seller?.storeOpen === false ? 'Open store' : 'Close store'}
                  </SellerActionButton>
                  <span className="text-[10px] text-blue-100">Closing stops new orders; existing orders can still be completed.</span>
                </div>
              )}
              {!isApproved && <p className="text-xs text-amber-200 mt-2">Inventory publishing is enabled only after Admin approval.</p>}
            </div>
          </div>
          <div className="flex w-full flex-wrap gap-2 sm:w-auto">
            <SellerActionButton type="button" onClick={() => void load()} pending={refreshing} pendingLabel="Refreshing…" className="min-w-0 flex-1 basis-[calc(50%-0.25rem)] px-3 py-2.5 bg-blue-800/60 rounded-xl text-xs font-bold flex items-center justify-center gap-1.5 sm:basis-auto sm:flex-none"><RefreshCw className="w-4 h-4" />Refresh</SellerActionButton>
            <button onClick={() => { setEditingId(null); setForm(emptyForm); setActiveTab('add'); }} disabled={!isApproved} className="min-w-0 flex-1 basis-[calc(50%-0.25rem)] px-3 py-2.5 bg-white text-blue-800 font-bold rounded-xl text-xs disabled:opacity-50 flex items-center justify-center gap-1.5 sm:basis-auto sm:flex-none"><PlusCircle className="w-4 h-4" />Add Inventory</button>
            <button onClick={() => setAddressEditorOpen(true)} className="min-w-0 flex-1 basis-full px-3 py-2.5 bg-blue-800/60 rounded-xl text-xs font-bold sm:basis-auto sm:flex-none">Update Shop Address</button>
          </div>
        </div>
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-6 pt-6 border-t border-white/10">
          <div className="bg-white/10 p-3 rounded-2xl"><span className="text-[10px] uppercase font-bold text-blue-200 block">Listed Products</span><span className="text-xl font-black">{sellerProducts.length}</span></div>
          <div className="bg-white/10 p-3 rounded-2xl"><span className="text-[10px] uppercase font-bold text-blue-200 block">Total Orders</span><span className="text-xl font-black">{orders.length}</span></div>
          <div className="bg-white/10 p-3 rounded-2xl"><span className="text-[10px] uppercase font-bold text-blue-200 block">Rating</span><span className="text-xl font-black">★ {seller?.rating || 0}</span></div>
          <div className="bg-white/10 p-3 rounded-2xl"><span className="text-[10px] uppercase font-bold text-blue-200 block">Store ID</span><span className="text-sm font-black mt-1 block">{seller?.sellerId || '—'}</span></div>
        </div>
      </div>

      <SellerWorkspaceNavigation
        activeTab={activeTab}
        onChange={setActiveTab}
        orderCount={incomingOrders.length}
        productCount={sellerProducts.length}
        chatCount={sellerChats.length}
        isEditing={!!editingId}
      />


      {activeTab === 'overview' && (
        <section className="space-y-4">
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            {[
              ['Needs acceptance', awaitingAcceptance.length, 'orders'],
              ['Ready for pickup', awaitingPickup.length, 'orders'],
              ['Low stock', lowStockProducts.length, 'inventory'],
              ['Out of stock', outOfStockProducts.length, 'inventory'],
            ].map(([label, value, tab]: any) => (
              <button key={label} type="button" onClick={() => { setActiveTab(tab); if (label === 'Needs acceptance') setOrderStatusFilter('PLACED'); if (label === 'Ready for pickup') setOrderStatusFilter('ACCEPTED_BY_SELLER'); }}
                className="rounded-2xl border border-slate-200 bg-white p-4 text-left shadow-sm transition hover:-translate-y-0.5 hover:shadow-md">
                <span className="block text-[11px] font-bold text-slate-500">{label}</span>
                <strong className="mt-2 block text-2xl font-black text-slate-900">{value}</strong>
              </button>
            ))}
          </div>
          <div className="grid gap-4 lg:grid-cols-2">
            <section className="min-w-0 overflow-hidden rounded-2xl border border-slate-200 bg-white p-4">
              <div className="flex min-w-0 flex-wrap items-start justify-between gap-2"><div className="min-w-0"><h2 className="text-sm font-extrabold">Order action queue</h2><p className="mt-1 text-xs text-slate-500">New orders and orders awaiting pickup.</p></div><button onClick={() => setActiveTab('orders')} className="text-xs font-bold text-blue-700">All orders →</button></div>
              {orders.filter(o => ['PLACED','ACCEPTED_BY_SELLER'].includes(String(o.status || '').toUpperCase())).slice(0,5).map(o => <div key={o.orderId} className="mt-3 flex items-center justify-between gap-3 border-t border-slate-100 pt-3"><div className="min-w-0"><p className="truncate text-xs font-extrabold">Order #{o.orderId}</p><p className="mt-1 text-[11px] text-slate-500">{o.buyerName || 'Buyer'} · {String(o.status).replaceAll('_',' ')}</p></div><button onClick={() => setActiveTab('orders')} className="rounded-lg bg-slate-900 px-3 py-2 text-[11px] font-bold text-white">Review</button></div>)}
              {awaitingAcceptance.length + awaitingPickup.length === 0 && <p className="mt-4 rounded-xl bg-slate-50 p-4 text-xs text-slate-500">No orders need action right now.</p>}
            </section>
            <section className="min-w-0 overflow-hidden rounded-2xl border border-slate-200 bg-white p-4"><h2 className="text-sm font-extrabold">Inventory attention</h2><p className="mt-1 text-xs text-slate-500">Products that may need replenishment.</p>
              {[...lowStockProducts, ...outOfStockProducts].slice(0,5).map(p => <div key={p.id} className="mt-3 flex min-w-0 items-center justify-between gap-2 overflow-hidden border-t border-slate-100 pt-3"><div className="min-w-0 flex-1"><p className="truncate text-xs font-bold" title={p.title}>{p.title}</p><p className="text-[11px] text-slate-500">Stock: {p.stock} {p.unit}</p></div><button onClick={() => startEdit(p)} className="rounded-lg border px-3 py-2 text-[11px] font-bold">Update</button></div>)}
              {lowStockProducts.length + outOfStockProducts.length === 0 && <p className="mt-4 rounded-xl bg-emerald-50 p-4 text-xs text-emerald-800">No low-stock products detected.</p>}
            </section>
          </div>
          <div className="grid gap-3 sm:grid-cols-3"><button onClick={() => setActiveTab('inventory')} className="rounded-xl border bg-white p-4 text-left text-xs font-bold">Manage products<span className="mt-1 block font-normal text-slate-500">Prices, descriptions and stock</span></button><button onClick={() => setActiveTab('returns')} className="rounded-xl border bg-white p-4 text-left text-xs font-bold">Returns & refunds<span className="mt-1 block font-normal text-slate-500">Physical item pickup, seller receipt and original-mode refunds</span></button><button onClick={() => setActiveTab('complaints')} className="rounded-xl border bg-white p-4 text-left text-xs font-bold">Customer complaints<span className="mt-1 block font-normal text-slate-500">Review reported order issues and respond</span></button><button onClick={() => setActiveTab('payments')} className="rounded-xl border bg-white p-4 text-left text-xs font-bold">UPI & payment settings<span className="mt-1 block font-normal text-slate-500">Direct payment destination</span></button></div>
        </section>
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
        <div className="min-w-0 space-y-4">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between"><div><h2 className="text-lg font-black">Product inventory</h2><p className="mt-1 text-xs text-slate-500">Search, filter and manage your products.</p></div><button type="button" disabled={!isApproved} onClick={() => { setEditingId(null); setForm(emptyForm); setActiveTab('add'); }} className="min-h-11 rounded-xl bg-blue-600 px-4 py-2 text-xs font-bold text-white disabled:opacity-50">+ Add product</button></div>
          <div className="grid min-w-0 grid-cols-1 gap-2 sm:grid-cols-[minmax(0,1fr)_auto]"><input type="search" value={inventorySearch} onChange={e=>setInventorySearch(e.target.value)} placeholder="Search product name, category or ID…" aria-label="Search products" className="min-h-12 w-full min-w-0 rounded-xl border border-slate-300 bg-white px-4 text-sm"/><select aria-label="Filter inventory by stock" value={inventoryStockFilter} onChange={e=>setInventoryStockFilter(e.target.value as 'ALL' | 'IN_STOCK' | 'LOW' | 'OUT')} className="min-h-12 w-full rounded-xl border border-slate-300 bg-white px-3 text-sm sm:w-48"><option value="ALL">All stock levels</option><option value="IN_STOCK">In stock</option><option value="LOW">Low stock (1–5)</option><option value="OUT">Out of stock</option></select></div>
          <div className="flex flex-wrap justify-between gap-2 text-xs text-slate-500"><span>Showing {filteredProducts.length} of {sellerProducts.length} products</span>{(inventorySearch||inventoryStockFilter!=='ALL')&&<button type="button" onClick={()=>{setInventorySearch('');setInventoryStockFilter('ALL');}} className="font-bold text-blue-700">Clear filters</button>}</div>
          {filteredProducts.length === 0 ? <div className="p-12 text-center bg-white rounded-3xl border border-slate-200"><Package className="w-12 h-12 text-slate-300 mx-auto mb-3" /><p className="font-bold text-slate-700 text-sm">{sellerProducts.length === 0 ? "No products in your catalog yet." : "No products match your search or stock filter."}</p><button disabled={!isApproved} onClick={() => setActiveTab('add')} className="mt-4 px-4 py-2 bg-blue-600 text-white rounded-xl text-xs font-bold disabled:opacity-50">+ Add First Product</button></div> :
            <div className="grid min-w-0 grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3">{filteredProducts.map(p => (
              <div key={p.id} className="min-w-0 bg-white rounded-2xl border border-slate-200 p-3 shadow-xs">
                <div className="flex gap-3"><img src={p.image} alt={p.title} className="h-16 w-16 rounded-xl object-cover border border-slate-100 shrink-0" /><div className="min-w-0 flex-1"><span className="text-[10px] bg-slate-100 text-slate-600 font-bold px-2 py-0.5 rounded-md">{p.category}</span><h4 className="font-bold text-xs text-slate-900 mt-1">{p.title}</h4><p className="text-[11px] text-slate-500">Unit: {p.unit}</p><div className="flex items-baseline gap-2 mt-2"><span className="font-black text-sm">₹{p.sellerPrice}</span><span className="text-xs text-slate-400 line-through">₹{p.mrp}</span></div></div></div>
                <div className="pt-3 mt-3 border-t border-slate-100 flex items-center justify-between text-xs"><span className={`font-semibold ${p.stock === 0 ? 'text-rose-600' : 'text-slate-600'}`}>Stock: {p.stock}</span><div className="flex gap-1"><button onClick={() => startEdit(p)} disabled={!isApproved} className="p-2 text-blue-600 hover:bg-blue-50 rounded-lg disabled:opacity-40"><Pencil className="w-4 h-4" /></button><SellerActionButton type="button" onClick={() => void removeProduct(p.id)} disabled={!isApproved || (!!productRemovalBusy && productRemovalBusy !== p.id)} pending={productRemovalBusy===p.id} pendingLabel="Removing…" className="p-2 text-rose-600 hover:bg-rose-50 rounded-lg"><Trash2 className="w-4 h-4" /></SellerActionButton></div></div>
              </div>
            ))}</div>}
        </div>
      )}

      {activeTab === 'add' && (
        <div className="bg-white rounded-3xl border border-slate-200 p-6 max-w-2xl">
          <h3 className="text-base font-extrabold text-slate-900 mb-1">{editingId ? 'Edit Product' : 'Add Product to Store Inventory'}</h3>
          <form onSubmit={submitProduct} className="space-y-4 text-xs">
            <input value={form.title} onChange={e => setForm({...form,title:e.target.value})} placeholder="Product title / brand name *" className="w-full px-3 py-2 bg-slate-50 border border-slate-300 rounded-xl" required />
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3"><select value={form.category} onChange={e => setForm({...form,category:e.target.value})} className="w-full px-3 py-2 bg-slate-50 border border-slate-300 rounded-xl">{PRODUCT_CATEGORIES.map(c=><option key={c}>{c}</option>)}</select><input value={form.unit} onChange={e => setForm({...form,unit:e.target.value})} placeholder="Packaging unit" className="w-full px-3 py-2 bg-slate-50 border border-slate-300 rounded-xl" /></div>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3"><input type="number" min="0.01" step="0.01" value={form.mrp} onChange={e => setForm({...form,mrp:e.target.value})} placeholder="MRP ₹ *" className="px-3 py-2 bg-slate-50 border border-slate-300 rounded-xl" required /><input type="number" min="0.01" step="0.01" value={form.sellerPrice} onChange={e => setForm({...form,sellerPrice:e.target.value})} placeholder="Selling price ₹ *" className="px-3 py-2 bg-slate-50 border border-slate-300 rounded-xl" required /><input type="number" min="0" max="100" step="0.01" value={form.additionalDiscount} onChange={e => setForm({...form,additionalDiscount:e.target.value})} placeholder="Extra discount %" className="px-3 py-2 bg-slate-50 border border-slate-300 rounded-xl" /></div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3"><input type="number" min="0" step="1" value={form.stock} onChange={e => setForm({...form,stock:e.target.value})} placeholder="Stock quantity" className="px-3 py-2 bg-slate-50 border border-slate-300 rounded-xl" /><input type="url" value={form.image} onChange={e => setForm({...form,image:e.target.value})} placeholder="Product image URL (optional)" className="px-3 py-2 bg-slate-50 border border-slate-300 rounded-xl" /></div>
            <textarea rows={3} value={form.description} onChange={e => setForm({...form,description:e.target.value})} placeholder="Product description" className="w-full px-3 py-2 bg-slate-50 border border-slate-300 rounded-xl" />
            <div className="flex gap-2"><SellerActionButton type="submit" pending={saving} pendingLabel="Saving product…" disabled={!isApproved} className="flex-1 py-3 bg-blue-600 text-white font-bold rounded-xl">{editingId ? 'Save Product Changes' : 'Publish Product'}</SellerActionButton>{editingId && <button type="button" onClick={() => {setEditingId(null);setForm(emptyForm);setActiveTab('inventory')}} className="px-4 py-3 border rounded-xl font-bold">Cancel</button>}</div>
          </form>
        </div>
      )}

      {activeTab === 'payments' && <SellerPaymentWorkspace hidePaymentRecords />}
      {activeTab === 'returns' && <SellerReturnsWorkspace />}
      {activeTab === 'complaints' && <SellerComplaintsWorkspace />}
      {activeTab === 'purchase' && <SellerPurchaseInvoiceWorkspace />}

      {activeTab === 'orders' && (
        <div className="space-y-6">
          <section className="space-y-3">
            <h3 className="text-sm font-extrabold text-slate-800">Incoming Orders ({incomingOrders.length})</h3>
            {incomingOrders.length === 0 ? <div className="p-8 text-center bg-white rounded-3xl border border-slate-200"><ShoppingBag className="w-10 h-10 text-slate-300 mx-auto mb-3" /><p className="font-bold text-sm">No pending orders. New orders will appear here.</p></div> :
              filteredOrders.filter(o => !['DELIVERED','COMPLETED','CANCELLED'].includes(String(o.status || '').toUpperCase())).map(o => { const status=String(o.status||'').toUpperCase(); const next=status==='PLACED'?'Accept Order':status==='ACCEPTED_BY_SELLER'?'Mark Ready for Pickup':null; const payment=sellerPayments.find(p=>String(p.orderId)===String(o.orderId)); return <div key={o.orderId} className="bg-white rounded-2xl border border-slate-200 p-4 flex flex-col gap-3"><div className="flex flex-col md:flex-row md:items-start md:justify-between gap-3"><div><div className="flex gap-2 items-center flex-wrap"><span className="font-mono font-bold text-xs text-blue-700">#{o.orderId}</span><span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-slate-100 uppercase">{status}</span></div><p className="text-xs font-bold mt-2">{o.buyerName} • {o.deliveryAddress}</p><p className="text-[11px] text-slate-500">{o.paymentMethod} • {o.placedAt ? new Date(o.placedAt).toLocaleString() : ''}</p></div><div className="flex items-center justify-between md:justify-end gap-3"><span className="font-black">₹{Number(o.totalAmount||0).toFixed(2)}</span>{next && <SellerActionButton type="button" onClick={() => void advanceOrder(o)} pending={orderActionBusy === String(o.orderId)} disabled={!!orderActionBusy} pendingLabel="Updating order…" className="px-3 py-2 bg-blue-600 text-white rounded-xl text-xs font-bold">{next}</SellerActionButton>}</div></div>{payment && <section className="rounded-xl border border-amber-200 bg-amber-50/70 p-3 space-y-2"><div className="flex items-center justify-between gap-2"><span className="text-xs font-extrabold text-slate-800">Seller-direct UPI payment</span><span className="rounded-full bg-white px-2 py-1 text-[10px] font-bold text-slate-700">{String(payment.paymentStatus||'').replaceAll('_',' ').toLowerCase()}</span></div><p className="text-xs text-slate-700">Amount: <strong>₹{Number(payment.expectedAmount||0).toFixed(2)}</strong> · UTR: <strong>{payment.utrReference || 'Not submitted'}</strong></p>{payment.paymentStatus==='AWAITING_SELLER_CONFIRMATION' && <div className="flex flex-wrap gap-2"><SellerActionButton type="button" disabled={!!paymentActionBusy && paymentActionBusy!==payment.paymentId} pending={paymentActionBusy===payment.paymentId} pendingLabel="Updating payment…" onClick={() => void decideOrderPayment(payment,true)} className="rounded-lg bg-emerald-700 px-3 py-2 text-xs font-bold text-white">Confirm received</SellerActionButton><SellerActionButton type="button" disabled={!!paymentActionBusy && paymentActionBusy!==payment.paymentId} onClick={() => void decideOrderPayment(payment,false)} className="rounded-lg border border-rose-200 bg-white px-3 py-2 text-xs font-bold text-rose-700">Reject reference</SellerActionButton></div>}</section>}</div>})}
          </section>
          <section className="space-y-3 pt-4 border-t border-slate-200">
            <h3 className="text-sm font-extrabold text-slate-800">Completed Orders ({completedOrders.length})</h3>
            {completedOrders.length === 0 ? <p className="p-6 text-center bg-white rounded-2xl border border-slate-200 text-sm text-slate-500">Completed orders will appear here.</p> :
              filteredOrders.filter(o => ['DELIVERED','COMPLETED'].includes(String(o.status || '').toUpperCase())).map(o => <div key={o.orderId} className="bg-white rounded-2xl border border-slate-200 p-4 flex flex-col md:flex-row justify-between gap-4"><div><div className="flex gap-2 items-center"><span className="font-mono font-bold text-xs text-emerald-700">#{o.orderId}</span><span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 uppercase">{String(o.status || '').toUpperCase()}</span></div><p className="text-xs font-bold mt-2">{o.buyerName} • {o.deliveryAddress}</p><p className="text-[11px] text-slate-500">{o.paymentMethod} • {o.placedAt ? new Date(o.placedAt).toLocaleString() : ''}</p></div><span className="font-black">₹{Number(o.totalAmount||0).toFixed(2)}</span></div>)}
          </section>
        </div>
      )}

      {addressEditorOpen && <SellerAddressEditor seller={seller} saving={addressSaving} onClose={() => setAddressEditorOpen(false)} onSave={saveShopAddress} />}

      {activeTab === 'discounts' && (
        <div className="bg-white rounded-3xl border border-slate-200 p-6 max-w-xl space-y-5">
          <div className="flex items-center gap-3"><div className="w-10 h-10 rounded-2xl bg-amber-50 flex items-center justify-center"><Percent className="w-5 h-5 text-amber-600" /></div><div><h3 className="font-extrabold text-sm">Bill Discount Configuration</h3><p className="text-xs text-slate-500">These rules are stored against your seller account.</p></div></div>
          <form onSubmit={addDiscount} className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <input type="number" min="0" step="1" value={discountMin} onChange={e=>setDiscountMin(e.target.value)} placeholder="Minimum bill ₹" className="px-3 py-2 bg-slate-50 border rounded-xl text-xs" />
            <select value={discountType} onChange={e=>setDiscountType(e.target.value as any)} className="px-3 py-2 bg-slate-50 border rounded-xl text-xs"><option value="percentage">Percentage OFF</option><option value="flat">Flat ₹ OFF</option></select>
            <input type="number" min="0.01" step="0.01" value={discountValue} onChange={e=>setDiscountValue(e.target.value)} placeholder="Discount value" className="px-3 py-2 bg-slate-50 border rounded-xl text-xs" />
            <input value={discountDescription} onChange={e=>setDiscountDescription(e.target.value)} placeholder="Description (optional)" className="px-3 py-2 bg-slate-50 border rounded-xl text-xs" />
            <SellerActionButton type="submit" pending={discountActionBusy==='create'} disabled={!isApproved || !!discountActionBusy} pendingLabel="Adding discount…" className="sm:col-span-2 py-2.5 bg-blue-600 text-white rounded-xl text-xs font-bold">Add Discount Rule</SellerActionButton>
          </form>
          <div className="space-y-2">{discounts.length === 0 ? <p className="text-xs text-slate-400 bg-slate-50 rounded-xl p-3">No discount rules configured.</p> : discounts.map(d=><div key={d.ruleId} className="flex items-center justify-between p-3 bg-slate-50 rounded-xl border"><div><p className="text-xs font-bold">Orders above ₹{Number(d.minBillAmount).toFixed(0)} → {d.discountPercentage != null ? `${d.discountPercentage}% OFF` : `₹${d.flatDiscount} OFF`}</p><p className="text-[11px] text-slate-500">{d.description}</p></div><SellerActionButton type="button" onClick={() => void removeDiscount(d.ruleId)} disabled={!!discountActionBusy && discountActionBusy !== d.ruleId} pending={discountActionBusy===d.ruleId} pendingLabel="Removing…" className="p-2 text-rose-600 hover:bg-rose-50 rounded-lg"><Trash2 className="w-4 h-4"/></SellerActionButton></div>)}</div>
        </div>
      )}
    </div>
  );
};