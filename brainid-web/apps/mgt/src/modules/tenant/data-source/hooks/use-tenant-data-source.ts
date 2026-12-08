import type { TenantDataSourceView } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { tenantsApi } from "../../../../lib/tenants";

interface DataSourceState {
  data: TenantDataSourceView | null;
  error: boolean;
  loading: boolean;
  reload: () => void;
}

export function useTenantDataSource(tenantId: string | null): DataSourceState {
  const [data, setData] = useState<TenantDataSourceView | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(false);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    if (tenantId === null) {
      setData(null);
      return;
    }
    const id = tenantId;
    let active = true;
    setLoading(true);
    tenantsApi
      .getTenantDataSource({ id })
      .then((response) => {
        if (active) {
          setData(response.data);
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
  }, [tenantId, nonce]);

  return {
    data,
    error,
    loading,
    reload: () => setNonce((value) => value + 1)
  };
}