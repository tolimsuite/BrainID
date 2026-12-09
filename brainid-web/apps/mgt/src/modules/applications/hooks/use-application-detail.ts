import type { ApplicationDetail } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { appsApi } from "../../../lib/applications";

interface ApplicationDetailState {
  detail: ApplicationDetail | null;
  error: boolean;
  loading: boolean;
}

export function useApplicationDetail(applicationId: string | null): ApplicationDetailState {
  const [detail, setDetail] = useState<ApplicationDetail | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (applicationId === null) {
      setDetail(null);
      setError(false);
      return;
    }
    let active = true;
    setLoading(true);
    appsApi
      .getApplication({ id: applicationId })
      .then((response) => {
        if (active) {
          setDetail(response.data);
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
  }, [applicationId]);

  return { detail, error, loading };
}