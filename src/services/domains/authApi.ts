/** Authentication and cross-portal session API boundary. */
import { API_BASE_URL } from '../http/apiConfig';
import type { AddressResponse, SellerDocumentUploadResponse, UserResponse } from '../apiTypes';

const errorName = (error: unknown): string =>
  typeof error === 'object' && error !== null && 'name' in error ? String((error as { name?: unknown }).name ?? '') : '';
const errorMessage = (error: unknown, fallback: string): string =>
  error instanceof Error ? error.message : fallback;

export const authApi = {
  async getOnboardingStatus(token: string, role?: string): Promise<{ success: boolean; role?: string; status?: 'PENDING' | 'APPROVED' | 'REJECTED'; message?: string }> {
    try {
      const query = role ? `?role=${encodeURIComponent(role)}` : '';
      const res = await fetch(`${API_BASE_URL}/auth/onboarding-status${query}`, {
        cache: 'no-store',
        headers: { Accept: 'application/json' },
      });
      const data = await res.json().catch(() => ({ success: false }));
      if (!res.ok) return { success: false, message: data.message || 'Unable to load onboarding status' };
      // AdminSellerOperationsService activates riders with ACTIVE, unlike seller approval.
      if (role === 'DELIVERY' && data?.success === true && data.role === role && data.status === 'ACTIVE')
        return { ...data, status: 'APPROVED' };
      return data;
    } catch (err: unknown) {
      return { success: false, message: errorMessage(err, 'Unable to load onboarding status') };
    }
  },

  async getRegistrationOtpSettings(): Promise<{ success: boolean; emailOtpRequired: boolean; mobileOtpRequired: boolean; message?: string }> {
    try {
      const res = await fetch(`${API_BASE_URL}/registration/otp-settings`, { cache: 'no-store', headers: { Accept: 'application/json' } });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) return { success: false, emailOtpRequired: true, mobileOtpRequired: false, message: data.message || 'Unable to load registration verification settings' };
      return { success: true, emailOtpRequired: Boolean(data.emailOtpRequired), mobileOtpRequired: Boolean(data.mobileOtpRequired) };
    } catch {
      // Fail closed for registration: if settings cannot be read, preserve the historical email OTP requirement.
      return { success: false, emailOtpRequired: true, mobileOtpRequired: false, message: 'Unable to load registration verification settings' };
    }
  },

  async checkRegistration(email: string, phone: string, role: string): Promise<{ success: boolean; message: string; available?: boolean; existingAccount?: boolean }> {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/registration-check`, {
        method: 'POST',
        cache: 'no-store',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ email, phone, role }),
      });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) return { success: false, message: data.message || 'Unable to validate registration details' };
      return data;
    } catch {
      return { success: false, message: 'Authentication service is unavailable. Please try again.' };
    }
  },

  async sendOtp(identifier: string, type: 'EMAIL' | 'PHONE', mode: 'LOGIN' | 'REGISTER'): Promise<{ success: boolean; message: string; resendAfterSeconds?: number }> {
    const controller = new AbortController();
    const timeoutId = setTimeout(() => controller.abort(), 90000);
    try {
      // Render Free instances can sleep between requests. A cold start plus
      // Oracle connection acquisition can exceed the old 30s client deadline.
      // Keep the request alive long enough for the service to wake without
      // retrying automatically (a timed-out send may still deliver the OTP).
      const res = await fetch(`${API_BASE_URL}/auth/send-otp`, {
        method: 'POST',
        cache: 'no-store',
        signal: controller.signal,
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ identifier, type, mode }),
      });
      const data = await res.json().catch(() => ({ success: false, message: '' }));
      if (!res.ok) {
        if (mode === 'LOGIN' && res.status === 404) {
          return { success: false, message: 'No registered account was found. Please register first.' };
        }
        return { success: false, message: data.message || 'Unable to send verification code' };
      }
      return data;
    } catch (err: unknown) {
      return {
        success: false,
        message: errorName(err) === 'AbortError'
          ? 'The authentication service is taking longer than expected to wake up. Check your email or SMS before requesting another code.'
          : 'Authentication service is unavailable',
      };
    } finally {
      clearTimeout(timeoutId);
    }
  },

  async verifyOtp(payload: {
    identifier?: string;
    otp?: string;
    type?: 'EMAIL' | 'PHONE';
    mode: 'LOGIN' | 'REGISTER';
    name?: string;
    role?: string;
    locality?: string;
    address?: string;
    addressLine1?: string;
    landmark?: string;
    formattedAddress?: string;
    placeId?: string;
    latitude?: number;
    longitude?: number;
    storeName?: string;
    category?: string;
    vehicleType?: string;
    vehicleNumber?: string;
    licenseNumber?: string;
    email?: string;
    phone?: string;
    emailOtp?: string;
    phoneOtp?: string;
    leadId?: string;
    businessType?: string; registeredBusinessName?: string; shopNumber?: string; wardNumber?: string;
    streetLocality?: string; pinCode?: string; gstNumber?: string; fssaiNumber?: string;
    fssaiLicenseType?: string; fssaiExpiryDate?: string; openingTime?: string; closingTime?: string;
    weeklyClosedDay?: string; preparationMinutes?: number; agreementAccepted?: boolean; agreementVersion?: string;
  }): Promise<{ success: boolean; token?: string; user?: UserResponse; message: string }> {
    const controller = new AbortController();
    // Verification consumes the OTP and creates a session in one request. Avoid
    // abandoning the response while the backend wakes up or completes DB work.
    const timeoutId = setTimeout(() => controller.abort(), 90000);
    try {
      const res = await fetch(`${API_BASE_URL}/auth/verify-otp`, {
        method: 'POST',
        cache: 'no-store',
        signal: controller.signal,
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify(payload),
      });
      const data = await res.json().catch(() => ({ success: false, message: 'Invalid authentication response' }));
      if (!res.ok) return { success: false, message: data.message || 'OTP verification failed' };
      return data;
    } catch (err: unknown) {
      return {
        success: false,
        message: errorName(err) === 'AbortError'
          ? 'Verification is taking longer than expected. Wait briefly and check whether you are signed in before requesting another code.'
          : 'Authentication service is unavailable',
      };
    } finally {
      clearTimeout(timeoutId);
    }
  },

  async uploadSellerDocument(token: string, documentType: string, file: File): Promise<SellerDocumentUploadResponse | { success: false; message: string }> {
    try {
      const body = new FormData();
      body.append('documentType', documentType);
      body.append('file', file);
      const res = await fetch(`${API_BASE_URL}/sellers/me/documents`, {
        method: 'POST',
        cache: 'no-store',
        headers: { Accept: 'application/json' },
        body,
      });
      const data = await res.json().catch(() => ({}));
      return res.ok ? data : { success: false, message: data.message || 'Unable to upload seller document' };
    } catch {
      return { success: false, message: 'Document upload service is unavailable' };
    }
  },

  async getMe(token: string): Promise<{ authenticated: boolean; success?: boolean; user?: UserResponse; addresses?: AddressResponse[] }> {
    const controller = new AbortController();
    const timeoutId = setTimeout(() => controller.abort(), 30000);
    try {
      // Never put credentials in a URL: query strings can be retained in proxy,
      // access and analytics logs. The explicit Authorization header is the
      // sole credential transport in the current (pre-cookie-migration) client.
      const res = await fetch(`${API_BASE_URL}/auth/me`, {
        signal: controller.signal,
        cache: 'no-store',
        headers: { Accept: 'application/json' },
      });
      if (res.ok) {
        return await res.json();
      }
    } catch (err: unknown) {
      console.warn('Backend getMe check:', errorMessage(err, 'request failed'));
    } finally {
      clearTimeout(timeoutId);
    }
    return { authenticated: false };
  },

  async logout(token: string): Promise<{ success: boolean; message: string }> {
    try {
      await fetch(`${API_BASE_URL}/auth/logout`, {
        method: 'POST',
        cache: 'no-store',
        headers: {
          'Content-Type': 'application/json',
          },
        body: JSON.stringify({}),
      });
    } catch (err) {
      // ignore network errors on logout
    }
    return { success: true, message: 'Logged out successfully' };
  },

  async createPortalHandoff(token: string, role: string): Promise<{ code: string; role: string } | null> {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/portal-handoff`, {
        method: 'POST',
        cache: 'no-store',
        headers: { Accept: 'application/json', 'Content-Type': 'application/json', },
        body: JSON.stringify({ role: role.toUpperCase() }),
      });
      if (!res.ok) return null;
      const data = await res.json();
      return data.success && data.code && data.role ? { code: data.code, role: data.role } : null;
    } catch (err) {
      console.warn('Backend createPortalHandoff failed:', err);
      return null;
    }
  },

  async redeemPortalHandoff(code: string): Promise<{ success: boolean; token?: string; user?: UserResponse; roles?: string[]; role?: string } | null> {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/portal-handoff/redeem`, {
        method: 'POST',
        cache: 'no-store',
        headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
        body: JSON.stringify({ code }),
      });
      if (!res.ok) return null;
      return await res.json();
    } catch (err) {
      console.warn('Backend redeemPortalHandoff failed:', err);
      return null;
    }
  },

  async getRegisteredRoles(token: string): Promise<string[]> {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/me/roles`, {
        cache: 'no-store',
        headers: { Accept: 'application/json', },
      });
      if (!res.ok) return ['BUYER'];
      const data = await res.json();
      return data.success && Array.isArray(data.roles) ? data.roles : ['BUYER'];
    } catch (err) {
      console.warn('Backend getRegisteredRoles failed:', err);
      return ['BUYER'];
    }
  },
};
