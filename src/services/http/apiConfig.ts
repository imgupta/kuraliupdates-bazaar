/** Shared API configuration for every first-party portal.
 *
 * VITE_API_BASE_URL can point the browser directly at the verified API custom
 * domain. Until that domain is configured and verified, the default remains
 * same-origin /api/v1 and the existing Vercel rewrite continues to work.
 *
 * Examples:
 *   unset                         -> /api/v1
 *   https://api.kuraliupdates.com/api/v1 -> https://api.kuraliupdates.com/api/v1
 */
const configuredApiBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim();

export const API_BASE_URL = (configuredApiBaseUrl || '/api/v1').replace(/\\/+$/, '');

export const adminAuthHeaders = (): Record<string, string> => {
  let token: string | null = null;
  try { token = localStorage.getItem('kurali_auth_token'); } catch { /* storage may be blocked */ }
  return { Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) };
};
