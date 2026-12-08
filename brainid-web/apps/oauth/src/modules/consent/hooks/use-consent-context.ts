import type { ConsentContextResponse } from "@brainid/share-authentication";
import { useEffect, useState } from "react";

import { authClient } from "../../../lib/auth";

export function useConsentContext(clientId?: string, scope?: string, state?: string) {
  const [context, setContext] = useState<ConsentContextResponse | null>(null);
  const [failed, setFailed] = useState(false);
  const missingRequest = !clientId || !state;

  useEffect(() => {
    if (!clientId || !state) {
      setFailed(true);
      return;
    }
    let active = true;
    authClient
      .getConsentContext({ clientId, scope })
      .then((loaded) => {
        if (active) {
          setContext(loaded);
        }
      })
      .catch(() => {
        if (active) {
          setFailed(true);
        }
      });
    return () => {
      active = false;
    };
  }, [clientId, scope, state]);

  return { context, failed, missingRequest };
}