import type { ApiRequestOverviewResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { monitorApi } from "../../../../lib/monitor";
import type { RequestRange } from "../model";

interface ApiRequestsState {
  data: ApiRequestOverviewResponse | null;
  error: boolean;
  loading: boolean;
  reload: () => void;
}

export function useApiRequests(range: RequestRange, refreshMillis: number): ApiRequestsState {
  const [data, setData] = useState<ApiRequestOverviewResponse | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;

    async function load(initial: boolean) {
      if (initial) {
        setLoading(true);
      }
      try {
        const response = await monitorApi.getApiRequestOverview({ range });
        if (active) {
          setData(response.data);
          setError(false);
        }
      } catch {
        if (active) {
          setError(true);
        }
      } finally {
        if (active && initial) {
          setLoading(false);
        }
      }
    }

    void load(true);
    const timer =
      refreshMillis > 0
        ? window.setInterval(() => {
            void load(false);
          }, refreshMillis)
        : undefined;
    return () => {
      active = false;
      if (timer !== undefined) {
        window.clearInterval(timer);
      }
    };
  }, [range, refreshMillis, nonce]);

  return {
    data,
    error,
    loading,
    reload: () => setNonce((value) => value + 1)
  };
}