import type { ApiRequestLogPageResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { monitorApi } from "../../../../lib/monitor";
import { queryParams } from "../model";
import type { LogForm, LogSort } from "../model";

interface LogQuery {
  form: LogForm;
  page: number;
  size: number;
  sort: LogSort;
}

interface LogsState {
  data: ApiRequestLogPageResponse | null;
  error: boolean;
  loading: boolean;
  reload: () => void;
}

export function useApiRequestLogs(query: LogQuery): LogsState {
  const [data, setData] = useState<ApiRequestLogPageResponse | null>(null);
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
        const response = await monitorApi.getApiRequestLogs(
          queryParams(query.form, query.sort, query.page, query.size)
        );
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
    return () => {
      active = false;
    };
  }, [query.form, query.page, query.size, query.sort, nonce]);

  return {
    data,
    error,
    loading,
    reload: () => setNonce((value) => value + 1)
  };
}