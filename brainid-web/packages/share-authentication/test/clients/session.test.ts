import { AxiosError } from "axios";
import type { AxiosResponse } from "axios";
import type {
  AuthzOauth20ApprovalApi,
  LoginResponse,
  OAuth20TokenApi,
  PasswordResetApi,
  SessionResponse,
  SessionsApi
} from "@brainid/api-client";
import { describe, expect, it, vi } from "vitest";

import { createAuthenticationClient } from "../../src/clients/session";
import { AuthenticationError } from "../../src/core/errors";

const sessionResponse: SessionResponse = {
  loginId: "42",
  loginType: "login",
  tokenName: "brainid-sso",
  tokenValue: "session-token",
  tokenTimeout: "3600",
  sessionTimeout: "3600",
  tokenActiveTimeout: "1800",
  loginName: "alice",
  displayName: "Alice"
};

const loginResponse: LoginResponse = {
  session: sessionResponse,
  accountId: "42",
  loginName: "alice",
  displayName: "Alice",
  method: "PASSWORD"
};

const smsLoginResponse: LoginResponse = {
  session: sessionResponse,
  accountId: "42",
  loginName: "alice",
  displayName: "Alice",
  method: "SMS_CODE"
};

const emailLoginResponse: LoginResponse = {
  session: sessionResponse,
  accountId: "42",
  loginName: "alice",
  displayName: "Alice",
  method: "EMAIL_CODE"
};

function unauthorized(): AxiosError {
  const response = {
    data: {
      code: "AUTHENTICATION_FAILED",
      detail: "authentication failed",
      status: 401,
      title: "Unauthorized",
      traceId: "trace-1"
    },
    status: 401,
    statusText: "Unauthorized",
    headers: {},
    config: {}
  } as AxiosResponse;
  return new AxiosError("Request failed with status code 401", "ERR_BAD_REQUEST", undefined, undefined, response);
}

function fakeSessions() {
  return {
    createSession: vi.fn(async () => ({ data: loginResponse })),
    createSmsSession: vi.fn(async () => ({ data: smsLoginResponse })),
    createEmailSession: vi.fn(async () => ({ data: emailLoginResponse })),
    requestSmsCode: vi.fn(async () => ({ data: undefined })),
    requestEmailCode: vi.fn(async () => ({ data: undefined })),
    getCurrentSession: vi.fn(async () => ({ data: sessionResponse })),
    deleteCurrentSession: vi.fn(async () => ({ data: undefined }))
  } as unknown as SessionsApi;
}

function fakeTokens() {
  return {
    issueToken: vi.fn(async () => ({
      data: { accessToken: "access-123", tokenType: "Bearer", expiresIn: 900, scope: "openid" }
    }))
  } as unknown as OAuth20TokenApi;
}

function fakeConsents() {
  return {
    getConsentContext: vi.fn(async () => ({
      data: {
        clientId: "reports",
        clientName: "Reporting Portal",
        principalName: "42",
        newScopes: ["profile"],
        grantedScopes: [],
        openidRequested: true
      }
    }))
  } as unknown as AuthzOauth20ApprovalApi;
}

function fakePasswordResets() {
  return {
    requestPasswordResetCode: vi.fn(async () => ({ data: undefined })),
    resetPassword: vi.fn(async () => ({ data: undefined }))
  } as unknown as PasswordResetApi;
}

