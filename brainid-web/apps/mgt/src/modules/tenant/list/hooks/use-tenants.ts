import type { TenantPageResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { tenantsApi } from "../../../../lib/tenants";
import type { TenantStatusFilter } from "../model";

interface TenantListState {
  data: TenantPageResponse | null;
  error: boolean;
  loading: boolean;
  reload: () => void;
}

export function useTenants(
  keyword: string,
  status: TenantStatusFilter,
  page: number,
  size: number
): TenantListState {
  const [data, setData] = useState<TenantPageResponse | null>(null);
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
        const response = await tenantsApi.getTenants({
          keyword: keyword.trim() === "" ? undefined : keyword.trim(),
          status: status === "all" ? undefined : status,
          page,
          size
        });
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
  }, [keyword, status, page, size, nonce]);

  return {
    data,
    error,
    loading,
    reload: () => setNonce((value) => value + 1)
  };
}