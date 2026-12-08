import { describe, expect, it } from "vitest";
import type { LoginResponse, SessionResponse } from "@brainid/api-client";

import { toSession } from "../../src/core/session";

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

describe("toSession", () => {
  it("maps a login response and its account", () => {
    const session = toSession(loginResponse);

    expect(session.tokenValue).toBe("session-token");
    expect(session.loginId).toBe("42");
    expect(session.account).toEqual({
      id: "42",
      loginName: "alice",
      displayName: "Alice",
      method: "PASSWORD"
    });
    expect(session.expiresAt).toBeGreaterThan(Date.now());
  });

  it("maps a current-session response to its account", () => {
    const session = toSession(sessionResponse);

    expect(session.tokenValue).toBe("session-token");
    expect(session.account).toEqual({
      id: "42",
      loginName: "alice",
      displayName: "Alice"
    });
  });

  it("never expires a token without a positive timeout", () => {
    const session = toSession({ ...sessionResponse, tokenTimeout: "-1" });

    expect(session.expiresAt).toBe(Number.POSITIVE_INFINITY);
  });
});