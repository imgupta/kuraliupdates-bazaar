import React, { useEffect, useMemo, useState } from 'react';
import { ArrowLeft, CalendarDays, CheckCircle2, ChevronRight, HelpCircle, MapPin, Package, Pencil, Plus, Save, ShoppingBag, User, X } from 'lucide-react';
import { useApp, SavedAddress } from '../../context/AppContext';
import { LocationPicker, DeliveryLocation } from '../Auth/LocationPicker';
import { OrderTrackingPage } from './OrderTrackingPage';
import { BuyerHelpSupport } from './BuyerHelpSupport';
import { buyerOrdersApi } from '../../services/domains/buyerOrdersApi';
import { buyerApi } from '../../services/domains/buyerApi';
import type { DailyHelpBooking } from '../../types';
import { isActiveBuyerOrder, matchesBuyerOrderIdentity } from '../../entities/buyerOrderVisibility';
import { toBuyerOrderGroupViewModels } from '../../features/buyer-orders';
import { formatINR } from '../../shared/formatters/money';

const emptyLocation = null;
const terminalDailyHelpStatuses = new Set(['COMPLETED', 'CANCELLED']);
const dailyHelpStatusLabel: Record<string, string> = {
  SEARCHING: 'Finding a professional',
  CONFIRMED: 'Confirmed',
  PROFESSIONAL_ASSIGNED: 'Professional assigned',
  ARRIVING: 'On the way',
  READY_TO_START: 'Ready to start',
  IN_PROGRESS: 'In progress',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
};

export type BuyerAccountSection = 'overview' | 'profile' | 'addresses' | 'orders' | 'current' | 'dailyHelpHistory' | 'help';

