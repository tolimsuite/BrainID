import type { CurrentUserResult } from '@brainid/api-client';
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';

import type { AuthResultEnvelope, AuthServiceLike, LoginCredentials } from '../types';

export interface AuthContextValue {
  currentUser: CurrentUserResult | undefined;
  isAuthenticated: boolean;
  loading: boolean;
  login: (credentials: LoginCredentials) => Promise<AuthResultEnvelope>;
  logout: () => Promise<string | undefined>;
  refresh: () => Promise<CurrentUserResult | undefined>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export interface AuthProviderProps {
  children: ReactNode;
  service: AuthServiceLike;
  initialCurrentUser?: CurrentUserResult;
  onLogin?: (result: AuthResultEnvelope) => void | Promise<void>;
  onLogout?: () => void | Promise<void>;
}

export function AuthProvider({
  children,
  service,
  initialCurrentUser,
  onLogin,
  onLogout
}: AuthProviderProps) {
  const [currentUser, setCurrentUser] = useState<CurrentUserResult | undefined>(initialCurrentUser);
  const [loading, setLoading] = useState(initialCurrentUser === undefined);

  const refresh = useCallback(async () => {
    setLoading(true);
    try {
      const user = await service.getCurrentUser();
      setCurrentUser(user);
      return user;
    } finally {
      setLoading(false);
    }
  }, [service]);

  useEffect(() => {
    if (initialCurrentUser !== undefined) {
      return;
    }
    // A failed bootstrap request means an anonymous visitor; pages decide whether to redirect.
    void refresh().catch(() => undefined);
  }, [initialCurrentUser, refresh]);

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
    setCurrentUser(undefined);
    await onLogout?.();
    return logoutUrl;
  }, [onLogout, service]);

  const value = useMemo<AuthContextValue>(
    () => ({
      currentUser,
      isAuthenticated: currentUser !== undefined,
      loading,
      login,
      logout,
      refresh
    }),
    [currentUser, loading, login, logout, refresh]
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
