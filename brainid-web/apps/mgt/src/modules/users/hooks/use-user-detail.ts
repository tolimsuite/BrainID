import type { UserDetail } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { usersApi } from "../../../lib/users";

interface UserDetailState {
  detail: UserDetail | null;
  error: boolean;
  loading: boolean;
}

export function useUserDetail(userId: string | null): UserDetailState {
  const [detail, setDetail] = useState<UserDetail | null>(null);
  const [error, setError] = useState(false);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (userId === null) {
      setDetail(null);
      setError(false);
      return;
    }
    let active = true;
    setLoading(true);
    usersApi
      .getUser({ id: userId })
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
  }, [userId]);

  return { detail, error, loading };
}