describe("createAuthenticationClient", () => {
  it("signs in, restores the session and signs out", async () => {
    const sessions = fakeSessions();
    const client = createAuthenticationClient({ sessionsApi: sessions });

    const session = await client.signIn({ loginName: "alice", password: "secret" });

    expect(sessions.createSession).toHaveBeenCalledWith({
      passwordLoginRequest: { loginName: "alice", password: "secret" }
    });
    expect(client.session()).toBe(session);
    expect(client.tokenValue()).toBe("session-token");
    expect(client.isAuthenticated()).toBe(true);
    expect(client.isExpired()).toBe(false);
    expect(session.account).toEqual({
      id: "42",
      loginName: "alice",
      displayName: "Alice",
      method: "PASSWORD"
    });

    const current = await client.current();
    expect(current.account).toEqual({
      id: "42",
      loginName: "alice",
      displayName: "Alice"
    });

    await client.signOut();
    expect(sessions.deleteCurrentSession).toHaveBeenCalledTimes(1);
    expect(client.session()).toBeNull();
    expect(client.isAuthenticated()).toBe(false);
  });

  it("requests an SMS code and signs in with it", async () => {
    const sessions = fakeSessions();
    const client = createAuthenticationClient({ sessionsApi: sessions });

    await client.requestSmsCode("+8613800138000");
    expect(sessions.requestSmsCode).toHaveBeenCalledWith({
      smsCodeRequest: { phone: "+8613800138000" }
    });

    const session = await client.signInWithSmsCode({ phone: "+8613800138000", code: "123456" });
    expect(sessions.createSmsSession).toHaveBeenCalledWith({
      smsLoginRequest: { phone: "+8613800138000", code: "123456" }
    });
    expect(session.account?.method).toBe("SMS_CODE");
    expect(client.session()).toBe(session);
  });

  it("requests an email code and signs in with it", async () => {
    const sessions = fakeSessions();
    const client = createAuthenticationClient({ sessionsApi: sessions });

    await client.requestEmailCode("alice@example.com");
    expect(sessions.requestEmailCode).toHaveBeenCalledWith({
      emailCodeRequest: { email: "alice@example.com" }
    });

    const session = await client.signInWithEmailCode({
      email: "alice@example.com",
      code: "123456"
    });
    expect(sessions.createEmailSession).toHaveBeenCalledWith({
      emailLoginRequest: { email: "alice@example.com", code: "123456" }
    });
    expect(session.account?.method).toBe("EMAIL_CODE");
    expect(client.session()).toBe(session);
  });

  it("requests a reset code and resets the password", async () => {
    const passwordResets = fakePasswordResets();
    const client = createAuthenticationClient({
      sessionsApi: fakeSessions(),
      passwordResetApi: passwordResets
    });

    await client.requestPasswordResetCode({ channel: "SMS", subject: "+8613800138000" });
    expect(passwordResets.requestPasswordResetCode).toHaveBeenCalledWith({
      passwordResetCodeRequest: { channel: "SMS", subject: "+8613800138000" }
    });

    await client.resetPassword({
      channel: "SMS",
      subject: "+8613800138000",
      code: "123456",
      newPassword: "a new password"
    });
    expect(passwordResets.resetPassword).toHaveBeenCalledWith({
      passwordResetRequest: {
        channel: "SMS",
        subject: "+8613800138000",
        code: "123456",
        newPassword: "a new password"
      }
    });
  });

  it("exchanges an authorization code with the PKCE verifier", async () => {
    const tokenApi = fakeTokens();
    const client = createAuthenticationClient({ sessionsApi: fakeSessions(), tokenApi });

    await client.exchangeAuthorizationCode({
      clientId: "sso-web",
      code: "auth-code",
      codeVerifier: "verifier-1",
      redirectUri: "http://localhost:4200/callback"
    });

    expect(tokenApi.issueToken).toHaveBeenCalledWith({
      grantType: "authorization_code",
      code: "auth-code",
      redirectUri: "http://localhost:4200/callback",
      codeVerifier: "verifier-1",
      clientId: "sso-web"
    });
  });

  it("loads the consent request context", async () => {
    const consentApi = fakeConsents();
    const client = createAuthenticationClient({ sessionsApi: fakeSessions(), consentApi });

    const context = await client.getConsentContext({ clientId: "reports", scope: "openid profile" });

    expect(consentApi.getConsentContext).toHaveBeenCalledWith({
      clientId: "reports",
      scope: "openid profile"
    });
    expect(context.clientName).toBe("Reporting Portal");
    expect(context.openidRequested).toBe(true);
  });

  it("maps SMS code failures to authentication errors", async () => {
    const error = unauthorized();
    const sessions = {
      requestSmsCode: vi.fn(async () => {
        throw error;
      })
    } as unknown as SessionsApi;
    const client = createAuthenticationClient({ sessionsApi: sessions });

    await expect(client.requestSmsCode("+8613800138000")).rejects.toBeInstanceOf(AuthenticationError);
  });

  it("clears the session when restoring an unauthorized session", async () => {
    const error = unauthorized();
    const sessions = {
      getCurrentSession: vi.fn(async () => {
        throw error;
      })
    } as unknown as SessionsApi;
    const client = createAuthenticationClient({ sessionsApi: sessions });

    await expect(client.current()).rejects.toBeInstanceOf(AuthenticationError);
    await expect(client.restore()).resolves.toBeNull();
    expect(client.session()).toBeNull();
  });

  it("returns a cached unexpired session without a request", async () => {
    const sessions = fakeSessions();
    const client = createAuthenticationClient({ sessionsApi: sessions });
    await client.signIn({ loginName: "alice", password: "secret" });
    vi.mocked(sessions.getCurrentSession).mockClear();

    const restored = await client.restore();

    expect(restored?.tokenValue).toBe("session-token");
    expect(sessions.getCurrentSession).not.toHaveBeenCalled();
  });

  it("treats an unauthorized sign-out as a completed sign-out", async () => {
    const sessionStore = fakeSessions();
    const client = createAuthenticationClient({ sessionsApi: sessionStore });
    await client.signIn({ loginName: "alice", password: "secret" });
    vi.mocked(sessionStore.deleteCurrentSession).mockRejectedValueOnce(unauthorized());

    await expect(client.signOut()).resolves.toBeUndefined();
    expect(client.session()).toBeNull();
  });
});