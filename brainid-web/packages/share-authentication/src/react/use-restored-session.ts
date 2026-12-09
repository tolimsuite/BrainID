import { useEffect, useState } from "react";

import type { BrainIdSession } from "../core/types";
import { useAuthenticationClient } from "./context";

export function useRestoredSession() {
  const authClient = useAuthenticationClient();
  const [session, setSession] = useState<BrainIdSession | null>(() => authClient.session());
  const [loading, setLoading] = useState(session === null);

  useEffect(() => {
    let active = true;
    authClient
      .restore()
      .then((restored) => {
        if (active) {
          setSession(restored);
        }
      })
      .catch(() => {
        if (active) {
          setSession(null);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [authClient]);

  return { session, loading };
}