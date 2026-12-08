import type { DashboardOverviewResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { dashboardApi } from "../../../lib/dashboard";

interface DashboardState {
  data: DashboardOverviewResponse | null;
  error: boolean;
  loading: boolean;
  reload: () => void;
}

export function useDashboard(days: number): DashboardState {
  const [data, setData] = useState<DashboardOverviewResponse | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(false);
    dashboardApi
      .getDashboardOverview({ days })
      .then((response) => {
        if (active) {
          setData(response.data);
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
  }, [days, nonce]);

  return {
    data,
    error,
    loading,
    reload: () => setNonce((value) => value + 1)
  };
}