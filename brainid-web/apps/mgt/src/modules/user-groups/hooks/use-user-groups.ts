import type { UserGroupNode } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { groupsApi } from "../../../lib/user-groups";
import type { UserGroupFilters } from "../model";

interface UserGroupsState {
  error: boolean;
  items: UserGroupNode[];
  loading: boolean;
  reload: () => void;
  total: number;
}

export function useUserGroups(filters: UserGroupFilters): UserGroupsState {
  const [items, setItems] = useState<UserGroupNode[]>([]);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    groupsApi
      .getUserGroups({
        code: filters.code.trim() === "" ? undefined : filters.code.trim(),
        name: filters.name.trim() === "" ? undefined : filters.name.trim(),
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
  }, [filters.name, filters.code, filters.status, nonce]);

  return {
    error,
    items,
    loading,
    reload: () => setNonce((value) => value + 1),
    total
  };
}