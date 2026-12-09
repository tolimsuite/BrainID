import type { AuditLogItem, GetAuditLogsCategoryEnum, GetAuditLogsOutcomeEnum } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { logsApi } from "../../../lib/logs";
import { optional } from "../model";
import type { AuditCategory, AuditLogFilters } from "../model";

interface AuditLogsState {
  error: boolean;
  items: AuditLogItem[];
  loading: boolean;
  reload: () => void;
  total: number;
}

export function useAuditLogs(
  category: AuditCategory,
  filters: AuditLogFilters,
  page: number,
  size: number
): AuditLogsState {
  const [items, setItems] = useState<AuditLogItem[]>([]);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    logsApi
      .getAuditLogs({
        category: category as GetAuditLogsCategoryEnum,
        keyword: optional(filters.keyword),
        outcome: filters.outcome === "" ? undefined : (filters.outcome as GetAuditLogsOutcomeEnum),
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
  }, [category, filters, page, size, nonce]);

  return {
    error,
    items,
    loading,
    reload: () => setNonce((value) => value + 1),
    total
  };
}