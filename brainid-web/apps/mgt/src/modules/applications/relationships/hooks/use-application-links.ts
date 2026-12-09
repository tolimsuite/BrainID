import type { ApplicationLinksView } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { appsApi } from "../../../../lib/applications";

interface ApplicationLinksState {
  error: boolean;
  loading: boolean;
  reload: () => void;
  view: ApplicationLinksView | null;
}

export function useApplicationLinks(applicationId: string | null): ApplicationLinksState {
  const [view, setView] = useState<ApplicationLinksView | null>(null);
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
      .getApplicationLinks({ applicationId })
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