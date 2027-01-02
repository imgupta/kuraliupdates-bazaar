import React, { useEffect, useState } from 'react';
import {
  Bike,
  MapPin,
  Clock,
  CheckCircle2,
  AlertCircle,
  Phone,
  Navigation,
  KeyRound,
  DollarSign,
  Truck,
  Package,
  ShieldCheck,
  RefreshCw,
} from 'lucide-react';
import { Button } from '../../shared/ui';
import { useApp } from '../../context/AppContext';
import { Order } from '../../types';
import { deliveryApi } from '../../services/domains/deliveryApi';
import { LiveOrderMap } from '../../components/shared/LiveOrderMap';
import { groupCheckoutOrders } from '../../entities/orderGrouping';
import { DeliveryReturnsWorkspace } from '../../components/Delivery/DeliveryReturnsWorkspace';
import type { DeliveryRouteResponse } from '../../types/delivery';


const earningsLabel = (value: unknown) =>
  typeof value === 'number' && Number.isFinite(value) ? `₹${value}` : 'Unavailable';

const uniqueOrdersById = (items: Order[]): Order[] => {
  const statusPriority = (status: Order['status']): number => {
    switch (status) {
      case 'delivered': return 4;
      case 'picked_up':
      case 'assigned_to_delivery': return 3;
      case 'ready_for_pickup': return 1;
      default: return 2;
    }
  };

  const byId = new Map<string, Order>();
  for (const order of items) {
    const orderRecord = order as Order & { orderId?: string; orderNumber?: string; publicOrderId?: string };
    const rawId = orderRecord.orderNumber || orderRecord.publicOrderId || orderRecord.orderId || order.id;
    const id = String(rawId || '').trim().toLowerCase().replace(/\\s+/g, '');
    if (!id) continue;
    const existing = byId.get(id);
    if (!existing || statusPriority(order.status) > statusPriority(existing.status)) {
      byId.set(id, order);
    }
  }
  return [...byId.values()];
};