export const BuyerAccountPage: React.FC<{ initialSection?: BuyerAccountSection }> = ({ initialSection = 'overview' }) => {
  const { user, orders, updateUserProfile, createBuyerAddress, updateBuyerAddress, setDefaultBuyerAddress, showToast, syncWithBackend, refreshBuyerOrders } = useApp();
  const [trackingOrderId, setTrackingOrderId] = useState<string | null>(null);
  const [cancellingOrderId, setCancellingOrderId] = useState<string | null>(null);
  const [section, setSection] = useState<BuyerAccountSection>(initialSection);
  const [dailyHelpBookings, setDailyHelpBookings] = useState<DailyHelpBooking[]>([]);
  const [dailyHelpLoading, setDailyHelpLoading] = useState(false);
  const [editingProfile, setEditingProfile] = useState(false);
  const [profileName, setProfileName] = useState(user.name);
  const [profilePhone, setProfilePhone] = useState(user.phone || '');
  const [editingAddress, setEditingAddress] = useState<SavedAddress | null>(null);
  const [isAddingAddress, setIsAddingAddress] = useState(false);
  const [location, setLocation] = useState<DeliveryLocation | null>(emptyLocation);
  const [addressLine, setAddressLine] = useState('');
  const [landmark, setLandmark] = useState('');
  const [label, setLabel] = useState('Home');

  useEffect(() => { setSection(initialSection); }, [initialSection]);

  const addresses = user.savedAddresses || [];
  const buyerOrders = useMemo(() => orders.filter(order => matchesBuyerOrderIdentity(order, user)), [orders, user.email, user.phone]);
  const currentOrders = buyerOrders.filter(isActiveBuyerOrder);

  // Revalidate when the buyer opens either order list; the current context snapshot
  // remains visible immediately while the authenticated list request completes.
  useEffect(() => {
    if (section === 'orders' || section === 'current') void refreshBuyerOrders();
  }, [section, refreshBuyerOrders]);

  useEffect(() => {
    if (section !== 'dailyHelpHistory' || !user.phone) return;
    let cancelled = false;
    setDailyHelpLoading(true);
    buyerApi.getDailyHelpBookings(user.phone)
      .then(items => { if (!cancelled) setDailyHelpBookings(items); })
      .finally(() => { if (!cancelled) setDailyHelpLoading(false); });
    return () => { cancelled = true; };
  }, [section, user.phone]);

  const [savingProfile, setSavingProfile] = useState(false);
  const [savingAddress, setSavingAddress] = useState(false);

  const saveProfile = async () => {
    if (!profileName.trim()) return showToast('Please enter your name.', 'error');
    setSavingProfile(true);
    try {
      const saved = await updateUserProfile({ name: profileName.trim(), phone: profilePhone.replace(/\D/g, '') });
      if (saved) {
        setEditingProfile(false);
        showToast('Profile updated successfully.', 'success');
      }
    } finally {
      setSavingProfile(false);
    }
  };

  const openNewAddress = () => {
    setEditingAddress(null);
    setIsAddingAddress(true);
    setLabel('Home');
    setAddressLine('');
    setLandmark('');
    setLocation(null);
    setSection('addresses');
  };

  const openEditAddress = (address: SavedAddress) => {
    setEditingAddress(address);
    setIsAddingAddress(false);
    setLabel(address.label);
    setAddressLine(address.addressLine1);
    setLandmark(address.landmark || '');
    setLocation(address.latitude != null && address.longitude != null ? {
      latitude: address.latitude,
      longitude: address.longitude,
      formattedAddress: address.formattedAddress || address.addressLine1,
      placeId: address.placeId || '',
    } : null);
  };

  const saveAddress = async () => {
    if (!addressLine.trim()) return showToast('Please enter your house / flat / building details.', 'error');
    const next: SavedAddress = {
      id: editingAddress?.id || `addr-${Date.now()}`,
      label: label.trim() || 'Home',
      addressLine1: addressLine.trim(),
      landmark: landmark.trim() || undefined,
      formattedAddress: location?.formattedAddress,
      placeId: location?.placeId,
      latitude: location?.latitude,
      longitude: location?.longitude,
      isDefault: editingAddress?.isDefault || addresses.length === 0,
    };
    setSavingAddress(true);
    try {
      const saved = editingAddress ? await updateBuyerAddress(next) : await createBuyerAddress(next);
      if (!saved) {
        showToast('Unable to save address. Please try again.', 'error');
        return;
      }
      setEditingAddress(null);
      setIsAddingAddress(false);
      setLocation(null);
      setAddressLine('');
      setLandmark('');
      showToast(editingAddress ? 'Address updated.' : 'New address added.', 'success');
    } finally {
      setSavingAddress(false);
    }
  };

  const cancelBuyerOrder = async (order: any) => {
    const status = String(order.status || '').trim().toLowerCase();
    if (!['placed', 'accepted_by_seller'].includes(status) || String(order.paymentStatus || '').toLowerCase() === 'paid' || cancellingOrderId) return;
    const isCheckoutGroup = Boolean(order.checkoutGroupId);
    const confirmation = isCheckoutGroup
      ? `Cancel checkout ${order.id}? This cancels all remaining eligible seller orders in this checkout and restores their stock.`
      : `Cancel order ${order.id}? The store reservation will be released.`;
    if (!window.confirm(confirmation)) return;
    setCancellingOrderId(order.id);
    try {
      await buyerOrdersApi.cancelOrder(order.trackingOrderId || order.id);
      showToast(isCheckoutGroup ? 'Checkout cancelled successfully.' : 'Order cancelled successfully.', 'success');
      await syncWithBackend();
    } catch (error) {
      showToast(error instanceof Error ? error.message : 'Unable to cancel this order.', 'error');
    } finally {
      setCancellingOrderId(null);
    }
  };

  const setDefaultAddress = async (id: string) => {
    const saved = await setDefaultBuyerAddress(id);
    if (saved) showToast('Default delivery address updated.', 'success');
    else showToast('Unable to update default address. Please try again.', 'error');
  };

  const menu = [
    { id: 'overview' as const, label: 'Account overview', icon: User },
    { id: 'profile' as const, label: 'Update profile', icon: User },
    { id: 'addresses' as const, label: 'My addresses', icon: MapPin },
    { id: 'orders' as const, label: 'Order history', icon: Package },
    { id: 'current' as const, label: 'Current order', icon: ShoppingBag, badge: currentOrders.length },
    { id: 'dailyHelpHistory' as const, label: 'Daily Help history', icon: CalendarDays },
    { id: 'help' as const, label: 'Help', icon: HelpCircle },
  ];

  if (trackingOrderId) return <OrderTrackingPage orderId={trackingOrderId} onClose={() => setTrackingOrderId(null)} onSwitchOrder={setTrackingOrderId} />;

  return (
    <div className="min-h-screen bg-slate-50">
      <div className="max-w-6xl mx-auto px-3 sm:px-6 py-5">
        <a href="/" className="inline-flex items-center gap-2 text-xs font-bold text-slate-600 hover:text-amber-700"><ArrowLeft className="w-4 h-4" /> Back to Bazaar</a>

        <div className="mt-5 grid lg:grid-cols-[250px_1fr] gap-5">
          <aside className="rounded-3xl bg-white border border-slate-200 p-3 h-fit shadow-sm">
            <div className="p-4 rounded-2xl bg-gradient-to-br from-amber-50 to-orange-50 border border-amber-100 mb-3">
              <div className="w-11 h-11 rounded-full bg-amber-500 text-white flex items-center justify-center font-black text-lg">{(user.name || 'B').charAt(0).toUpperCase()}</div>
              <p className="mt-3 text-sm font-black text-slate-900 truncate">{user.name || 'Buyer'}</p>
              <p className="text-[11px] text-slate-500 truncate">{user.email || user.phone}</p>
            </div>
            {menu.map(item => {
              const Icon = item.icon;
              return <button key={item.id} onClick={() => setSection(item.id)} className={`w-full flex items-center gap-3 px-3 py-3 rounded-xl text-left text-xs font-bold ${section === item.id ? 'bg-amber-100 text-amber-800' : 'text-slate-700 hover:bg-slate-50'}`}><Icon className="w-4 h-4" /><span className="flex-1">{item.label}</span>{item.badge ? <span className="px-1.5 py-0.5 rounded-full bg-rose-500 text-white text-[9px]">{item.badge}</span> : <ChevronRight className="w-3.5 h-3.5 text-slate-300" />}</button>;
            })}
          </aside>

          <main className="rounded-3xl bg-white border border-slate-200 shadow-sm p-5 sm:p-7">
            {section === 'overview' && <Overview user={user} addresses={addresses} currentOrders={currentOrders} onSection={setSection} />}
            {section === 'profile' && <section><Title icon={<User />} title="Update profile" /><div className="max-w-xl space-y-4"><Field label="Full name" value={profileName} onChange={setProfileName} /><Field label="Mobile number" value={profilePhone} onChange={setProfilePhone} /><div><label className="text-xs font-bold text-slate-700">Email</label><input value={user.email || ''} disabled className="mt-1.5 w-full rounded-xl border border-slate-200 bg-slate-100 px-3 py-2.5 text-sm text-slate-500" /></div><button onClick={saveProfile} disabled={savingProfile} className="inline-flex items-center gap-2 rounded-xl bg-slate-950 text-white px-4 py-2.5 text-xs font-black disabled:opacity-60 disabled:cursor-not-allowed"><Save className="w-4 h-4" /> {savingProfile ? 'Saving...' : 'Save profile'}</button></div></section>}
            {section === 'addresses' && <Addresses addresses={addresses} isAddingAddress={isAddingAddress} editingAddress={editingAddress} label={label} setLabel={setLabel} addressLine={addressLine} setAddressLine={setAddressLine} landmark={landmark} setLandmark={setLandmark} location={location} setLocation={setLocation} onNew={openNewAddress} onEdit={openEditAddress} onSave={saveAddress} savingAddress={savingAddress} onDefault={setDefaultAddress} onCancel={() => { setEditingAddress(null); setIsAddingAddress(false); setLocation(null); setAddressLine(''); setLandmark(''); }} />}
            {section === 'orders' && <Orders orders={buyerOrders} onTrack={setTrackingOrderId} onCancel={cancelBuyerOrder} cancellingOrderId={cancellingOrderId} title="Order history" />}
            {section === 'current' && <Orders orders={currentOrders} onTrack={setTrackingOrderId} onCancel={cancelBuyerOrder} cancellingOrderId={cancellingOrderId} title="Current order" current />}
            {section === 'dailyHelpHistory' && <DailyHelpHistory bookings={dailyHelpBookings} loading={dailyHelpLoading} />}
            {section === 'help' && <BuyerHelpSupport orderIds={buyerOrders.map(order => order.id)} />}
          </main>
        </div>
      </div>
    </div>
  );
};


