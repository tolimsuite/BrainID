import type { TenantSummary } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { tenantsApi } from "../../../../lib/tenants";

export function useTenantOptions(): { loaded: boolean; tenants: TenantSummary[] } {
  const [tenants, setTenants] = useState<TenantSummary[]>([]);
  const [loaded, setLoaded] = useState(false);

  useEffect(() => {
    let active = true;
    tenantsApi
      .getTenants({ page: 1, size: 200 })
      .then((response) => {
        if (active) {
          setTenants(response.data.items);
          setLoaded(true);
        }
      })
      .catch(() => {
        if (active) {
          setTenants([]);
          setLoaded(true);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  return { loaded, tenants };
}