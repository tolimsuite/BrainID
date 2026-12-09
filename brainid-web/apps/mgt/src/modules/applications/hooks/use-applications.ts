import type { ApplicationNode } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { appsApi } from "../../../lib/applications";
import type { ApplicationFilters } from "../model";

interface ApplicationsState {
  error: boolean;
  items: ApplicationNode[];
  loading: boolean;
  reload: () => void;
  total: number;
}

export function useApplications(
  filters: ApplicationFilters,
  page: number,
  size: number
): ApplicationsState {
  const [items, setItems] = useState<ApplicationNode[]>([]);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    appsApi
      .getApplications({
        clientId: filters.clientId.trim() === "" ? undefined : filters.clientId.trim(),
        id: filters.id.trim() === "" ? undefined : filters.id.trim(),
        name: filters.name.trim() === "" ? undefined : filters.name.trim(),
        page,
        push: filters.push,
        size,
        sort: filters.sort,
        status: filters.status,
        visibility: filters.visibility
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
  }, [
    filters.clientId,
    filters.id,
    filters.name,
    filters.push,
    filters.sort,
    filters.status,
    filters.visibility,
    page,
    size,
    nonce
  ]);

  return {
    error,
    items,
    loading,
    reload: () => setNonce((value) => value + 1),
    total
  };
}
