import type { CurrentUserResult } from '@brainid/api-client';
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState
} from 'react';
import type { ReactNode } from 'react';

import { isAuthenticationFailure, toSessionError } from '../session';
import type { AuthResultEnvelope, AuthServiceLike, LoginCredentials } from '../types';

export interface AuthContextValue {
  currentUser: CurrentUserResult | undefined;
  isAuthenticated: boolean;
  loading: boolean;
  sessionError: Error | undefined;
  login: (credentials: LoginCredentials) => Promise<AuthResultEnvelope>;
  logout: () => Promise<string>;
  refresh: () => Promise<CurrentUserResult | undefined>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export interface AuthProviderProps {
  children: ReactNode;
  service: AuthServiceLike;
  initialCurrentUser?: CurrentUserResult;
  onLogin?: (result: AuthResultEnvelope) => void | Promise<void>;
  onLogout?: () => void | Promise<void>;
  onSessionExpired?: () => void;
  sessionCheckInterval?: number;
}

export const DEFAULT_SESSION_CHECK_INTERVAL = 25_000;

export function AuthProvider({
  children,
  service,
  initialCurrentUser,
  onLogin,
  onLogout,
  onSessionExpired,
  sessionCheckInterval = DEFAULT_SESSION_CHECK_INTERVAL
}: AuthProviderProps) {
  const [currentUser, setCurrentUser] = useState<CurrentUserResult | undefined>(initialCurrentUser);
  const [loading, setLoading] = useState(initialCurrentUser === undefined);
  const [sessionError, setSessionError] = useState<Error | undefined>();
  const onSessionExpiredRef = useRef(onSessionExpired);

  useEffect(() => {
    onSessionExpiredRef.current = onSessionExpired;
  }, [onSessionExpired]);

  const loadSession = useCallback(async (syncUser = true, notifyExpiry = false) => {
    try {
      const user = await service.getCurrentUser();
      if (syncUser || user === undefined) {
        setCurrentUser(user);
      }
      setSessionError(undefined);
      return user;
    } catch (reason) {
      if (isAuthenticationFailure(reason)) {
        setCurrentUser(undefined);
        setSessionError(undefined);
        if (notifyExpiry) {
          onSessionExpiredRef.current?.();
        }
        return undefined;
      }
      setSessionError(toSessionError(reason));
      throw reason;
    }
  }, [service]);

  const refresh = useCallback(async () => {
    setLoading(true);
    try {
      return await loadSession();
    } finally {
      setLoading(false);
    }
  }, [loadSession]);

  useEffect(() => {
    if (initialCurrentUser !== undefined) {
      return;
    }
    // Route guards redirect anonymous visitors and render a retry state for transport failures.
    void refresh().catch(() => undefined);
  }, [initialCurrentUser, refresh]);

  useEffect(() => {
    if (currentUser === undefined || sessionCheckInterval <= 0) {
      return;
    }
    const check = async (): Promise<void> => {
      if (typeof document !== 'undefined' && document.hidden) {
        return;
      }
      try {
        await loadSession(false, true);
      } catch {
        // loadSession records transport failures without discarding the current user.
        return;
      }
    };
    const timer = setInterval(() => void check(), sessionCheckInterval);
    return () => clearInterval(timer);
  }, [currentUser, loadSession, sessionCheckInterval]);

  const login = useCallback(
    async (credentials: LoginCredentials) => {
      const result = await service.login(credentials);
      if (result.success) {
        await refresh();
        await onLogin?.(result);
      }
      return result;
    },
    [onLogin, refresh, service]
  );

  const logout = useCallback(async () => {
    const logoutUrl = await service.logout();
    if (!logoutUrl) {
      throw new Error('Logout did not return a redirect URL');
    }
    // Callers immediately navigate to the SSO logout URL. Do not clear the user state here:
    // a lower loading state would make the route guard start a fresh login before that navigation.
    await onLogout?.();
    return logoutUrl;
  }, [onLogout, service]);

  const value = useMemo<AuthContextValue>(
    () => ({
      currentUser,
      isAuthenticated: currentUser !== undefined,
      loading,
      sessionError,
      login,
      logout,
      refresh
    }),
    [currentUser, loading, login, logout, refresh, sessionError]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (value === null) {
    throw new Error('useAuth requires an AuthProvider');
  }
  return value;
}
