import { describe, expect, it } from 'vitest';
import { readFileSync } from 'node:fs';

describe('cookie-backed registration contract', () => {
  for (const file of ['BuyerRegistrationPage.tsx', 'SellerRegistrationWizard.tsx']) {
    const source = readFileSync(new URL('../src/components/Auth/' + file, import.meta.url), 'utf8');
    it(file + ' accepts a successful cookie-backed verification without a JSON token', () => {
      expect(source).not.toContain('!response.token');
      expect(source).toMatch(/response\.token\s*\|\|\s*['"]__COOKIE_SESSION__['"]/);
      expect(source).toMatch(/!response\.success\s*\|\|\s*!response\.user/);
    });
  }

  it('uses the cookie session for seller onboarding status during resume login', () => {
    const source = readFileSync(new URL('../src/components/Auth/SellerRegistrationWizard.tsx', import.meta.url), 'utf8');
    expect(source).toContain("const sessionToken = response.token || '__COOKIE_SESSION__'");
    expect(source).toContain("getOnboardingStatus(sessionToken, 'SELLER')");
    expect(source).toContain('token: sessionToken, serverUser: response.user');
  });
});
