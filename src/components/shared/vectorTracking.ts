import maplibregl from 'maplibre-gl/dist/maplibre-gl-csp.js';
import workerUrl from 'maplibre-gl/dist/maplibre-gl-csp-worker.js?url';
import 'maplibre-gl/dist/maplibre-gl.css';
import type { Marker } from 'maplibre-gl';
import type { Locations } from './LiveOrderMap';

maplibregl.setWorkerUrl(workerUrl);

export function vectorTracking(container: HTMLElement, ready: () => void, failed: () => void) {
  const map = new maplibregl.Map({
    container, style: 'https://tiles.openfreemap.org/styles/liberty',
    center: [0, 0], zoom: 0, fadeDuration: 0, maxPitch: 0,
    dragRotate: false, cooperativeGestures: true, attributionControl: {
      compact:true,
      customAttribution:'<a href="https://openfreemap.org/">OpenFreeMap</a> · <a href="https://www.openstreetmap.org/copyright">© OpenStreetMap contributors</a>',
    },
    transformRequest(url: string) {
      if (new URL(url).origin !== 'https://tiles.openfreemap.org') throw new Error('Unsupported map resource');
      return {url, credentials:'same-origin', referrerPolicy:'no-referrer'};
    },
  });
  const markers = new Map<string, Marker>();
  let visible = '';
  map.once('load', ready);
  map.on('error', failed);
  map.on('webglcontextlost', failed);
  map.addControl(new maplibregl.NavigationControl({showCompass:false}));
  const resize = new ResizeObserver(() => map.resize());
  resize.observe(container);
  return {
    update(points: Locations) {
      const bounds = new maplibregl.LngLatBounds();
      for (const [name, point] of Object.entries(points)) {
        let marker = markers.get(name);
        if (!point) {
          marker?.remove();
          markers.delete(name);
          continue;
        }
        if (!marker) {
          const el = document.createElement('span');
          el.className = 'grid h-8 w-8 place-items-center rounded-full border-2 border-white text-sm font-black text-white shadow';
          el.style.backgroundColor = name === 'Rider' ? '#4338ca' : name === 'Seller' ? '#075985' : '#047857';
          el.textContent = name[0];
          el.title = name;
          el.setAttribute('role','img');
          el.setAttribute('aria-label',name);
          marker = new maplibregl.Marker({element:el}).setLngLat(point).addTo(map);
          markers.set(name,marker);
        } else marker.setLngLat(point);
        bounds.extend(point);
      }
      // Preserve user pan and zoom between samples.
      const next = [...markers.keys()].join();
      if (next && visible !== next) map.fitBounds(bounds, {padding:60,maxZoom:16,duration:0});
      visible = next;
    },
    remove() {
      resize.disconnect();
      markers.forEach(marker=>marker.remove());
      map.remove();
    },
  };
}
