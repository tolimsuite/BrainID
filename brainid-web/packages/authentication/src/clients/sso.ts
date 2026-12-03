import { CaptchaApi, LoginApi } from '@brainid/api-client';

import { toSession, unwrap } from '../core/envelope';
import { TokenRefreshError } from '../core/errors';
import { TokenStore } from '../core/token-store';
import { createAuthenticationHttpClient } from '../http/client';
import type {
  AuthenticationClientOptions,
  BrainIdInstitution,
  BrainIdLoginOptions,
  BrainIdLoginRequest,
  BrainIdSession,
  BrainIdToken
} from '../core/types';

export function createSsoAuthenticationClient(options: AuthenticationClientOptions = {}) {
  const store = new TokenStore(options.storage);
  const http = createAuthenticationHttpClient(options, store);
  const loginApi = new LoginApi(undefined, http.defaults.baseURL ?? '', http);
  const captchaApi = new CaptchaApi(undefined, http.defaults.baseURL ?? '', http);
  let refreshPromise: Promise<BrainIdSession> | null = null;

  function persist(token: BrainIdToken | undefined): BrainIdSession {
    const session = toSession(token);
    store.set(session);
    return session;
  }

  async function loginOptions(): Promise<BrainIdLoginOptions> {
    return unwrap((await loginApi.signOptions()).data);
  }

  async function institution(): Promise<BrainIdInstitution> {
    return unwrap((await loginApi.signInstitution()).data);
  }

  async function captcha(type: string, state: string) {
    return unwrap((await captchaApi.getSignCaptcha({ captcha: type, state })).data);
  }

  async function signIn(request: BrainIdLoginRequest): Promise<BrainIdSession> {
    return persist(unwrap((await loginApi.signSignIn({ loginRequest: request })).data));
  }

  async function completeMfa(request: BrainIdLoginRequest): Promise<BrainIdSession> {
    return persist(unwrap((await loginApi.signMfa({ loginRequest: request })).data));
  }

  async function trust(ticket: string): Promise<BrainIdSession> {
    return persist(unwrap((await loginApi.signTrust({ ticket })).data));
  }

  async function logout(): Promise<void> {
    try {
      await loginApi.signLogout({ currentUser: {} });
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
    institution,
    captcha,
    signIn,
    completeMfa,
    trust,
    logout,
    refresh,
    session: () => store.current,
    accessToken: () => store.accessToken,
    isAuthenticated: () => store.current !== null,
    clear: () => store.clear(),
    http
  };
}

export type SsoAuthenticationClient = ReturnType<typeof createSsoAuthenticationClient>;
