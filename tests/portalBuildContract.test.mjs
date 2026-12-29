import assert from 'node:assert/strict';
import fs from 'node:fs';
import test from 'node:test';
import { PORTALS } from '../scripts/portal-build-impact.mjs';

const read = (path) => fs.readFileSync(new URL(`../${path}`, import.meta.url), 'utf8');
const packageJson = JSON.parse(read('package.json'));
const viteConfig = read('vite.config.ts');
const ignoreScript = read('scripts/vercel-ignore-build.mjs');
const impactScript = read('scripts/portal-build-impact.mjs');

const portals = [
  { id: 'buyer', role: 'buyer', html: 'portal-buyer.html', entry: 'buyer.tsx', feature: 'src/features/buyer/', dashboard: 'BuyerPortal', output: 'dist/buyer', script: 'build:buyer' },
  { id: 'seller', role: 'seller', html: 'portal-seller.html', entry: 'seller.tsx', feature: 'src/features/seller/', dashboard: 'SellerDashboard', output: 'dist/seller', script: 'build:seller' },
  { id: 'delivery', role: 'delivery', html: 'portal-delivery.html', entry: 'delivery.tsx', feature: 'src/features/delivery/', dashboard: 'DeliveryDashboard', output: 'dist/delivery', script: 'build:delivery' },
  { id: 'daily-help', role: 'professional', html: 'portal-daily-help.html', entry: 'daily-help.tsx', feature: 'src/features/daily-help/', dashboard: 'DailyHelpProfessionalDashboard', output: 'dist/daily-help', script: 'build:daily-help', viteRole: 'professional' },
  { id: 'admin', role: 'admin', html: 'portal-admin.html', entry: 'admin.tsx', feature: 'src/features/admin/', dashboard: 'AdminDashboard', output: 'dist/admin', script: 'build:admin' },
];

test('each portal build command writes a standalone index.html in its configured output directory', () => {
  for (const portal of portals) {
    const viteRole = portal.viteRole || portal.id;
    assert.equal(
      packageJson.scripts[portal.script],
      `VITE_PORTAL=${viteRole} vite build --outDir ${portal.output} && cp ${portal.output}/${portal.html} ${portal.output}/index.html`,
      `${portal.id} build script and output contract drifted`,
    );
    assert.ok(viteConfig.includes(`${viteRole}: '${portal.html}'`), `${portal.id} HTML entry missing from Vite mapping`);
    assert.ok(read(portal.html).includes(`/src/entries/${portal.entry}`), `${portal.id} HTML points to the wrong entry module`);
    const entry = read(`src/entries/${portal.entry}`);
    assert.ok(entry.includes(`mountPortal('${portal.role}', ${portal.dashboard})`), `${portal.id} entry mounts the wrong role/dashboard`);
    assert.ok(impactScript.includes(`'${portal.feature}'`), `${portal.id} feature path is not classified as portal-owned`);
  }
});

test('all six Vercel ignore-build targets are supported by the repository script', () => {
  assert.deepEqual(PORTALS, portals.map((portal) => portal.id));
  assert.ok(ignoreScript.includes("[...PORTALS, 'site']"), 'ignore-build script must accept all portal targets plus site');
});

test('the combined Bazaar build remains the root Vite build', () => {
  assert.equal(packageJson.scripts.build, 'vite build');
});

test('Vercel sends API requests to the Render backend before the SPA fallback', () => {
  const config = JSON.parse(read('vercel.json'));
  assert.equal(config.rewrites[0].source, '/api/v1/:path*');
  assert.equal(config.rewrites[0].destination, 'https://kuraliupdates-bazaar.onrender.com/api/v1/:path*');
  assert.equal(config.rewrites[1].destination, '/index.html');
});

