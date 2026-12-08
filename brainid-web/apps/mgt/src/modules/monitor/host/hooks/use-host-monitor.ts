import type { HostOverviewResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { monitorApi } from "../../../../lib/monitor";

interface HostMonitorState {
  data: HostOverviewResponse | null;
  error: boolean;
  loading: boolean;
  reload: () => void;
}

export function useHostMonitor(refreshMillis: number): HostMonitorState {
  const [data, setData] = useState<HostOverviewResponse | null>(null);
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
        const response = await monitorApi.getHostOverview();
        if (active) {
          setData(response.data);
          setError(false);
        }
      } catch {
        if (active) {
          setError(true);
        }
      } finally {
        if (active) {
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
  }, [refreshMillis, nonce]);

  return {
    data,
    error,
    loading,
    reload: () => setNonce((value) => value + 1)
  };
}