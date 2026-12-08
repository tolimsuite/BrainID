import { AxiosError } from "axios";
import type { AxiosResponse } from "axios";
import type { PasswordLoginResponse, SessionResponse, SessionsApi } from "@brainid/api-client";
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
  tokenActiveTimeout: "1800"
};

const loginResponse: PasswordLoginResponse = {
  session: sessionResponse,
  accountId: "42",
  loginName: "alice",
  displayName: "Alice",
  method: "PASSWORD"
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
    getCurrentSession: vi.fn(async () => ({ data: sessionResponse })),
    deleteCurrentSession: vi.fn(async () => ({ data: undefined }))
  } as unknown as SessionsApi;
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
    expect(current.account).toEqual(session.account);

    await client.signOut();
    expect(sessions.deleteCurrentSession).toHaveBeenCalledTimes(1);
    expect(client.session()).toBeNull();
    expect(client.isAuthenticated()).toBe(false);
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