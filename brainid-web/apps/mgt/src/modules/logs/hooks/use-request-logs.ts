import type { ApiRequestLogItem } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { monitorApi } from "../../../lib/monitor";
import { optional } from "../model";
import type { RequestLogFilters } from "../model";

export type RequestLogMode = "access" | "exception";

interface RequestLogsState {
  error: boolean;
  items: ApiRequestLogItem[];
  loading: boolean;
  reload: () => void;
  total: number;
}

export function useRequestLogs(
  mode: RequestLogMode,
  filters: RequestLogFilters,
  page: number,
  size: number
): RequestLogsState {
  const [items, setItems] = useState<ApiRequestLogItem[]>([]);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    monitorApi
      .getApiRequestLogs({
        from: optional(filters.from),
        ip: optional(filters.ip),
        page,
        path: optional(filters.path),
        size,
        status: filters.status === "" ? undefined : Number(filters.status),
        statusMin: mode === "exception" ? 400 : undefined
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
  }, [filters, mode, page, size, nonce]);

  return {
    error,
    items,
    loading,
    reload: () => setNonce((value) => value + 1),
    total
  };
}