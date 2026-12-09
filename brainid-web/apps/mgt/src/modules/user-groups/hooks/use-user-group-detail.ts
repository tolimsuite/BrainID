import type { UserGroupDetail } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { groupsApi } from "../../../lib/user-groups";

interface UserGroupDetailState {
  detail: UserGroupDetail | null;
  error: boolean;
  loading: boolean;
}

export function useUserGroupDetail(groupId: string | null): UserGroupDetailState {
  const [detail, setDetail] = useState<UserGroupDetail | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (groupId === null) {
      setDetail(null);
      setError(false);
      return;
    }
    let active = true;
    setLoading(true);
    groupsApi
      .getUserGroup({ id: groupId })
      .then((response) => {
        if (active) {
          setDetail(response.data);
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
  }, [groupId]);

  return { detail, error, loading };
}