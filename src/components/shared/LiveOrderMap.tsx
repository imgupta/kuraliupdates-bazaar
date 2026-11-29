import React, { useEffect, useMemo, useRef, useState } from 'react';
import { MapPin, Route } from 'lucide-react';
import { trackingApi } from '../../services/domains/trackingApi';
import { loadKuraliGoogleMaps } from '../../services/maps/googleMapsLoader';

interface LiveOrderMapProps {
  orderId: string;
  fallbackBuyer?: { latitude?: number; longitude?: number };
  sellerAddress?: string;
  destinationAddress?: string;
  orderStatus?: string;
  trackingSnapshot?: any;
}

declare global {
  interface Window {
    google?: any;
    gm_authFailure?: () => void;
  }
}

type Point = { lat: number; lng: number };
const DEFAULT_KURALI: Point = { lat: 30.903, lng: 76.426 };

const toPoint = (latitude: unknown, longitude: unknown): Point | null => {
  if (latitude === null || latitude === undefined || latitude === '' || longitude === null || longitude === undefined || longitude === '') return null;
  const lat = Number(latitude);
  const lng = Number(longitude);
  if (!Number.isFinite(lat) || !Number.isFinite(lng) || lat < -90 || lat > 90 || lng < -180 || lng > 180 || (lat === 0 && lng === 0)) return null;
  return { lat, lng };
};

const distanceKm = (a: Point, b: Point) => {
  const radians = (n: number) => n * Math.PI / 180;
  const dLat = radians(b.lat - a.lat);
  const dLng = radians(b.lng - a.lng);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(radians(a.lat)) * Math.cos(radians(b.lat)) * Math.sin(dLng / 2) ** 2;
  return 6371 * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
};

