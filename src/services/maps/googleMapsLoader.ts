/**
 * One browser-wide Google Maps JS loader shared by location and live-tracking maps.
 * Places is loaded once so components never inject competing script tags.
 */
declare global {
  interface Window {
    google?: any;
    __kuraliMapsPromise?: Promise<void>;
  }
}

export function loadKuraliGoogleMaps(apiKey: string): Promise<void> {
  if (window.google?.maps?.places) return Promise.resolve();
  if (window.__kuraliMapsPromise) return window.__kuraliMapsPromise;
  window.__kuraliMapsPromise = new Promise<void>((resolve, reject) => {
    const existing = document.querySelector<HTMLScriptElement>('script[data-kurali-google-maps]');
    if (existing) {
      const timeout = window.setTimeout(() => reject(new Error('Google Maps initialization timed out')), 12000);
      const done = () => { window.clearTimeout(timeout); resolve(); };
      existing.addEventListener('load', done, { once: true });
      existing.addEventListener('error', () => { window.clearTimeout(timeout); reject(new Error('Google Maps script failed')); }, { once: true });
      if (window.google?.maps?.places) done();
      return;
    }
    const script = document.createElement('script');
    script.dataset.kuraliGoogleMaps = 'true';
    script.src = `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(apiKey)}&libraries=places`;
    script.async = true;
    script.defer = true;
    const timeout = window.setTimeout(() => reject(new Error('Google Maps initialization timed out')), 12000);
    script.onload = () => {
      window.clearTimeout(timeout);
      window.google?.maps ? resolve() : reject(new Error('Google Maps did not initialize'));
    };
    script.onerror = () => { window.clearTimeout(timeout); reject(new Error('Google Maps script failed to load')); };
    document.head.appendChild(script);
  }).catch(error => {
    window.__kuraliMapsPromise = undefined;
    throw error;
  });
  return window.__kuraliMapsPromise;
}
