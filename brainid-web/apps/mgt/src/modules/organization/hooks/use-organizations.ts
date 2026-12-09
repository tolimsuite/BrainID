import type { OrganizationNode, OrganizationTreeResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { organizationsApi } from "../../../lib/organizations";
import type { OrganizationFilters } from "../model";

interface OrganizationsState {
  error: boolean;
  loading: boolean;
  reload: () => void;
  total: number;
  tree: OrganizationNode[];
}

export function useOrganizations(filters: OrganizationFilters): OrganizationsState {
  const [data, setData] = useState<OrganizationTreeResponse | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    organizationsApi
      .getOrganizations({
        code: filters.code.trim() === "" ? undefined : filters.code.trim(),
        name: filters.name.trim() === "" ? undefined : filters.name.trim(),
        status: filters.status
      })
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
  }, [filters.name, filters.code, filters.status, nonce]);

  return {
    error,
    loading,
    reload: () => setNonce((value) => value + 1),
    total: data === null ? 0 : Number(data.total),
    tree: data?.items ?? []
  };
}