import type { RedisOverviewResponse } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { monitorApi } from "../../../../lib/monitor";

interface RedisPropertiesState {
  data: RedisOverviewResponse | null;
  loading: boolean;
  reload: () => void;
}

export function useRedisProperties(): RedisPropertiesState {
  const [data, setData] = useState<RedisOverviewResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [nonce, setNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    monitorApi
      .getRedisOverview()
      .then((response) => {
        if (active) {
          setData(response.data);
        }
      })
      .catch(() => {})
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [nonce]);

  return { data, loading, reload: () => setNonce((value) => value + 1) };
}
