import type { ApplicationAccessView } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { appsApi } from "../../../../lib/applications";

interface ApplicationAccessState {
  error: boolean;
  loading: boolean;
  reload: () => void;
  view: ApplicationAccessView | null;
}

export function useApplicationAccess(applicationId: string | null): ApplicationAccessState {
  const [view, setView] = useState<ApplicationAccessView | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(false);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    if (applicationId === null) {
      setView(null);
      setError(false);
      return;
    }
    let active = true;
    setLoading(true);
    appsApi
      .getApplicationAccess({ applicationId })
      .then((response) => {
        if (active) {
          setView(response.data);
          setError(false);
        }
      })
      .catch(() => {
        if (active) {
          setError(true);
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
  }, [applicationId, nonce]);

  return {
    error,
    loading,
    reload: () => setNonce((value) => value + 1),
    view
  };
}
