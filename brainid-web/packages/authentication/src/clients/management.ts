import { LoginApi, LogoutApi } from '@brainid/api-client';

import { toSession, unwrap } from '../core/envelope';
import { TokenRefreshError } from '../core/errors';
import { TokenStore } from '../core/token-store';
import { createAuthenticationHttpClient } from '../http/client';
import type {
  AuthenticationClientOptions,
  BrainIdCongressAudience,
  BrainIdLoginRequest,
  BrainIdManagementLoginOptions,
  BrainIdSession,
  BrainIdToken
} from '../core/types';

export function createManagementAuthenticationClient(options: AuthenticationClientOptions = {}) {
  const store = new TokenStore(options.storage);
  const http = createAuthenticationHttpClient(options, store);
  const basePath = http.defaults.baseURL ?? '';
  const loginApi = new LoginApi(undefined, basePath, http);
  const logoutApi = new LogoutApi(undefined, basePath, http);
  let refreshPromise: Promise<BrainIdSession> | null = null;

  function persist(token: BrainIdToken | undefined): BrainIdSession {
    const session = toSession(token);
    store.set(session);
    return session;
  }

  async function loginOptions(): Promise<BrainIdManagementLoginOptions> {
    return unwrap((await loginApi.getLoginGet()).data);
  }

  async function signIn(request: BrainIdLoginRequest): Promise<BrainIdSession> {
    return persist(unwrap((await loginApi.postLoginSignin({ loginRequest: request })).data));
  }

  async function loginByCongress(
    congress: string,
    audience: BrainIdCongressAudience = 'MANAGEMENT'
  ): Promise<BrainIdSession> {
    return persist(
      unwrap(
        (
          await loginApi.postLoginCongress(
            { congressRequest: { congress } },
            { params: { audience } }
          )
        ).data
      )
    );
  }

  async function completeMfa(request: BrainIdLoginRequest): Promise<BrainIdSession> {
    return persist(unwrap((await loginApi.postLoginMfa({ loginRequest: request })).data));
  }

  async function createCongress(audience: BrainIdCongressAudience): Promise<string> {
    return unwrap((await loginApi.signCongress({ params: { audience } })).data);
  }

  async function logout(): Promise<void> {
    try {
      await logoutApi.postLogout({ currentUser: {} });
    } finally {
      store.clear();
    }
  }

  async function refresh(): Promise<BrainIdSession> {
    if (refreshPromise) {
      return refreshPromise;
    }
    const refreshToken = store.refreshToken;
    if (!refreshToken) {
      throw new TokenRefreshError('No refresh token is available');
    }
    refreshPromise = (async () => {
      try {
        return persist(unwrap((await loginApi.signRefreshPost({ refreshToken })).data));
      } catch (error) {
        store.clear();
        throw error instanceof TokenRefreshError
          ? error
          : new TokenRefreshError(
              error instanceof Error ? error.message : undefined,
              error instanceof Error ? { cause: error } : undefined
            );
      }
    })().finally(() => {
      refreshPromise = null;
    });
    return refreshPromise;
  }

  return {
    loginOptions,
    signIn,
    loginByCongress,
    completeMfa,
    createCongress,
    logout,
    refresh,
    session: () => store.current,
    accessToken: () => store.accessToken,
    isAuthenticated: () => store.current !== null,
    isExpired: (skewMs = 0) => store.isExpired(Date.now() + skewMs),
    clear: () => store.clear(),
    http
  };
}

export type ManagementAuthenticationClient = ReturnType<
  typeof createManagementAuthenticationClient
>;