const DailyHelpHistory = ({ bookings, loading }: { bookings: DailyHelpBooking[]; loading: boolean }) => {
  const history = bookings
    .filter(booking => terminalDailyHelpStatuses.has(booking.status))
    .sort((a, b) => new Date(b.scheduledStart).getTime() - new Date(a.scheduledStart).getTime());

  return <section>
    <Title icon={<CalendarDays />} title="Daily Help history" />
    {loading ? <div className="rounded-2xl bg-slate-50 p-8 text-center text-xs text-slate-500">Loading Daily Help history...</div>
      : history.length === 0 ? <div className="rounded-2xl bg-slate-50 p-8 text-center text-xs text-slate-500">No completed or cancelled Daily Help bookings yet.</div>
      : <div className="space-y-3">{history.map(booking => (
        <article key={booking.id} className="rounded-2xl border border-slate-200 p-4">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="min-w-0"><h2 className="text-sm font-black text-slate-900">{booking.serviceName}</h2><p className="mt-1 text-[11px] font-mono text-slate-500">{booking.id}</p></div>
            <span className={`rounded-full px-2.5 py-1 text-[10px] font-black ${booking.status === 'COMPLETED' ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800'}`}>{dailyHelpStatusLabel[booking.status] || booking.status}</span>
          </div>
          <div className="mt-3 grid gap-1 text-xs text-slate-600">
            <p><span className="font-bold">Scheduled:</span> {new Date(booking.scheduledStart).toLocaleString()}</p>
            {booking.professionalName && <p><span className="font-bold">Professional:</span> {booking.professionalName}</p>}
            <p><span className="font-bold">Duration:</span> {booking.requestedHours} hour(s)</p>
          </div>
        </article>
      ))}</div>}
  </section>;
};

