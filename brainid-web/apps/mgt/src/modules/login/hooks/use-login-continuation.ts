import { useEffect } from "react";

import { useRestoredSession } from "../../../hooks/use-restored-session";

function safeRedirect(candidate?: string): string {
  if (candidate && candidate.startsWith("/") && !candidate.startsWith("//")) {
    const path = candidate.split(/[?#]/)[0];
    if (path !== "/login" && path !== "/forgot-password") {
      return candidate;
    }
  }
  return "/";
}

export function useLoginContinuation(redirect?: string) {
  const { session, loading } = useRestoredSession();

  function continueSignIn() {
    window.location.assign(safeRedirect(redirect));
  }

  useEffect(() => {
    if (!loading && session) {
      continueSignIn();
    }
  }, [loading, session, redirect]);

  return { continueSignIn };
}