import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const read = (path: string) => readFileSync(new URL(path, import.meta.url), 'utf8');

test('root composition lazy-loads role portals only through their public entry points', () => {
  const app = read('../src/App.tsx');
  const roleEntryPoints = [
    './features/buyer',
    './features/seller',
    './features/delivery',
    './features/daily-help',
    './features/admin',
  ];

  for (const entryPoint of roleEntryPoints) {
    assert.ok(app.includes(`import('${entryPoint}')`), `App must lazy-load ${entryPoint}`);
  }

  assert.match(app, /lazy\(\(\) => import\(/, 'role dashboards must be loaded through React.lazy');
  assert.match(app, /<Suspense fallback=/, 'lazy dashboards must have a loading fallback');
  assert.doesNotMatch(app, /from ['"]\.\/features\/(buyer|seller|delivery|daily-help|admin)\/[^'"]+['"]/);
});

test('each role portal publishes its dashboard from a stable module entry point', () => {
  const contracts = [
    ['../src/features/buyer/index.ts', /export \{ BuyerPortal \} from ['"]\.\/BuyerPortal['"]/],
    ['../src/features/seller/index.ts', /export \{ SellerDashboard \} from ['"]\.\/SellerPortal['"]/],
    ['../src/features/delivery/index.ts', /export \{ DeliveryDashboard \} from ['"]\.\/DeliveryPortal['"]/],
    ['../src/features/daily-help/index.ts', /export \{ DailyHelpProfessionalDashboard \} from ['"]\.\/DailyHelpPortal['"]/],
    ['../src/features/admin/index.ts', /export \{ AdminDashboard \} from ['"]\.\/AdminPortal['"]/],
  ] as const;

  for (const [path, contract] of contracts) {
    assert.match(read(path), contract, `${path} must publish its dashboard`);
  }

  assert.match(
    read('../src/features/buyer/index.ts'),
    /export type \{ BuyerPortalProps \} from ['"]\.\/BuyerPortal['"]/
  );
});

test('AuthPageV2 keeps seller registration in the dedicated wizard', () => {
  const auth = read('../src/components/Auth/AuthPageV2.tsx');
  const contentStart = auth.indexOf('const AuthPageV2Content');
  const contentEnd = auth.indexOf('const RoleRegistrationCard', contentStart);
  const content = auth.slice(contentStart, contentEnd);

  assert.ok(contentStart >= 0 && contentEnd > contentStart);
  assert.doesNotMatch(content, /registrationRole\s*===\s*['"]seller['"]/);
  assert.doesNotMatch(content, /storeNameRef|shopFrontPhotoRef|gstNumberRef|fssaiCertificateRef|uploadSellerDocument/);
  assert.match(auth, /if \(props\.registrationRole === 'seller'\) return <SellerRegistrationWizard \/>;/);
});

test('delivery and Daily Help registration honor admin-configured email and mobile OTP channels', () => {
  const auth = read('../src/components/Auth/AuthPageV2.tsx');
  const contentStart = auth.indexOf('const AuthPageV2Content');
  const contentEnd = auth.indexOf('const RoleRegistrationCard', contentStart);
  const content = auth.slice(contentStart, contentEnd);

  assert.match(content, /registrationRole === 'delivery' \|\| registrationRole === 'professional'/);
  assert.match(content, /authApi\.getRegistrationOtpSettings\(\)/);
  assert.match(content, /if \(settings\.emailOtpRequired\)/);
  assert.match(content, /authApi\.sendOtp\(email, 'EMAIL', 'REGISTER'\)/);
  assert.match(content, /if \(settings\.mobileOtpRequired\)/);
  assert.match(content, /authApi\.sendOtp\(phone, 'PHONE', 'REGISTER'\)/);
  assert.match(content, /Email verification code/);
  assert.match(content, /Mobile verification code/);
  assert.match(content, /emailOtp: emailOtpRequired \? emailCode : ''/);
  assert.match(content, /phoneOtp: mobileOtpRequired \? phoneCode : ''/);
  assert.match(content, /mode: 'REGISTER'/);
});

test('backend applies the same global email/mobile registration OTP policy to non-seller roles', () => {
  const service = read('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/AuthService.java');
  const policyStart = service.indexOf('// Registration OTP policy is global');
  const policyEnd = service.indexOf('if (existingUser != null)', policyStart);
  const policy = service.slice(policyStart, policyEnd);

  assert.ok(policyStart >= 0 && policyEnd > policyStart);
  assert.match(policy, /if \(!"SELLER"\.equals\(role\)\)/);
  assert.match(policy, /registrationOtpConfig\.get\(\)/);
  assert.match(policy, /if \(emailRequired\) otpService\.verify\(email, "EMAIL", req\.emailOtp\(\)\)/);
  assert.match(policy, /if \(mobileRequired\) otpService\.verify\(phone, "PHONE", req\.phoneOtp\(\)\)/);
  assert.match(policy, /if \(!emailRequired && !mobileRequired\)/);
});

test('admin portal delegates refresh, seller document review and configuration lifecycles to focused hooks', () => {
  const portal = read('../src/features/admin/AdminPortal.tsx');
  const refreshHook = read('../src/features/admin/useAdminDashboardRefresh.ts');
  const documentHook = read('../src/features/admin/useSellerDocumentReview.ts');
  const configurationHook = read('../src/features/admin/useAdminConfiguration.ts');

  assert.match(portal, /useAdminDashboardRefresh\(/);
  assert.match(portal, /useSellerDocumentReview\(showToast\)/);
  assert.match(portal, /useAdminConfiguration\(activeAdminTab, isRootAdmin, showToast\)/);
  assert.match(refreshHook, /setInterval\(\(\) => void refreshAdminData\(\), 45000\)/);
  assert.match(documentHook, /verifySellerDocument/);
  assert.match(configurationHook, /updateDeliveryConfiguration/);
  assert.match(configurationHook, /updateSellerServiceArea/);
});

test('editing login details after OTP request resets stale loading and preserves the contact value', () => {
  const auth = read('../src/components/Auth/AuthPageV2.tsx');
  const contentStart = auth.indexOf('const AuthPageV2Content');
  const contentEnd = auth.indexOf('const RoleRegistrationCard', contentStart);
  const content = auth.slice(contentStart, contentEnd);

  assert.match(content, /const \[emailValue, setEmailValue\] = useState\(''\)/);
  assert.match(content, /const \[phoneValue, setPhoneValue\] = useState\(''\)/);
  assert.match(content, /value=\{emailValue\} onChange=\{e => setEmailValue\(e\.target\.value\)\}/);
  assert.match(content, /value=\{phoneValue\} onChange=/);
  assert.match(content, /setLoading\(false\); setStep\('form'\); setOtp\(''\); setEmailOtp\(''\); setPhoneOtp\(''\); setPendingIdentifier\(''\); setError\(''\)/);
});