export const DeliveryDashboard: React.FC = () => {
  const {
    currentAgent,
    orders,
    claimDeliveryJob,
    completeDelivery,
    showToast,
    syncWithBackend,
  } = useApp();

  const handoverLocks = React.useRef(new Set<string>());
  const [handover, setHandover] = useState<Record<string, 'pending' | 'verified' | undefined>>({});
  const [otpInputs, setOtpInputs] = useState<{ [orderId: string]: string }>({});
  const [deliveryJobsLoading, setDeliveryJobsLoading] = useState(true);
  const [failedReads, setFailedReads] = useState<string[] | null>(null);
  const dispatchRevision = React.useRef(0);
  const updatingDispatch = React.useRef(false);
  const retryDispatch = React.useRef<(() => Promise<void>) | null>(null);
  const [backendAgent, setBackendAgent] = useState<any | null>(null);
  const [availabilitySaving, setAvailabilitySaving] = useState(false);
  const [liveAvailableOrders, setLiveAvailableOrders] = useState<Order[]>([]);
  const [myAssignedOrders, setMyAssignedOrders] = useState<Order[]>([]);
  const [currentRoute, setCurrentRoute] = useState<DeliveryRouteResponse>({ active: false, stops: [], orders: [] });
  const [resendingOtp, setResendingOtp] = useState<Record<string, boolean>>({});
  const [otpCooldowns, setOtpCooldowns] = useState<Record<string, number>>({});
  const [pickupSaving, setPickupSaving] = useState<Record<string, boolean>>({});
  const [, setCooldownTick] = useState(0);

  useEffect(() => {
    const timer = window.setInterval(() => setCooldownTick(value => value + 1), 1000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    let active = true;
    let refreshing = false;
    const refresh = async () => {
      if (!active || refreshing || updatingDispatch.current) return;
      const revision = dispatchRevision.current;
      refreshing = true;
      setDeliveryJobsLoading(true);
      try {
        // Keep the three live reads independent: a failure in the assigned-jobs
        // endpoint must never suppress otherwise valid available pickup jobs.
        const [agentResult, jobsResult, assignedResult, routeResult] = await Promise.allSettled([
          deliveryApi.getCurrentDeliveryAgent(),
          deliveryApi.getDeliveryAvailableJobs(),
          deliveryApi.getMyAssignedJobs(),
          deliveryApi.getCurrentRoute(),
        ]);
        if (!active || revision !== dispatchRevision.current) return;
        const failures: string[] = [];
        if (agentResult.status !== 'fulfilled' || !agentResult.value) failures.push('rider profile');
        if (jobsResult.status === 'rejected') failures.push('available pickups');
        if (assignedResult.status === 'rejected') failures.push('assigned jobs');
        if (routeResult.status === 'rejected') failures.push('active route');
        setFailedReads(failures);
        if (agentResult.status === 'fulfilled') setBackendAgent(agentResult.value);
        else console.warn('Unable to refresh delivery-agent profile:', agentResult.reason);

        if (jobsResult.status === 'fulfilled') setLiveAvailableOrders(jobsResult.value as Order[]);
        else console.warn('Unable to refresh available pickup jobs:', jobsResult.reason);

        if (assignedResult.status === 'fulfilled') setMyAssignedOrders(assignedResult.value as Order[]);
        else console.warn('Unable to refresh assigned delivery jobs:', assignedResult.reason);
        if (routeResult.status === 'fulfilled') setCurrentRoute(routeResult.value);
        else console.warn('Unable to refresh persisted rider route:', routeResult.reason);

        try {
          await syncWithBackend();
        } catch (error) {
          console.warn('Unable to refresh cached portal data:', error);
        }
      } finally {
        refreshing = false;
        if (active) setDeliveryJobsLoading(false);
      }
    };
    retryDispatch.current = refresh;
    void refresh();
    const interval = window.setInterval(refresh, 10000);
    return () => {
      active = false;
      retryDispatch.current = null;
      window.clearInterval(interval);
    };
  }, []);



  const agent = backendAgent
    ? {
        id: backendAgent.agentId,
        name: backendAgent.fullName,
        email: backendAgent.email,
        phone: backendAgent.phone,
        avatarUrl: backendAgent.avatarUrl || '',
        vehicleType: backendAgent.vehicleType,
        vehicleNumber: backendAgent.vehicleNumber,
        licenseNumber: backendAgent.licenseNumber,
        status: String(backendAgent.status || '').toLowerCase(),
        availableForJobs: backendAgent.availableForJobs !== false,
        rating: Number(backendAgent.rating || 0),
        totalTrips: Number(backendAgent.totalTrips || 0),
        currentLocality: backendAgent.currentLocality,
      }
    : currentAgent;

  // Share precise rider location only while at least one delivery is active.
  // The backend independently enforces the same rule for non-browser clients.
  // A cached order must not resurrect a cancelled or reassigned handover.
  const [changingDispatch, setChangingDispatch] = useState(false);
  const assignmentsStale = changingDispatch || !failedReads || failedReads.includes('assigned jobs') || failedReads.includes('rider profile');
  const myActiveOrders = groupCheckoutOrders(uniqueOrdersById(myAssignedOrders).filter(order =>
    (order.status === 'picked_up' || order.status === 'assigned_to_delivery')
    && order.fulfilmentMode !== 'STORE_PICKUP'
    && (!order.deliveryAgentId || order.deliveryAgentId === agent?.id)
  ));
  const hasActiveDelivery = !assignmentsStale && agent?.status === 'active' && myActiveOrders.length > 0;

  useEffect(() => {
    if (!agent?.id || !hasActiveDelivery || !navigator.geolocation) return;

    // GPS is collected locally and sent directly to our backend.
    // Google Maps is NOT involved in rider-location updates.
    const MIN_SEND_INTERVAL_MS = 10_000;
    const MIN_MOVEMENT_METERS = 15;
    const MAX_HEARTBEAT_INTERVAL_MS = 30_000;

    let watching = true;
    let lastSentAt = 0;
    let lastLatitude: number | null = null;
    let lastLongitude: number | null = null;

    const distanceMeters = (lat1: number, lon1: number, lat2: number, lon2: number) => {
      const earthRadius = 6_371_000;
      const toRadians = (degrees: number) => (degrees * Math.PI) / 180;
      const dLat = toRadians(lat2 - lat1);
      const dLon = toRadians(lon2 - lon1);
      const a =
        Math.sin(dLat / 2) ** 2 +
        Math.cos(toRadians(lat1)) *
          Math.cos(toRadians(lat2)) *
          Math.sin(dLon / 2) ** 2;
      return 2 * earthRadius * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    };

    const publish = (position: GeolocationPosition) => {
      if (!watching) return;
      const { latitude, longitude } = position.coords;
      const now = Date.now();

      const movedEnough =
        lastLatitude === null ||
        lastLongitude === null ||
        distanceMeters(lastLatitude, lastLongitude, latitude, longitude) >= MIN_MOVEMENT_METERS;

      const heartbeatDue = now - lastSentAt >= MAX_HEARTBEAT_INTERVAL_MS;
      const sendDue = now - lastSentAt >= MIN_SEND_INTERVAL_MS && (movedEnough || heartbeatDue);

      if (!sendDue) return;

      lastSentAt = now;
      lastLatitude = latitude;
      lastLongitude = longitude;
      void deliveryApi.updateDeliveryLocation(agent.id, latitude, longitude);
    };

    const watchId = navigator.geolocation.watchPosition(
      publish,
      () => undefined,
      { enableHighAccuracy: true, maximumAge: 5_000, timeout: 15_000 }
    );

    return () => {
      watching = false;
      navigator.geolocation.clearWatch(watchId);
    };
  }, [agent?.id, hasActiveDelivery]);

  const toggleRiderAvailability = async () => {
    if (!backendAgent || availabilitySaving || String(backendAgent.status || '').toUpperCase() !== 'ACTIVE') return;
    setAvailabilitySaving(true);
    try {
      const updated = await deliveryApi.setAvailability(backendAgent.availableForJobs === false);
      setBackendAgent(updated);
      if (updated.availableForJobs === false) {
        setLiveAvailableOrders([]);
      } else {
        try {
          setLiveAvailableOrders(await deliveryApi.getDeliveryAvailableJobs() as Order[]);
          setFailedReads(previous => previous?.filter(read => read !== 'available pickups') ?? null);
        } catch {
          setFailedReads(previous => [...new Set([...(previous ?? []), 'available pickups'])]);
          showToast('You are online. Pickup availability is unconfirmed. Retry dispatch.', 'error');
          return;
        }
      }
      showToast(updated.availableForJobs === false ? 'You are offline. No new jobs will be assigned.' : 'You are online and can accept new jobs.', 'success');
    } catch (error: any) { showToast(error?.message || 'Unable to update availability.', 'error'); }
    finally { setAvailabilitySaving(false); }
  };

  // Normalize duplicate records from overlapping background syncs. When the same
  // order appears with conflicting states, keep the most advanced server state.
  const uniqueOrders = uniqueOrdersById(orders);

  const activeOrderIds = new Set(myActiveOrders.map(order => order.id));

  // Available jobs come from the live dispatch endpoint. Never fall back to stale
  // local READY_FOR_PICKUP records when the server currently returns no jobs.
  const availableOrders = agent?.status === 'active' && backendAgent?.availableForJobs !== false
    ? groupCheckoutOrders(uniqueOrdersById(liveAvailableOrders).filter(
        o => o.status === 'ready_for_pickup'
          && !o.deliveryAgentId
      )).filter(o => !activeOrderIds.has(o.id))
    : [];

  const pickupUnavailable = !failedReads || failedReads.includes('available pickups') || failedReads.includes('rider profile');
  const pickupsPaused = backendAgent?.availableForJobs === false;

  // Delivered completed orders
  const completedOrders = groupCheckoutOrders(uniqueOrdersById(uniqueOrders.filter(
    o => o.deliveryAgentId === agent?.id && o.status === 'delivered'
  )));

  const [claimingOrderIds, setClaimingOrderIds] = useState<Record<string, boolean>>({});

  const routeUnavailable = !failedReads || failedReads.includes('active route');
  const addingToRoute = currentRoute.active || myActiveOrders.length > 0;
  const claimUnavailable = changingDispatch || pickupUnavailable || routeUnavailable || (assignmentsStale && addingToRoute);

  // Ignore polls started before a confirmed change. Only a complete refresh
  // can remove the warning when the new assignment or route cannot be read.
  const refreshAfterChange = async (confirmation: string) => {
    dispatchRevision.current++;
    try {
      const assigned = await deliveryApi.getMyAssignedJobs();
      setMyAssignedOrders(assigned);
      await syncWithBackend();
      setCurrentRoute(await deliveryApi.getCurrentRoute());
      setFailedReads(previous => previous?.filter(read => read !== 'assigned jobs' && read !== 'active route') ?? previous);
    } catch {
      setFailedReads(previous => Array.from(new Set([...(previous ?? []), 'assigned jobs', 'active route'])));
      showToast(confirmation + ' Refresh dispatch to check your assignments.', 'error');
    }
  };

  const handleClaim = async (job: Order) => {
    if (!agent) {
      window.location.assign('/register/delivery');
      return;
    }
    const claimKey = job.checkoutGroupId || job.id;
    if (claimUnavailable || claimingOrderIds[claimKey]) return;
    if (updatingDispatch.current) return;
    updatingDispatch.current = true;
    setChangingDispatch(true);
    setClaimingOrderIds(prev => ({ ...prev, [claimKey]: true }));
    try {
      const childOrderIds = job.checkoutGroupOrderIds || [job.id];
      const isMultiSellerCheckout = Boolean(job.checkoutGroupId && childOrderIds.length > 1);
      if (isMultiSellerCheckout) {
        await deliveryApi.claimDeliveryCheckoutGroup(job.checkoutGroupId!, agent.id);
      } else {
        await claimDeliveryJob(childOrderIds[0] || job.id, agent.id);
      }
      const childIds = new Set(job.checkoutGroupOrderIds || [job.id]);
      setLiveAvailableOrders(prev => prev.filter(order => !childIds.has(order.id)));
      await refreshAfterChange('Claim accepted.');
    } catch (error: any) {
      showToast(error?.message || 'Unable to accept this delivery job.', 'error');
    } finally {
      updatingDispatch.current = false;
      setChangingDispatch(false);
      setClaimingOrderIds(prev => ({ ...prev, [claimKey]: false }));
    }
  };

  const handleConfirmSellerPickup = async (orderId: string) => {
    if (assignmentsStale || pickupSaving[orderId]) return;
    if (updatingDispatch.current) return;
    updatingDispatch.current = true;
    setChangingDispatch(true);
    setPickupSaving(prev => ({ ...prev, [orderId]: true }));
    try {
      await deliveryApi.confirmSellerPickup(orderId);
      showToast('Seller pickup confirmed. Continue to the next stop.', 'success');
      await refreshAfterChange('Seller pickup confirmed.');
    } catch (error: any) {
      showToast(error?.message || 'Unable to confirm this seller pickup.', 'error');
    } finally {
      updatingDispatch.current = false;
      setChangingDispatch(false);
      setPickupSaving(prev => ({ ...prev, [orderId]: false }));
    }
  };

  const handleResendDeliveryOtp = async (orderId: string) => {
    if (handoverLocks.current.has(orderId) || resendingOtp[orderId] || (otpCooldowns[orderId] || 0) > Date.now()) return;
    handoverLocks.current.add(orderId);
    setResendingOtp(prev => ({ ...prev, [orderId]: true }));
    try {
      const result = await deliveryApi.resendDeliveryOtp(orderId);
      showToast(result.message || 'Delivery OTP resent to the customer.', 'success');
      setOtpCooldowns(prev => ({ ...prev, [orderId]: Date.now() + 60_000 }));
    } catch (error: any) {
      showToast(error?.message || 'Unable to resend delivery OTP.', 'error');
    } finally {
      handoverLocks.current.delete(orderId);
      setResendingOtp(prev => ({ ...prev, [orderId]: false }));
    }
  };

  const handleVerifyDeliveryOtp = async (orderId: string, inputKey: string = orderId) => {
    if (handoverLocks.current.has(orderId) || resendingOtp[orderId]) return;
    const enteredOtp = otpInputs[inputKey] || '';
    if (!/^\d{4}$/.test(enteredOtp.trim())) {
      showToast('Please enter the customer’s 4-digit OTP upon delivery.', 'error');
      return;
    }

    // React may batch multiple events before the disabled button renders.
    handoverLocks.current.add(orderId);
    setHandover(prev => ({ ...prev, [orderId]: 'pending' }));
    let confirmed = false;
    try {
      const res = await completeDelivery(orderId, enteredOtp.trim());
      confirmed = res.success;
      if (confirmed) {
        setHandover(prev => ({ ...prev, [orderId]: 'verified' }));
        setOtpInputs(prev => ({ ...prev, [inputKey]: '' }));
      }
      showToast(res.message, confirmed ? 'success' : 'error');
    } catch {
      showToast('Delivery not confirmed. Check the assigned jobs before retrying.', 'error');
    } finally {
      // Refresh without replaying the mutation. A stale card cannot repeat a confirmed handover.
      void retryDispatch.current?.();
      if (!confirmed) {
        handoverLocks.current.delete(orderId);
        setHandover(prev => ({ ...prev, [orderId]: undefined }));
      }
    }
  };

  return (
    <div className="space-y-6">
      {/* Rider Header Banner */}
      <div className="bg-gradient-to-r from-emerald-700 via-teal-700 to-emerald-800 rounded-3xl p-6 sm:p-8 text-white shadow-xl relative overflow-hidden">
        <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            <div className="w-16 h-16 rounded-2xl bg-white/10 backdrop-blur-md flex items-center justify-center border border-white/20 shrink-0">
              <Bike className="w-8 h-8 text-emerald-200" />
            </div>
            <div>
              <div className="flex items-center gap-2 flex-wrap">
                <h1 className="text-xl sm:text-2xl font-black tracking-tight">
                  {agent?.name || 'Kurali Express Partner'}
                </h1>
                <span className="text-[10px] font-extrabold uppercase px-2.5 py-0.5 rounded-full bg-emerald-500/20 text-emerald-200 border border-emerald-400/30">
                  {agent?.status || 'Status unknown'}
                </span>
              </div>
              <p className="text-xs text-emerald-100 mt-1">
                Vehicle: <strong>{agent?.vehicleNumber} ({agent?.vehicleType})</strong> &bull; Rating: <strong>★ {agent?.rating}</strong> &bull; Zone: <strong>{agent?.currentLocality}</strong>
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {backendAgent && String(backendAgent.status || '').toUpperCase() === 'ACTIVE' && (
              <button type="button" onClick={() => void toggleRiderAvailability()} disabled={availabilitySaving}
                className={`ku-ui-focus min-h-12 rounded-xl px-4 py-2 text-sm font-extrabold motion-safe:transition-colors disabled:opacity-60 ${backendAgent.availableForJobs === false ? 'bg-slate-200 text-slate-800' : 'bg-white text-emerald-900'}`}>
                {availabilitySaving ? 'Updating…' : backendAgent.availableForJobs === false ? 'Go Online' : 'Go Offline'}
              </button>
            )}
            {backendAgent && String(backendAgent.status || '').toUpperCase() === 'PENDING' && (
              <span className="rounded-xl px-4 py-2 text-xs font-extrabold bg-amber-100 text-amber-900 border border-amber-300">
                Pending admin approval
              </span>
            )}
          </div>
        </div>

        {/* Earnings Stats */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-6 pt-6 border-t border-white/10">
          <div className="bg-white/10 backdrop-blur-xs p-3 rounded-2xl">
            <span className="text-[10px] uppercase font-bold text-emerald-200 block">Today's Earnings</span>
            <span className="text-xl font-black text-white">{earningsLabel(backendAgent?.todayEarnings)}</span>
          </div>
          <div className="bg-white/10 backdrop-blur-xs p-3 rounded-2xl">
            <span className="text-[10px] uppercase font-bold text-emerald-200 block">Total Lifetime Trips</span>
            <span className="text-xl font-black text-white">{agent?.totalTrips || 0} trips</span>
          </div>
          <div className="bg-white/10 backdrop-blur-xs p-3 rounded-2xl">
            <span className="text-[10px] uppercase font-bold text-emerald-200 block">Total Payout Credited</span>
            <span className="text-xl font-black text-white">{earningsLabel(backendAgent?.totalEarnings)}</span>
          </div>
          <div className="bg-white/10 backdrop-blur-xs p-3 rounded-2xl">
            <span className="text-[10px] uppercase font-bold text-emerald-200 block">Active Runs</span>
            <span className="text-xl font-black text-white">{myActiveOrders.length}</span>
          </div>
        </div>
      </div>

      <div role="status" aria-atomic="true" className="empty:hidden">
        {failedReads === null ? <p className="font-semibold">Checking dispatch…</p> :
          failedReads.length > 0 && (
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-amber-400 bg-amber-50 p-4 text-amber-950">
              <div className="min-w-0 flex-1 basis-60">
                <p className="font-bold">Could not refresh {failedReads.join(', ')}.</p>
                <p className="mt-1 text-sm">Details may be out of date. Check your connection and retry when stopped.</p>
              </div>
              <Button type="button" className="min-h-12" disabled={deliveryJobsLoading}
                onClick={() => void retryDispatch.current?.()}>
                {deliveryJobsLoading ? 'Refreshing…' : 'Retry dispatch'}
              </Button>
            </div>
          )}
      </div>

      {/* Active Deliveries En Route */}
      {myActiveOrders.length > 0 && (
        <div className="space-y-3">
          <div className="flex items-center gap-2">
            <div className="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-ping"></div>
            <h3 className="text-sm font-extrabold text-slate-900 uppercase tracking-wide">
              My Active Route ({myActiveOrders.length} buyer orders)
            </h3>
          </div>
          <p className="text-xs text-slate-500">
            Compatible orders are shown together here. Confirm each seller pickup and complete each buyer order with its own handover OTP.
          </p>
          {currentRoute?.active && (
            <div className="rounded-2xl border border-emerald-200 bg-white p-4 shadow-sm space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-extrabold uppercase tracking-wide text-emerald-800">Dispatch route plan</p>
                  <p className="text-[11px] text-slate-500">Route {String(currentRoute.route?.routeId || '').slice(0, 8)} · Revision {currentRoute.route?.revision ?? 1}</p>
                </div>
                <div className="text-right">
                  <p className="text-sm font-black text-slate-900">{currentRoute.route?.totalDistanceKm ?? '—'} km</p>
                  <p className="text-[10px] text-slate-500">{routeUnavailable ? 'Last known route distance' : 'Verified route distance'}</p>
                </div>
              </div>
              <ol className="space-y-2">
                {(currentRoute.stops || []).map(stop => (
                  <li key={stop.stopId} className="flex items-start gap-3 rounded-xl bg-slate-50 p-3">
                    <span className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-[11px] font-black ${stop.status === 'COMPLETED' ? 'bg-emerald-100 text-emerald-800' : 'bg-blue-100 text-blue-800'}`}>
                      {stop.sequence}
                    </span>
                    <div className="min-w-0 flex-1">
                      <p className="text-xs font-bold text-slate-900">
                        {stop.type === 'SELLER_PICKUP' ? 'Pickup · ' : 'Drop-off · '}{stop.label || stop.locality || stop.orderId}
                      </p>
                      <p className="text-[11px] text-slate-500">{stop.address || stop.locality || 'Address unavailable'}</p>
                    </div>
                    <span className={`shrink-0 text-[10px] font-bold ${stop.status === 'COMPLETED' ? 'text-emerald-700' : 'text-amber-700'}`}>
                      {stop.status === 'COMPLETED' ? 'Done' : 'Pending'}
                    </span>
                  </li>
                ))}
              </ol>
            </div>
          )}

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            {myActiveOrders.map(ord => {
              const jobId = ord.trackingOrderId || ord.id;
              const verification = handover[jobId];
              const busy = assignmentsStale || !!verification || !!resendingOtp[jobId];
              return (
                <div
                  key={ord.id}
                  className="bg-white rounded-3xl border-2 border-emerald-400 p-5 shadow-md space-y-4"
                >
                  <div className="flex items-center justify-between border-b border-slate-100 pb-3">
                    <div>
                      <span className="font-mono font-extrabold text-xs text-emerald-700">#{ord.id}</span>
                      <p className="text-xs font-bold text-slate-900 mt-0.5">
                        Payout estimate unavailable
                        {!ord.checkoutGroupId && ord.distanceKm > 0 && ` · ${ord.distanceKm} km`}
                      </p>
                    </div>
                    <span className="text-[10px] font-extrabold px-2.5 py-1 rounded-full bg-emerald-100 text-emerald-800 uppercase">
                      En Route
                    </span>
                  </div>

                  {/* Route Steps */}
                  <div className="space-y-2 text-xs">
                    {(ord.checkoutGroupOrders || [ord]).map((stop, index) => (
                      <div key={stop.id} className="flex items-start justify-between gap-2 bg-slate-50 p-2.5 rounded-xl border border-slate-200">
                        <div className="flex items-start gap-2 min-w-0">
                          <MapPin className="w-4 h-4 text-blue-600 shrink-0 mt-0.5" />
                          <div className="min-w-0">
                            <span className="font-bold text-slate-800 block">Stop {index + 1}: {stop.sellerName || stop.sellerId}</span>
                            <span className="text-[11px] text-slate-500">{stop.sellerAddress || stop.sellerLocality}</span>
                          </div>
                        </div>
                        {stop.status === 'picked_up' ? (
                          <span className="shrink-0 text-[10px] font-bold text-emerald-700">Collected</span>
                        ) : (
                          <button type="button" onClick={() => void handleConfirmSellerPickup(stop.id)}
                            disabled={assignmentsStale || !!pickupSaving[stop.id]}
                            className="shrink-0 rounded-lg bg-blue-700 px-2.5 py-1.5 text-[10px] font-bold text-white disabled:opacity-50">
                            {pickupSaving[stop.id] ? 'Saving…' : 'Mark collected'}
                          </button>
                        )}
                      </div>
                    ))}

                    <div className="flex items-start gap-2 bg-slate-50 p-2.5 rounded-xl border border-slate-200">
                      <Navigation className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
                      <div>
                        <span className="font-bold text-slate-800 block">Deliver to: {ord.buyerName}</span>
                        <span className="text-[11px] text-slate-500">{ord.deliveryAddress}</span>
                        <span className="text-[11px] text-slate-500 block">Phone: {ord.buyerPhone}</span>
                      </div>
                    </div>
                  </div>

                  <div className="overflow-hidden rounded-2xl border border-slate-200">
                    <div className="flex items-center justify-between gap-3 bg-slate-50 px-3 py-2">
                      <div>
                        <p className="text-xs font-extrabold text-slate-800">Live delivery map</p>
                        <p className="text-[10px] text-slate-500">Rider location refreshes automatically</p>
                      </div>
                      <a
                        href={`https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(ord.deliveryAddress || ord.deliveryLocality || 'Kurali, Punjab')}&waypoints=${encodeURIComponent((ord.checkoutGroupOrders || []).map(stop => stop.sellerAddress || stop.sellerLocality).filter(Boolean).join('|'))}`}
                        target="_blank"
                        rel="noreferrer"
                        className="inline-flex shrink-0 items-center gap-1 rounded-lg bg-emerald-700 px-3 py-2 text-[11px] font-bold text-white hover:bg-emerald-800"
                      >
                        <Navigation className="h-3.5 w-3.5" /> Navigate
                      </a>
                    </div>
                    <LiveOrderMap orderId={ord.trackingOrderId || ord.id} sellerAddress={(ord.checkoutGroupOrders || [ord]).map(stop => stop.sellerAddress || stop.sellerLocality).join(' · ')} destinationAddress={ord.deliveryAddress} orderStatus={ord.status} />
                  </div>

                  {/* Customer Handover OTP input */}
                  <div className="pt-2 border-t border-slate-100">
                    <label htmlFor={`handover-${ord.id}`} className="block text-[11px] font-bold text-slate-700 mb-1">
                      Customer 4-Digit Handover OTP *
                    </label>
                    <div className="flex gap-2">
                      <div className="relative flex-1">
                        <KeyRound className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
                        <input
                          type="text"
                          id={`handover-${ord.id}`}
                          inputMode="numeric"
                          disabled={busy}
                          maxLength={4}
                          value={otpInputs[ord.id] || ''}
                          onChange={e =>
                            setOtpInputs(prev => ({ ...prev, [ord.id]: e.target.value.replace(/\D/g, '') }))
                          }
                          placeholder="e.g. 5831"
                          className="w-full pl-9 pr-3 py-2 bg-slate-50 border border-slate-300 rounded-xl text-center font-mono font-bold text-slate-900 text-sm focus:outline-none focus:border-emerald-500 focus:bg-white"
                        />
                      </div>
                      <button
                        type="button"
                        aria-busy={verification === 'pending'}
                        onClick={() => void handleVerifyDeliveryOtp(jobId, ord.id)}
                        disabled={busy || (ord.checkoutGroupOrders || [ord]).some(stop => stop.status !== 'picked_up')}
                        className="min-h-11 disabled:cursor-not-allowed px-4 py-2 bg-emerald-700 hover:bg-emerald-800 text-white font-bold rounded-xl text-xs transition-colors cursor-pointer flex items-center gap-1.5 shrink-0"
                      >
                        <CheckCircle2 className="w-4 h-4" />
                        <span aria-live="polite">{verification === 'pending' ? 'Verifying…' : verification === 'verified' ? 'Verified' : 'Verify OTP'}</span>
                      </button>
                    </div>
                    <div className="mt-2 flex items-center justify-between gap-3">
                      <p className="text-[10px] text-slate-500">A new code appears in the customer's app. Ask them to open order tracking.</p>
                      <button
                        type="button"
                        disabled={busy || (ord.checkoutGroupOrders || [ord]).some(stop => stop.status !== 'picked_up') || (otpCooldowns[ord.trackingOrderId || ord.id] || 0) > Date.now()}
                        onClick={() => void handleResendDeliveryOtp(ord.trackingOrderId || ord.id)}
                        className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-emerald-200 px-3 py-2 text-[11px] font-bold text-emerald-800 disabled:cursor-not-allowed disabled:opacity-50"
                      >
                        <RefreshCw className={`h-3.5 w-3.5 ${resendingOtp[ord.trackingOrderId || ord.id] ? 'animate-spin' : ''}`} />
                        {resendingOtp[ord.trackingOrderId || ord.id] ? 'Sending…' : (otpCooldowns[ord.trackingOrderId || ord.id] || 0) > Date.now() ? `New OTP in ${Math.ceil(((otpCooldowns[ord.trackingOrderId || ord.id] || 0) - Date.now()) / 1000)}s` : 'Generate new app OTP'}
                      </button>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      <DeliveryReturnsWorkspace />

      {/* Available Job Board */}
      <div className="space-y-3">
        <h3 className="text-base font-extrabold text-slate-900">
          Available Pickup Orders in Kurali{!pickupUnavailable && agent?.status === 'active' && !pickupsPaused && ` (${availableOrders.length})`}
        </h3>

        {availableOrders.length === 0 ? (
          <div className="rounded-2xl border border-slate-200 bg-white p-5 text-center">
            <Package aria-hidden="true" className="mx-auto mb-2 size-8 text-slate-600" />
            <p className="font-bold text-slate-900">
              {failedReads === null ? 'Loading pickups…' :
                pickupUnavailable ? 'Pickup availability is unconfirmed.' :
                agent?.status !== 'active' ? 'An active rider profile is required for pickups.' :
                pickupsPaused ? 'Pickups paused. Choose Go Online to see new jobs.' :
                'No new orders waiting for pickup right now.'}
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {availableOrders.map(ord => {
              return (
                <div
                  key={ord.id}
                  className="bg-white rounded-2xl border border-slate-200 p-4 shadow-xs flex flex-col justify-between space-y-3"
                >
                  <div className="flex items-start justify-between">
                    <div>
                      <span className="font-mono font-bold text-xs text-slate-700">#{ord.id}</span>
                      <h4 className="font-bold text-xs text-slate-900 mt-0.5">{ord.checkoutGroupOrders?.length ? `Collect from ${ord.checkoutGroupOrders.length} stores` : `Pickup from: ${ord.sellerName}`}</h4>
                      {(ord.checkoutGroupOrders || [ord]).map(stop => <p key={stop.id} className="text-[11px] text-slate-500">{stop.sellerName || stop.sellerId} · {stop.sellerAddress || stop.sellerLocality}</p>)}
                    </div>

                    <div className="text-right">
                      <span className="text-xs font-semibold text-slate-700">Payout estimate unavailable</span>
                      {!ord.checkoutGroupId && ord.distanceKm > 0 && <span className="text-xs text-slate-600 block">{ord.distanceKm} km</span>}
                    </div>
                  </div>

                  <div className="bg-slate-50 p-2.5 rounded-xl border border-slate-200/80 text-xs">
                    <span className="font-semibold text-slate-700 block">Delivery area</span>
                    <span className="text-[11px] text-slate-500 truncate block">{ord.deliveryLocality || 'Kurali'}</span>
                  </div>

                  <button
                    onClick={() => void handleClaim(ord)}
                    disabled={claimUnavailable || !!claimingOrderIds[ord.checkoutGroupId || ord.id]}
                    className="ku-ui-focus min-h-12 w-full py-2.5 bg-emerald-800 hover:bg-emerald-900 text-white font-extrabold rounded-xl text-sm motion-safe:transition-colors shadow-sm cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed flex items-center justify-center gap-1.5"
                  >
                    <Truck className="w-4 h-4" />
                    <span>{claimingOrderIds[ord.checkoutGroupId || ord.id]
                      ? (addingToRoute ? 'Adding to route…' : 'Claiming…')
                      : `${addingToRoute ? 'Add to active route' : 'Claim'} · ${ord.checkoutGroupOrders?.length || 1} pickup${(ord.checkoutGroupOrders?.length || 1) > 1 ? 's' : ''}`}</span>
                  </button>
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* Completed Orders List */}
      {completedOrders.length > 0 && (
        <div className="space-y-3 pt-4 border-t border-slate-200">
          <h3 className="text-sm font-extrabold text-slate-800">Your Completed Deliveries ({completedOrders.length})</h3>
          <div className="space-y-2">
            {completedOrders.map(ord => (
              <div
                key={ord.id}
                className="bg-white p-3 rounded-2xl border border-slate-200 flex items-center justify-between text-xs"
              >
                <div>
                  <span className="font-mono font-bold text-slate-700">#{ord.id}</span>
                  <span className="text-slate-500 ml-2">&bull; Delivered to {ord.buyerName}</span>
                </div>
                <span className="text-emerald-700 font-bold bg-emerald-50 px-2 py-0.5 rounded-full">
                  Delivered &amp; Paid
                </span>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
