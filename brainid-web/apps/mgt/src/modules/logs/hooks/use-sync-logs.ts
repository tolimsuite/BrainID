import type { GetSyncLogsProviderEnum, GetSyncLogsStatusEnum, SyncLogItem } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { logsApi } from "../../../lib/logs";
import { optional } from "../model";
import type { SyncLogFilters } from "../model";

interface SyncLogsState {
  error: boolean;
  items: SyncLogItem[];
  loading: boolean;
  reload: () => void;
  total: number;
}

export function useSyncLogs(
  filters: SyncLogFilters,
  page: number,
  size: number
): SyncLogsState {
  const [items, setItems] = useState<SyncLogItem[]>([]);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    logsApi
      .getSyncLogs({
        provider: filters.provider === "" ? undefined : (filters.provider as GetSyncLogsProviderEnum),
        status: filters.status === "" ? undefined : (filters.status as GetSyncLogsStatusEnum),
        from: optional(filters.from),
        to: optional(filters.to),
        page,
        size
      })
      .then((response) => {
        if (active) {
          setItems(response.data.items);
          setTotal(Number(response.data.total));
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
  }, [filters, page, size, nonce]);

  return {
    error,
    items,
    loading,
    reload: () => setNonce((value) => value + 1),
    total
  };
}