const Title = ({ icon, title }: { icon: React.ReactNode; title: string }) => <div className="flex items-center gap-2 mb-6"><span className="text-amber-600">{icon}</span><h1 className="text-xl font-black text-slate-900">{title}</h1></div>;
const Field = ({ label, value, onChange }: { label: string; value: string; onChange: (v: string) => void }) => <div><label className="text-xs font-bold text-slate-700">{label}</label><input value={value} onChange={e => onChange(e.target.value)} className="mt-1.5 w-full rounded-xl border border-slate-300 px-3 py-2.5 text-sm outline-none focus:border-amber-500" /></div>;

const Overview = ({ user, addresses, currentOrders, onSection }: any) => (
  <section><Title icon={<User />} title="My Account" /><div className="grid sm:grid-cols-2 gap-4">
    <Card icon={<MapPin />} title="My address" value={addresses.find((a: SavedAddress) => a.isDefault)?.formattedAddress || addresses[0]?.addressLine1 || user.address || 'No address added'} action="Manage addresses" onClick={() => onSection('addresses')} />
    <Card icon={<Package />} title="Order history" value={`${currentOrders.length} current order(s) • View all orders`} action="View orders" onClick={() => onSection('orders')} />
    <Card icon={<User />} title="Profile" value={user.email || user.phone || ''} action="Update profile" onClick={() => onSection('profile')} />
    <Card icon={<HelpCircle />} title="Help & Support" value="Report an order problem, submit a complaint and track store responses." action="Open Help & Support" onClick={() => onSection('help')} />
  </div></section>
);

const Card = ({ icon, title, value, action, onClick }: any) => <button onClick={onClick} className="text-left rounded-2xl border border-slate-200 p-5 hover:border-amber-300 hover:shadow-sm transition-all"><div className="flex items-center gap-2 text-amber-600">{icon}<span className="text-xs font-black uppercase tracking-wide">{title}</span></div><p className="mt-3 text-sm font-bold text-slate-800 line-clamp-2">{value}</p><span className="mt-4 inline-flex items-center gap-1 text-[11px] font-black text-amber-700">{action}<ChevronRight className="w-3 h-3" /></span></button>;

const Addresses = (p: any) => <section><div className="flex items-center justify-between mb-6"><Title icon={<MapPin />} title="My addresses" /><button onClick={p.onNew} className="inline-flex items-center gap-1.5 rounded-xl bg-slate-950 text-white px-3 py-2 text-xs font-black"><Plus className="w-4 h-4" /> Add new address</button></div>
  {p.isAddingAddress || p.editingAddress !== null ? <div className="mb-6 rounded-2xl border border-amber-200 bg-amber-50/50 p-4 space-y-3"><div className="flex justify-between"><p className="text-xs font-black">{p.editingAddress ? 'Update address' : 'Add new address'}</p><button onClick={p.onCancel}><X className="w-4 h-4" /></button></div><div className="grid sm:grid-cols-2 gap-3"><Field label="Label" value={p.label} onChange={p.setLabel} /><Field label="House / Flat / Building" value={p.addressLine} onChange={p.setAddressLine} /><Field label="Nearby landmark" value={p.landmark} onChange={p.setLandmark} /></div><LocationPicker value={p.location} onChange={p.setLocation} /><button onClick={p.onSave} disabled={p.savingAddress} className="inline-flex items-center gap-2 rounded-xl bg-amber-600 text-white px-4 py-2.5 text-xs font-black disabled:opacity-60 disabled:cursor-not-allowed"><Save className="w-4 h-4" /> {p.savingAddress ? 'Saving...' : 'Save address'}</button></div> : null}
  {p.addresses.length === 0 && <div className="rounded-2xl bg-slate-50 p-8 text-center text-xs text-slate-500">No saved addresses yet. Add one for faster checkout.</div>}
  <div className="space-y-3">{p.addresses.map((a: SavedAddress) => <div key={a.id} className="rounded-2xl border border-slate-200 p-4 flex gap-3"><MapPin className="w-5 h-5 text-amber-600 shrink-0 mt-0.5" /><div className="flex-1 min-w-0"><div className="flex items-center gap-2"><b className="text-sm">{a.label}</b>{a.isDefault && <span className="text-[9px] font-black px-1.5 py-0.5 rounded-full bg-emerald-100 text-emerald-700">DEFAULT</span>}</div><p className="mt-1 text-xs text-slate-600">{[a.addressLine1, a.landmark, a.formattedAddress].filter(Boolean).join(', ')}</p><div className="mt-3 flex gap-2"><button onClick={() => p.onEdit(a)} className="inline-flex items-center gap-1 text-[11px] font-black text-amber-700"><Pencil className="w-3 h-3" /> Edit</button>{!a.isDefault && <button onClick={() => p.onDefault(a.id)} className="text-[11px] font-black text-slate-600">Make default</button>}</div></div></div>)}</div>
