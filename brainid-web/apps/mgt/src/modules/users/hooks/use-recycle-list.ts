import type { UserSummary } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { usersApi } from "../../../lib/users";
import type { UserFilters } from "../model";

interface RecycleListState {
  error: boolean;
  items: UserSummary[];
  loading: boolean;
  reload: () => void;
  total: number;
}

export function useRecycleList(
  filters: UserFilters,
  page: number,
  size: number
): RecycleListState {
  const [items, setItems] = useState<UserSummary[]>([]);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    usersApi
      .getRecycleBinUsers({
        departmentScope: filters.organizationId === null ? undefined : filters.departmentScope,
        email: filters.email.trim() === "" ? undefined : filters.email.trim(),
        id: filters.id.trim() === "" ? undefined : filters.id.trim(),
        name: filters.name.trim() === "" ? undefined : filters.name.trim(),
        organizationId: filters.organizationId ?? undefined,
        page,
        phone: filters.phone.trim() === "" ? undefined : filters.phone.trim(),
        size,
        sort: filters.sort,
        source: filters.source,
        status: filters.status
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
    filters.departmentScope,
    filters.email,
    filters.id,
    filters.name,
    filters.organizationId,
    filters.phone,
    filters.sort,
    filters.source,
    filters.status,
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