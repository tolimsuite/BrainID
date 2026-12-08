import type { PasswordLoginResponse, SessionResponse } from "@brainid/api-client";

import type { BrainIdAccount, BrainIdSession } from "./types";

export function toSession(
  response: PasswordLoginResponse | SessionResponse,
  account?: BrainIdAccount
): BrainIdSession {
  const session = "session" in response ? response.session : response;
  const nextAccount =
    "session" in response
      ? {
          id: response.accountId,
          loginName: response.loginName,
          displayName: response.displayName,
          method: response.method
        }
      : account;
  const tokenTimeout = Number(session.tokenTimeout);
  const expiresAt =
    Number.isFinite(tokenTimeout) && tokenTimeout > 0
      ? Date.now() + tokenTimeout * 1000
      : Number.POSITIVE_INFINITY;
  return { ...session, expiresAt, account: nextAccount };
}