test('production browser API calls stay on the first-party origin', () => {
  const apiConfig = read('src/services/http/apiConfig.ts');
  assert.match(apiConfig, /const configuredApiBaseUrl = import\.meta\.env\.VITE_API_BASE_URL\?\.trim\(\)/);
  assert.match(apiConfig, /configuredApiBaseUrl \|\| '\/api\/v1'/);
  assert.ok(apiConfig.includes(String.raw`.replace(/\/+$/, '')`));
  assert.match(viteConfig, /'\/api\/v1':\s*\{/);
  assert.match(viteConfig, /VITE_DEV_API_PROXY_TARGET/);
});


test('cookie-session registration accepts browser responses without a JavaScript bearer token', () => {
  const operations = read('src/context/useAuthOperations.ts');
  assert.match(operations, /if \(!params\.serverUser\)/);
  assert.match(operations, /persistAuthSession\(updatedUser\)/);
  assert.match(operations, /refreshBuyerAddresses\('', updatedUser\.email\)/);
  assert.doesNotMatch(operations, /persistAuthToken|__COOKIE_SESSION__/);
});

test('secure API transport adds CSRF and pseudonymous device headers only to first-party API requests', () => {
  const secureFetch = read('src/services/http/secureApiFetch.ts');
  assert.match(secureFetch, /X-KU-CSRF/);
  assert.match(secureFetch, /X-KU-Device-ID/);
  assert.match(secureFetch, /credentials: 'same-origin'/);
  assert.match(secureFetch, /requestUrl\.pathname === apiPath/);
});


test('every standalone portal installs the first-party cookie, CSRF and device transport before mounting', () => {
  const mountPortal = read('src/app/mountPortal.tsx');
  assert.match(mountPortal, /installSecureApiFetch\(\)/);
  assert.match(mountPortal, /services\/http\/secureApiFetch/);
});

test('admin workspace is wrapped by the MFA enrollment and step-up gate', () => {
  const adminPortal = read('src/features/admin/AdminPortal.tsx');
  const gate = read('src/features/admin/AdminMfaGate.tsx');
  assert.match(adminPortal, /<AdminMfaGate>/);
  assert.match(gate, /\/admin\/mfa\/status/);
  assert.match(gate, /\/admin\/mfa\/confirm/);
  assert.match(gate, /\/admin\/mfa\/verify/);
});


test('browser session refresh uses a same-origin single-flight rotation before idle expiry', () => {
  const secureFetch = read('src/services/http/secureApiFetch.ts');
  const authController = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/AuthController.java');
  const authService = read('backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/AuthService.java');
  assert.match(secureFetch, /REFRESH_INTERVAL_MS = 15 \* 60 \* 1000/);
  assert.match(secureFetch, /refreshInFlight/);
  assert.match(secureFetch, /auth\/refresh/);
  assert.match(authController, /@PostMapping\("\/refresh"\)/);
  assert.match(authService, /rotateSessionToken\(/);
  assert.match(authService, /plusMinutes\(30\)/);
  assert.match(authService, /plusHours\(12\)/);
});


test('Vercel edge responses include baseline browser security headers and avoid caching HTML entry points', () => {
  const config = JSON.parse(read('vercel.json'));
  const globalHeaders = config.headers.find((entry) => entry.source === '/(.*)')?.headers || [];
  const headerMap = Object.fromEntries(globalHeaders.map(({ key, value }) => [key.toLowerCase(), value]));
  assert.equal(headerMap['x-content-type-options'], 'nosniff');
  assert.equal(headerMap['x-frame-options'], 'DENY');
  assert.equal(headerMap['referrer-policy'], 'strict-origin-when-cross-origin');
  assert.match(headerMap['strict-transport-security'], /max-age=31536000/);
  assert.ok(headerMap['content-security-policy-report-only']);
  assert.ok(headerMap['permissions-policy']);
  for (const source of ['/', '/index.html']) {
    const cacheHeaders = config.headers.find((entry) => entry.source === source)?.headers || [];
    assert.ok(cacheHeaders.some(({ key, value }) => key.toLowerCase() === 'cache-control' && /no-store/.test(value)));
  }
});
