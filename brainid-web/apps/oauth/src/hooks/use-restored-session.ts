import { useEffect, useState } from "react";
import type { BrainIdSession } from "@brainid/share-authentication";

import { authClient } from "../lib/auth";

export function useRestoredSession() {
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
  }, []);

  return { session, loading };
}