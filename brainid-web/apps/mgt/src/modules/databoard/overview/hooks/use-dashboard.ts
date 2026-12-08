import type { DashboardOverviewResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { dashboardApi } from "../../../../lib/dashboard";

interface DashboardState {
  data: DashboardOverviewResponse | null;
  error: boolean;
  loading: boolean;
  reload: () => void;
}

export function useDashboard(days: number, refreshMillis: number): DashboardState {
  const [data, setData] = useState<DashboardOverviewResponse | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setError(false);

    async function load(initial: boolean) {
      if (initial) {
        setLoading(true);
      }
      try {
        const response = await dashboardApi.getDashboardOverview({ days });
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
  }, [days, refreshMillis, nonce]);

  return {
    data,
    error,
    loading,
    reload: () => setNonce((value) => value + 1)
  };
}