</section>;

const Orders = ({ orders, onTrack, onCancel, cancellingOrderId, title, current }: { orders: any[]; onTrack: (id: string) => void; onCancel: (order: any) => void; cancellingOrderId: string | null; title: string; current?: boolean }) => {
  const groups = toBuyerOrderGroupViewModels(orders);
  return <section><Title icon={<Package />} title={title} />
    {groups.length === 0 ? <div className="rounded-2xl bg-slate-50 p-8 text-center text-xs text-slate-500">{current ? 'No active order right now.' : 'No orders found.'}</div> :
      <div className="space-y-3">{groups.map(group => {
        const sourceOrder = group.sourceOrder;
        const cancellable = ['placed', 'accepted_by_seller'].includes(String(group.status).toLowerCase())
          && group.sellerOrders.every(item => ['placed', 'accepted_by_seller'].includes(item.status.toLowerCase()))
          && group.sellerOrders.every(item => !['paid', 'payment_confirmed'].includes(item.paymentStatus.toLowerCase()));
        return <article key={group.id} className="space-y-3 rounded-2xl border border-slate-200 p-4">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div><p className="text-sm font-black">{group.isMultiSeller ? 'Multi-store checkout' : group.sellerOrders[0]?.sellerName || 'Order'}</p>
              <p className="mt-1 text-xs text-slate-500">#{group.id} · {sourceOrder.placedAt || 'Date unavailable'}</p></div>
            <span className="rounded-full bg-amber-100 px-2.5 py-1 text-[10px] font-black uppercase text-amber-900">{group.status.replace(/_/g, ' ')}</span>
          </div>
          <div className="flex flex-wrap items-center justify-between gap-2 border-y border-slate-100 py-2 text-xs">
            <span className="text-slate-600">{group.itemCount} item(s) · {group.sellerOrders.length} seller order(s)</span>
            <strong className="text-sm tabular-nums text-slate-950">{formatINR(group.totalAmount)}</strong>
          </div>
          <div className="space-y-2">{group.sellerOrders.map(sellerOrder => <div key={sellerOrder.orderId} className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-slate-50 px-3 py-2.5">
            <div className="min-w-0"><p className="truncate text-xs font-bold text-slate-800">{sellerOrder.sellerName}</p>
              <p className="mt-0.5 text-[10px] text-slate-500">Order #{sellerOrder.orderId} · {sellerOrder.itemCount} item(s) · Payment {sellerOrder.paymentStatus.replace(/_/g, ' ')}</p></div>
            <span className="rounded-full bg-white px-2 py-1 text-[10px] font-bold text-slate-700">{sellerOrder.status.replace(/_/g, ' ')}</span>
          </div>)}</div>
          <div className="flex flex-wrap gap-2">
            {current && <button type="button" onClick={() => onTrack(group.id)} className="inline-flex min-h-11 items-center gap-1.5 rounded-xl bg-slate-950 px-3 py-2 text-[11px] font-black text-white"><MapPin className="h-3.5 w-3.5" /> Track order</button>}
            {cancellable && <button type="button" onClick={() => onCancel(sourceOrder)} disabled={cancellingOrderId !== null} className="inline-flex min-h-11 items-center gap-1.5 rounded-xl border border-rose-200 bg-white px-3 py-2 text-[11px] font-black text-rose-700 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-60">{cancellingOrderId === sourceOrder.id ? 'Cancelling…' : 'Cancel checkout'}</button>}
          </div>
        </article>;
      })}</div>}
  </section>;
};
