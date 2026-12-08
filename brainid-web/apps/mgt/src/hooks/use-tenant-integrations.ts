import type { TenantIntegrationView } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { tenantsApi } from "../lib/tenants";

interface IntegrationsState {
  error: boolean;
  items: TenantIntegrationView[];
  loading: boolean;
  reload: () => void;
}

export function useTenantIntegrations(tenantId: string): IntegrationsState {
  const [items, setItems] = useState<TenantIntegrationView[]>([]);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    tenantsApi
      .getTenantIntegrations({ id: tenantId })
      .then((response) => {
        if (active) {
          setItems(response.data);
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
    error,
    items,
    loading,
    reload: () => setNonce((value) => value + 1)
  };
}