export const LiveOrderMap: React.FC<LiveOrderMapProps> = ({
  orderId, fallbackBuyer, sellerAddress, orderStatus, trackingSnapshot,
}) => {
  const mapRef = useRef<HTMLDivElement>(null);
  const mapReadyRef = useRef(false);
  const map = useRef<any>(null);
  const buyerMarker = useRef<any>(null);
  const riderMarker = useRef<any>(null);
  const sellerMarker = useRef<any>(null);
  const routeLine = useRef<any>(null);
  const [tracking, setTracking] = useState<any>(trackingSnapshot || null);
  const [googleMapsFailed, setGoogleMapsFailed] = useState(false);
  const [mapReady, setMapReady] = useState(false);
  const [routeDistance, setRouteDistance] = useState<string | null>(null);
  const sellerPoint = useMemo(() => toPoint(tracking?.sellerLatitude, tracking?.sellerLongitude), [tracking?.sellerLatitude, tracking?.sellerLongitude]);

  const fallbackBuyerPoint = useMemo(() => toPoint(fallbackBuyer?.latitude, fallbackBuyer?.longitude), [fallbackBuyer?.latitude, fallbackBuyer?.longitude]);
  const buyerPoint = useMemo(() => toPoint(tracking?.buyerLatitude, tracking?.buyerLongitude) || fallbackBuyerPoint, [tracking?.buyerLatitude, tracking?.buyerLongitude, fallbackBuyerPoint]);
  const riderPoint = useMemo(() => toPoint(tracking?.agentLatitude, tracking?.agentLongitude), [tracking?.agentLatitude, tracking?.agentLongitude]);
  const pickupAddress = [tracking?.sellerAddress || sellerAddress, tracking?.sellerLocality, 'Punjab, India'].filter(Boolean).join(', ');
  const status = String(tracking?.status || orderStatus || '').toLowerCase();
  const enRouteToCustomer = ['picked_up', 'out_for_delivery', 'delivered'].includes(status);
  const nextStopPoint = !enRouteToCustomer ? sellerPoint : buyerPoint;

  const fallbackPoint = useMemo(() => riderPoint || buyerPoint || DEFAULT_KURALI, [riderPoint, buyerPoint]);
  const bbox = useMemo(() => [
    Math.max(-180, fallbackPoint.lng - 0.02),
    Math.max(-90, fallbackPoint.lat - 0.015),
    Math.min(180, fallbackPoint.lng + 0.02),
    Math.min(90, fallbackPoint.lat + 0.015),
  ].join(','), [fallbackPoint.lat, fallbackPoint.lng]);
  const mapsKey = (import.meta.env.VITE_GOOGLE_MAPS_API_KEY as string | undefined)?.trim();
  const useOpenStreetMap = !mapsKey || googleMapsFailed;

  useEffect(() => {
    let mounted = true;
    let mapReadyTimeoutId: number | undefined;
    map.current = null;
    setMapReady(false);
    mapReadyRef.current = false;
    setGoogleMapsFailed(false);
    setRouteDistance(null);

    if (!mapsKey) {
      setGoogleMapsFailed(true);
      return () => { mounted = false; };
    }

    const previousAuthFailure = window.gm_authFailure;
    window.gm_authFailure = () => {
      previousAuthFailure?.();
      if (mounted) { setGoogleMapsFailed(true); setMapReady(false); }
    };

    const loadMaps = async () => {
      await loadKuraliGoogleMaps(mapsKey);
      if (!mounted || !mapRef.current || !window.google?.maps) return;
      map.current = new window.google.maps.Map(mapRef.current, {
        center: buyerPoint || DEFAULT_KURALI,
        zoom: 14,
        mapTypeControl: false,
        streetViewControl: false,
        fullscreenControl: true,
      });
      routeLine.current = new window.google.maps.Polyline({
        map: map.current, geodesic: true, strokeColor: '#047857', strokeOpacity: 0.9, strokeWeight: 5,
      });
      window.google.maps.event.addListenerOnce(map.current, 'idle', () => {
        if (mapReadyTimeoutId !== undefined) window.clearTimeout(mapReadyTimeoutId);
        if (mounted) { mapReadyRef.current = true; setMapReady(true); }
      });
      mapReadyTimeoutId = window.setTimeout(() => {
        if (mounted && !mapReadyRef.current) setGoogleMapsFailed(true);
      }, 12000);
    };

    loadMaps().catch(() => { if (mounted) setGoogleMapsFailed(true); });
    return () => {
      mounted = false;
      if (mapReadyTimeoutId !== undefined) window.clearTimeout(mapReadyTimeoutId);
      if (window.gm_authFailure !== previousAuthFailure) window.gm_authFailure = previousAuthFailure;
    };
  // Map is recreated when the order or fallback destination changes.
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [orderId, fallbackBuyerPoint?.lat, fallbackBuyerPoint?.lng, mapsKey]);

  useEffect(() => {
    if (trackingSnapshot !== undefined) {
      setTracking(trackingSnapshot);
      return;
    }
    let cancelled = false;
    const refresh = async () => {
      const data = await trackingApi.getLiveTracking(orderId);
      if (!cancelled && data) setTracking(data);
    };
    setTracking(null);
    void refresh();
    const timer = window.setInterval(() => { void refresh(); }, 10000);
    return () => { cancelled = true; window.clearInterval(timer); };
  }, [orderId, trackingSnapshot]);

  useEffect(() => {
    if (!map.current || !window.google?.maps || !mapReady) return;
    if (buyerPoint) {
      if (!buyerMarker.current) buyerMarker.current = new window.google.maps.Marker({ map: map.current, position: buyerPoint, label: 'C', title: 'Customer destination' });
      else buyerMarker.current.setPosition(buyerPoint);
    }
    if (riderPoint) {
      if (!riderMarker.current) riderMarker.current = new window.google.maps.Marker({ map: map.current, position: riderPoint, label: 'R', title: 'Delivery partner current location' });
      else riderMarker.current.setPosition(riderPoint);
    }
    if (sellerPoint) {
      if (!sellerMarker.current) sellerMarker.current = new window.google.maps.Marker({ map: map.current, position: sellerPoint, label: 'S', title: 'Seller pickup location' });
      else sellerMarker.current.setPosition(sellerPoint);
    }
    routeLine.current?.setPath(!enRouteToCustomer && sellerPoint
      ? [riderPoint, sellerPoint].filter(Boolean)
      : [riderPoint, buyerPoint].filter(Boolean));
    setRouteDistance(riderPoint && nextStopPoint
      ? `~${distanceKm(riderPoint, nextStopPoint).toFixed(1)} km straight-line`
      : null);
  }, [mapReady, buyerPoint?.lat, buyerPoint?.lng, riderPoint?.lat, riderPoint?.lng, sellerPoint?.lat, sellerPoint?.lng, enRouteToCustomer, nextStopPoint?.lat, nextStopPoint?.lng]);




  return (
    <div className="overflow-hidden rounded-2xl border border-slate-200 bg-slate-50">
      <div className="relative h-44 sm:h-56 bg-slate-100">
        {useOpenStreetMap ? (
          <iframe title="Delivery route map" className="absolute inset-0 h-full w-full border-0" loading="lazy" referrerPolicy="no-referrer"
            src={`https://www.openstreetmap.org/export/embed.html?bbox=${encodeURIComponent(bbox)}&layer=mapnik${riderPoint ? `&marker=${riderPoint.lat}%2C${riderPoint.lng}` : buyerPoint ? `&marker=${buyerPoint.lat}%2C${buyerPoint.lng}` : ""}`} />
        ) : (
          <>
            <div ref={mapRef} className="absolute inset-0" />
            {!mapReady && <div className="absolute inset-0 flex items-center justify-center bg-slate-100/95 text-sm font-semibold text-slate-600">Loading live map…</div>}
          </>
        )}
        <div className="absolute left-3 top-3 flex flex-wrap gap-2">
          {riderPoint && <span className="inline-flex items-center gap-1 rounded-lg bg-white/95 px-2.5 py-1.5 text-[10px] font-extrabold shadow">Delivery partner</span>}
          <span className="inline-flex items-center gap-1 rounded-lg bg-white/95 px-2.5 py-1.5 text-[10px] font-extrabold shadow"><MapPin className="h-3.5 w-3.5 text-emerald-700" /> Customer</span>
          {pickupAddress && <span className="inline-flex items-center gap-1 rounded-lg bg-white/95 px-2.5 py-1.5 text-[10px] font-extrabold shadow"><MapPin className="h-3.5 w-3.5 text-blue-700" /> Seller pickup</span>}
        </div>
      </div>
      <div className="border-t border-slate-200 bg-white px-3 py-2.5">
        <p className="flex items-center gap-1.5 text-xs font-extrabold text-slate-800"><Route className="h-4 w-4 text-emerald-700" /> {enRouteToCustomer ? 'Your order is heading to you' : 'Your delivery partner is heading to the store'}</p>
        <p className="mt-1 text-[11px] leading-relaxed text-slate-600">
          {riderPoint && routeDistance
            ? `Delivery partner is approximately ${routeDistance} from the next stop (straight-line estimate).`
            : riderPoint && nextStopPoint
              ? `Delivery partner is approximately ${distanceKm(riderPoint, nextStopPoint).toFixed(1)} km from the next stop (straight-line estimate).`
              : 'The delivery partner’s location will appear here when it becomes available.'}
        </p>
        <p className="mt-1 text-[10px] font-semibold text-slate-500" aria-live="polite">
          {tracking?.agentLocationUpdatedAt && Number.isFinite(new Date(tracking.agentLocationUpdatedAt).getTime())
            ? Date.now() - new Date(tracking.agentLocationUpdatedAt).getTime() <= 30000
              ? 'GPS location updated recently'
              : 'GPS signal may be delayed · waiting for a fresh location'
            : 'Waiting for the delivery partner’s first GPS update'}
        </p>
      </div>
    </div>
  );
};
