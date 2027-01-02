import React, { useEffect, useRef, useState } from 'react';
import type { DeliveryOrderTrackingResponse } from '../../services/apiTypes';
import { trackingApi } from '../../services/domains/trackingApi';
import { loadKuraliGoogleMaps } from '../../services/maps/googleMapsLoader';

interface LiveOrderMapProps {
  orderId: string;
  fallbackBuyer?: { latitude?: number; longitude?: number };
  sellerAddress?: string;
  destinationAddress?: string;
  orderStatus?: string;
  trackingSnapshot?: DeliveryOrderTrackingResponse | null;
}

declare global {
  interface Window {
    google?: any;
    gm_authFailure?: () => void;
  }
}

type Point = { lat: number; lng: number };
export type Locations = Record<"Seller"|"Rider"|"Customer", Point | null>;

const toPoint = (latitude: unknown, longitude: unknown): Point | null => {
  if (typeof latitude !== "number" || typeof longitude !== "number") return null;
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

type Renderer = { update(points: Locations): void; remove(): void };
const googleKey = import.meta.env.VITE_GOOGLE_MAPS_API_KEY?.trim();

function googleTracking(container: HTMLElement, ready: () => void, failed: () => void): Renderer {
  const maps = window.google.maps;
  const map = new maps.Map(container, {zoom:14,mapTypeControl:false,streetViewControl:false});
  const markers = new Map<string, any>();
  const previous = window.gm_authFailure;
  const failure = () => { previous?.(); failed(); };
  window.gm_authFailure = failure;
  maps.event.addListenerOnce(map,'idle',ready);
  let visible = '';
  return {
    update(points) {
      const bounds = new maps.LatLngBounds();
      for (const [name,point] of Object.entries(points)) {
        const marker = markers.get(name);
        if (!point) {
          marker?.setMap(null);
          markers.delete(name);
        } else {
          bounds.extend(point);
          if (marker) marker.setPosition(point);
          else markers.set(name,new maps.Marker({map,position:point,label:name[0],title:name}));
        }
      }
      const next = [...markers.keys()].join();
      if (next && next !== visible) {
        if (markers.size === 1) map.setCenter(bounds.getCenter());
        else map.fitBounds(bounds,40);
      }
      visible = next;
    },
    remove() {
      if (window.gm_authFailure === failure) window.gm_authFailure = previous;
      markers.forEach(marker=>marker.setMap(null));
      maps.event.clearInstanceListeners(map);
      container.replaceChildren();
    },
  };
}

function TrackingSurface({points}: {points: Locations}) {
  const container = useRef<HTMLDivElement>(null);
  const [renderer,setRenderer] = useState<Renderer | null>(null);
  const [provider,setProvider] = useState<'vector'|'google'>('vector');
  const [state,setState] = useState<'loading'|'ready'|'failed'>('loading');
  useEffect(() => {
    let current = true;
    let instance: Renderer | undefined;
    const failed = () => { if (current) setState('failed'); };
    const timeout = window.setTimeout(failed,12000);
    const ready = () => {
      clearTimeout(timeout);
      if (current) setState('ready');
    };
    const init = async () => {
      if (provider === 'vector') {
        const gl = document.createElement('canvas').getContext('webgl2');
        if (!gl) return failed();
        gl.getExtension('WEBGL_lose_context')?.loseContext();
        const {vectorTracking} = await import('./vectorTracking');
        if (current && container.current) instance = vectorTracking(container.current,ready,failed);
      } else {
        await loadKuraliGoogleMaps(googleKey);
        if (current && container.current) instance = googleTracking(container.current,ready,failed);
      }
      if (current && instance) setRenderer(instance);
    };
    if (state !== 'failed') void init().catch(failed);
    return () => {
      current = false;
      clearTimeout(timeout);
      instance?.remove();
    };
  },[provider,state === 'failed']);
  useEffect(()=>{
    if (renderer && state !== 'failed') {
      try { renderer.update(points); } catch { setState('failed'); }
    }
  },[renderer,points,state]);
  if (state === 'failed') return <div className="px-3 py-2 text-sm">
    <p role="status">Map unavailable. Tracking details are below.</p>
    <button type="button" className="ku-ui-focus min-h-11 font-bold text-indigo-800" onClick={()=>{
      setRenderer(null);
      setState('loading');
      if (provider==='vector' && googleKey) setProvider('google');
      else setProvider('vector');
    }}>{provider==='vector' && googleKey ? 'Use Google Maps' : 'Retry map'}</button>
  </div>;
  return <div className="relative h-60 sm:h-72">
    <div className="absolute inset-0"><div ref={container} className="h-full w-full" aria-label="Delivery map" role="region"/></div>
    {state==='loading' && <p role="status" className="absolute left-3 top-3 rounded bg-white p-2 text-sm">Loading delivery map…</p>}
  </div>;
}

function GpsAge({stamp}: {stamp?:string|null}) {
  const [now,setNow] = useState(Date.now);
  const [seen] = useState(Date.now);
  useEffect(()=>{
    const timer = window.setInterval(()=>setNow(Date.now()), 5000);
    return ()=>window.clearInterval(timer);
  },[]);
  // Legacy LocalDateTime has no UTC offset. Never infer freshness from the device timezone.
  const dated = stamp && Number.isFinite(Date.parse(stamp));
  const exact = dated && /(?:Z|[+-]\d\d:\d\d)$/i.test(stamp!);
  const age = Math.floor((now - (exact ? Date.parse(stamp!) : seen))/1000);
  if (!dated || age < 0) return <>GPS update time unavailable</>;
  return <>{exact ? 'GPS updated '+age+'s ago' : 'GPS time zone unavailable · unchanged for '+age+'s'}
    {age>30 && ' · GPS signal may be delayed'}</>;
}

export const LiveOrderMap: React.FC<LiveOrderMapProps> = props =>
  <OrderMap key={props.orderId} {...props}/>;

function OrderMap({orderId, fallbackBuyer, orderStatus, trackingSnapshot}:LiveOrderMapProps) {
  const [sample,setSample] = useState<DeliveryOrderTrackingResponse|null>(null);
  useEffect(()=>{
    if (trackingSnapshot !== undefined) return;
    let current = true;
    let timer:number;
    const refresh = async () => {
      const result = await trackingApi.getLiveTracking(orderId);
      if (!current) return;
      setSample(result);
      timer = window.setTimeout(refresh,10000);
    };
    void refresh();
    return ()=>{ current=false; clearTimeout(timer); };
  },[orderId,trackingSnapshot]);
  const data = trackingSnapshot === undefined ? sample : trackingSnapshot;
  const tracking = data?.orderId === orderId && data.success === true ? data : null;
  const status = String(tracking?.status || orderStatus || '').toUpperCase();
  const delivering = ['PICKED_UP','OUT_FOR_DELIVERY'].includes(status);
  const points: Locations = {
    Seller: toPoint(tracking?.sellerLatitude,tracking?.sellerLongitude),
    Rider: delivering || status==='ASSIGNED_TO_DELIVERY' ? toPoint(tracking?.agentLatitude,tracking?.agentLongitude) : null,
    Customer: toPoint(tracking?.buyerLatitude,tracking?.buyerLongitude) || toPoint(fallbackBuyer?.latitude,fallbackBuyer?.longitude),
  };
  const next = delivering ? points.Customer : points.Seller;
  return <section aria-label="Delivery locations" className="overflow-hidden rounded-2xl border border-slate-200 bg-slate-50">
    {Object.values(points).some(Boolean) && <TrackingSurface points={points}/>}
    <div className="space-y-1 bg-white p-3 text-xs text-slate-700">
      <p className="flex flex-wrap gap-3 font-bold">{Object.entries(points).map(([name,point])=>
        point && <span key={name}>{name[0]} · {name}</span>)}</p>
      {points.Rider && next && <p>Last rider position · {distanceKm(points.Rider,next).toFixed(1)} km to {delivering?'customer':'seller'} (straight-line estimate)</p>}
      <p role="status">{points.Rider ? <GpsAge key={tracking?.agentLocationUpdatedAt} stamp={tracking?.agentLocationUpdatedAt}/> :
        'Waiting for the delivery partner’s first GPS update'}</p>
    </div>
  </section>;
}
