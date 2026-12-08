import { PasswordResetApi, SessionsApi } from "@brainid/api-client";
import type {
  EmailLoginRequest,
  PasswordLoginRequest,
  PasswordResetCodeRequest,
  PasswordResetRequest,
  SmsLoginRequest
} from "@brainid/api-client";

import { isUnauthorizedError, toAuthenticationError } from "../core/errors";
import { toSession } from "../core/session";
import { SessionStore } from "../core/session-store";
import type { AuthenticationClientOptions, BrainIdSession } from "../core/types";
import { createAuthenticationHttpClient } from "../http/client";

export function createAuthenticationClient(options: AuthenticationClientOptions = {}) {
  const store = new SessionStore(options.storage, options.onSessionChange);
  const http = createAuthenticationHttpClient(options, store);
  const sessions =
    options.sessionsApi ?? new SessionsApi(undefined, http.defaults.baseURL ?? "", http);
  const passwordResets =
    options.passwordResetApi ?? new PasswordResetApi(undefined, http.defaults.baseURL ?? "", http);
  let restorePromise: Promise<BrainIdSession | null> | null = null;

  async function signIn(request: PasswordLoginRequest): Promise<BrainIdSession> {
    try {
      const response = await sessions.createSession({ passwordLoginRequest: request });
      const session = toSession(response.data);
      store.set(session);
      return session;
    } catch (error) {
      throw toAuthenticationError(error);
    }
  }

  async function requestSmsCode(phone: string): Promise<void> {
    try {
      await sessions.requestSmsCode({ smsCodeRequest: { phone } });
    } catch (error) {
      throw toAuthenticationError(error);
    }
  }

  async function signInWithSmsCode(request: SmsLoginRequest): Promise<BrainIdSession> {
    try {
      const response = await sessions.createSmsSession({ smsLoginRequest: request });
      const session = toSession(response.data);
      store.set(session);
      return session;
    } catch (error) {
      throw toAuthenticationError(error);
    }
  }

  async function requestEmailCode(email: string): Promise<void> {
    try {
      await sessions.requestEmailCode({ emailCodeRequest: { email } });
    } catch (error) {
      throw toAuthenticationError(error);
    }
  }

  async function signInWithEmailCode(request: EmailLoginRequest): Promise<BrainIdSession> {
    try {
      const response = await sessions.createEmailSession({ emailLoginRequest: request });
      const session = toSession(response.data);
      store.set(session);
      return session;
    } catch (error) {
      throw toAuthenticationError(error);
    }
  }

  async function requestPasswordResetCode(request: PasswordResetCodeRequest): Promise<void> {
    try {
      await passwordResets.requestPasswordResetCode({ passwordResetCodeRequest: request });
    } catch (error) {
      throw toAuthenticationError(error);
    }
  }

  async function resetPassword(request: PasswordResetRequest): Promise<void> {
    try {
      await passwordResets.resetPassword({ passwordResetRequest: request });
    } catch (error) {
      throw toAuthenticationError(error);
    }
  }

  async function current(): Promise<BrainIdSession> {
    try {
      const response = await sessions.getCurrentSession();
      const session = toSession(response.data, store.current?.account);
      store.set(session);
      return session;
    } catch (error) {
      throw toAuthenticationError(error);
    }
  }

  async function restore(): Promise<BrainIdSession | null> {
    if (store.current !== null && !store.isExpired()) {
      return store.current;
    }
    if (restorePromise !== null) {
      return restorePromise;
    }
    restorePromise = current().catch((error: unknown) => {
      if (isUnauthorizedError(error)) {
        store.clear();
        return null;
      }
      throw error;
    });
    try {
      return await restorePromise;
    } finally {
      restorePromise = null;
    }
  }

  async function signOut(): Promise<void> {
    try {
      await sessions.deleteCurrentSession();
    } catch (error) {
      if (!isUnauthorizedError(error)) {
        throw toAuthenticationError(error);
      }
    } finally {
      store.clear();
    }
  }

  function setSession(session: BrainIdSession): void {
    store.set(session);
  }

  return {
    signIn,
    requestSmsCode,
    signInWithSmsCode,
    requestEmailCode,
    signInWithEmailCode,
    requestPasswordResetCode,
    resetPassword,
    current,
    restore,
    signOut,
    setSession,
    session: () => store.current,
    tokenValue: () => store.tokenValue,
    isAuthenticated: () => store.current !== null,
    isExpired: (now = Date.now()) => store.isExpired(now),
    subscribe: (listener: (session: BrainIdSession | null) => void) => store.subscribe(listener),
    store,
    http,
    sessions
  };
}

export type AuthenticationClient = ReturnType<typeof createAuthenticationClient>;