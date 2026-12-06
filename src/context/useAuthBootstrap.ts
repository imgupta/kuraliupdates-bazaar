import { useEffect, type Dispatch, type SetStateAction } from 'react';
import type { UserRole } from '../types';
import { authApi } from '../services/domains/authApi';
import { toSavedAddress, type SavedAddress } from '../entities/address';
import { mapServerUser, type UserProfile } from '../entities/userProfile';
import {
  clearStoredAuthState,
  hasStoredAuthSession,
  persistAuthSession,
  persistAuthToken,
  readAuthToken,
} from '../auth/authSessionStorage';

type AuthBootstrapOptions = {
  backendUrl: string;
  syncWithBackend: () => Promise<void>;
  user: UserProfile;
  setUser: Dispatch<SetStateAction<UserProfile>>;
  role: UserRole;
  setRoleState: Dispatch<SetStateAction<UserRole>>;
  authInitializing: boolean;
  setAuthInitializing: Dispatch<SetStateAction<boolean>>;
  setRegisteredRoles: Dispatch<SetStateAction<UserRole[]>>;
};

export const useAuthBootstrap = ({
  backendUrl,
  syncWithBackend,
  user,
  setUser,
  role,
  setRoleState,
  authInitializing,
  setAuthInitializing,
  setRegisteredRoles,
}: AuthBootstrapOptions): void => {
  useEffect(() => {
    syncWithBackend();
    const interval = setInterval(syncWithBackend, 45000);
    const url = new URL(window.location.href);
    const hasPortalHandoff = url.searchParams.has('sso_code')
      || new URLSearchParams(url.hash.slice(1)).has('sso_code');

    // A one-time portal handoff is validated by the dedicated exchange below.
    // Do not race it against restoration of an older browser token.
    if (!hasPortalHandoff) {
      const savedToken = readAuthToken();
      if (!savedToken) {
        // A cached profile without a server-issued token must never unlock a portal.
        if (hasStoredAuthSession()) {
          clearStoredAuthState();
          setUser({
            email: '', name: '', avatarUrl: '', phone: '',
            locality: 'Main Bazaar & Clock Tower', role: 'buyer',
            isSignedIn: false, phoneVerified: false, emailVerified: false,
          });
          setRoleState('buyer');
          setRegisteredRoles(['buyer']);
        }
        setAuthInitializing(false);
      } else {
        authApi.getMe(savedToken).then(res => {
          if (!res.authenticated || !res.user) {
            throw new Error('Stored authentication token is no longer valid');
          }
          // Successful validation upgraded legacy bearer sessions to HttpOnly cookies.
          persistAuthToken('__COOKIE_SESSION__');
          const u = res.user;
          const effectiveRole: UserRole = (u.role?.toLowerCase() as UserRole) || 'buyer';
          const hadStoredSession = hasStoredAuthSession();
          setUser(prev => ({
            ...prev,
            email: u.email,
            name: u.name,
            phone: u.phone,
            locality: u.locality || prev.locality,
            address: u.address || prev.address,
            savedAddresses: (() => {
              const fromServer = Array.isArray(res.addresses)
                ? res.addresses.map(toSavedAddress).filter((address: SavedAddress) => Boolean(address.id))
                : [];
              return fromServer.length > 0 ? fromServer : (prev.savedAddresses || []);
            })(),
            addressLine1: u.addressLine1 || prev.addressLine1,
            landmark: u.landmark || prev.landmark,
            formattedAddress: u.formattedAddress || prev.formattedAddress,
            placeId: u.placeId || prev.placeId,
            latitude: u.latitude ?? prev.latitude,
            longitude: u.longitude ?? prev.longitude,
            role: prev.isSignedIn ? prev.role : effectiveRole,
            isSignedIn: true,
            phoneVerified: true,
            emailVerified: Boolean(u.email),
            isAdmin: Number(u.isAdmin) === 1 || effectiveRole === 'admin',
          }));
          if (!hadStoredSession) setRoleState(effectiveRole);
        }).catch(() => {
          // Fail closed on invalid, revoked, or unverifiable sessions. The user
          // must authenticate again rather than retaining a locally cached identity.
          clearStoredAuthState();
          setUser({
            email: '', name: '', avatarUrl: '', phone: '',
            locality: 'Main Bazaar & Clock Tower', role: 'buyer',
            isSignedIn: false, phoneVerified: false, emailVerified: false,
          });
          setRoleState('buyer');
          setRegisteredRoles(['buyer']);
        }).finally(() => {
          setAuthInitializing(false);
        });
      }
    }

    return () => clearInterval(interval);
  }, [backendUrl]);

  useEffect(() => {
    const url = new URL(window.location.href);
    const code = url.searchParams.get('sso_code') || new URLSearchParams(url.hash.slice(1)).get('sso_code');
    if (!code) {
      setAuthInitializing(false);
      return;
    }

    // Remove the one-time code from browser history before exchanging it.
    url.searchParams.delete('sso_code');
    url.hash = '';
    window.history.replaceState({}, '', `${url.pathname}${url.search}`);

    let cancelled = false;
    authApi.redeemPortalHandoff(code).then(result => {
      if (cancelled) return;
      if (!result?.success || !result.user || !result.role) {
        clearStoredAuthState();
        setUser({
          email: '', name: '', avatarUrl: '', phone: '',
          locality: 'Main Bazaar & Clock Tower', role: 'buyer',
          isSignedIn: false, phoneVerified: false, emailVerified: false,
        });
        setRoleState('buyer');
        setRegisteredRoles(['buyer']);
        setAuthInitializing(false);
        return;
      }

      const roles = (result.roles || []).map((r: string) => r.toLowerCase() as UserRole)
        .filter((r: UserRole) => ['buyer', 'seller', 'delivery', 'professional', 'admin'].includes(r));
      const targetRole = result.role.toLowerCase() as UserRole;
      if (!roles.includes(targetRole)) {
        clearStoredAuthState();
        setUser({
          email: '', name: '', avatarUrl: '', phone: '',
          locality: 'Main Bazaar & Clock Tower', role: 'buyer',
          isSignedIn: false, phoneVerified: false, emailVerified: false,
        });
        setRoleState('buyer');
        setRegisteredRoles(['buyer']);
        setAuthInitializing(false);
        return;
      }

      const previous = user;
      const profile: UserProfile = {
        ...previous,
        ...mapServerUser(result.user, previous),
        email: result.user.email || previous.email,
        name: result.user.name || previous.name,
        phone: result.user.phone || previous.phone,
        role: targetRole,
        isSignedIn: true,
        isAdmin: roles.includes('admin'),
        registeredRoles: roles,
      };
      persistAuthToken(result.token || '__COOKIE_SESSION__');
      persistAuthSession(profile);
      setUser(profile);
      setRoleState(targetRole);
      setRegisteredRoles(Array.from(new Set(['buyer', ...roles])));
      setAuthInitializing(false);
    }).catch(() => {
      if (!cancelled) {
        clearStoredAuthState();
        setUser({
          email: '', name: '', avatarUrl: '', phone: '',
          locality: 'Main Bazaar & Clock Tower', role: 'buyer',
          isSignedIn: false, phoneVerified: false, emailVerified: false,
        });
        setRoleState('buyer');
        setRegisteredRoles(['buyer']);
        setAuthInitializing(false);
      }
    });

    return () => { cancelled = true; };
  // This bootstrap must run once per portal load, before role discovery.
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (authInitializing) return;
    const token = readAuthToken();
    if (!user.isSignedIn || !token) {
      setRegisteredRoles(['buyer']);
      return;
    }
    authApi.getRegisteredRoles(token).then(roles => {
      const normalized = roles
        .map(r => r.toLowerCase() as UserRole)
        .filter(r => ['buyer', 'seller', 'delivery', 'professional', 'admin'].includes(r));
      setRegisteredRoles(Array.from(new Set(['buyer', ...normalized])));
    });
  }, [authInitializing, user.isSignedIn, user.email, user.phone, role]);

 };
