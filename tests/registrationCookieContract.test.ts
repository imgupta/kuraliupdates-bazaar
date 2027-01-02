import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

describe('cookie-backed registration contract', () => {
  for (const file of ['BuyerRegistrationPage.tsx', 'SellerRegistrationWizard.tsx']) {
    const source = readFileSync(new URL('../src/components/Auth/' + file, import.meta.url), 'utf8');
    it(file + ' accepts a successful cookie-backed verification without a JSON token', () => {
      assert.ok(!source.includes('!response.token'));
      assert.match(source, /response\.token\s*\|\|\s*['"]__COOKIE_SESSION__['"]/);
      assert.match(source, /!response\.success\s*\|\|\s*!response\.user/);
    });
  }

  it('passes returned credentials directly to the first upload before state rerenders', () => {
    const source = readFileSync(new URL('../src/components/Auth/SellerRegistrationWizard.tsx', import.meta.url), 'utf8');
    assert.ok(source.includes('await uploadDocuments(shared.applicationId, shared.sellerAccessToken)'));
  });

  it('uses the cookie session for seller onboarding status during resume login', () => {
    const source = readFileSync(new URL('../src/components/Auth/SellerRegistrationWizard.tsx', import.meta.url), 'utf8');
    assert.ok(source.includes("const sessionToken = response.token || '__COOKIE_SESSION__'"));
    assert.ok(source.includes("getOnboardingStatus(sessionToken, 'SELLER')"));
    assert.ok(source.includes('token: sessionToken, serverUser: response.user'));
  });
});
