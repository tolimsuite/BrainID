import { describe, expect, it } from "vitest";
import type { PasswordLoginResponse, SessionResponse } from "@brainid/api-client";

import { toSession } from "../../src/core/session";
import type { BrainIdAccount } from "../../src/core/types";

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

const account: BrainIdAccount = {
  id: "42",
  loginName: "alice",
  displayName: "Alice",
  method: "PASSWORD"
};

describe("toSession", () => {
  it("maps a login response and its account", () => {
    const session = toSession(loginResponse);

    expect(session.tokenValue).toBe("session-token");
    expect(session.loginId).toBe("42");
    expect(session.account).toEqual(account);
    expect(session.expiresAt).toBeGreaterThan(Date.now());
  });

  it("keeps an existing account when only the session is refreshed", () => {
    const session = toSession(sessionResponse, account);

    expect(session.tokenValue).toBe("session-token");
    expect(session.account).toBe(account);
  });

  it("never expires a token without a positive timeout", () => {
    const session = toSession({ ...sessionResponse, tokenTimeout: "-1" });

    expect(session.expiresAt).toBe(Number.POSITIVE_INFINITY);
  });
});