import type { LoginResponse, SessionResponse } from "@brainid/api-client";

import type { BrainIdAccount, BrainIdSession } from "./types";

export function toSession(response: LoginResponse | SessionResponse): BrainIdSession {
  const session = "session" in response ? response.session : response;
  const account: BrainIdAccount =
    "session" in response
      ? {
          id: response.accountId,
          loginName: response.loginName,
          displayName: response.displayName,
          method: response.method
        }
      : {
          id: response.loginId,
          loginName: response.loginName,
          displayName: response.displayName
        };
  const tokenTimeout = Number(session.tokenTimeout);
  const expiresAt =
    Number.isFinite(tokenTimeout) && tokenTimeout > 0
      ? Date.now() + tokenTimeout * 1000
      : Number.POSITIVE_INFINITY;
  return { ...session, expiresAt, account };
}