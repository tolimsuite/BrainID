import { useEffect } from "react";

import { useRestoredSession } from "../../../hooks/use-restored-session";
import { safeAuthorizeRedirect } from "../../../lib/authorize-redirect";
import { startOAuthAuthorization } from "../../../lib/pkce";

export function useLoginContinuation(redirect?: string) {
  const { session, loading } = useRestoredSession();

  function continueSignIn() {
    const target = safeAuthorizeRedirect(redirect, window.location.origin);
    if (target) {
      window.location.assign(target);
      return;
    }
    startOAuthAuthorization();
  }

  useEffect(() => {
    if (!loading && session) {
      continueSignIn();
    }
  }, [loading, session, redirect]);

  return { continueSignIn };
}