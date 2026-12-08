import type { RedisKeyInfo } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { monitorApi } from "../../../../lib/monitor";

const PAGE_SIZE = 100;

interface RedisKeysState {
  error: boolean;
  exact: boolean;
  hasMore: boolean;
  keys: RedisKeyInfo[];
  loadMore: () => void;
  loading: boolean;
  pattern: string;
  refresh: () => void;
  setPattern: (value: string) => void;
  submit: () => void;
}

export function useRedisKeys(exact: boolean): RedisKeysState {
  const [pattern, setPattern] = useState("*");
  const [query, setQuery] = useState("*");
  const [nonce, setNonce] = useState(0);
  const [keys, setKeys] = useState<RedisKeyInfo[]>([]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(false);
    monitorApi
      .getRedisKeys({ pattern: query, cursor: "0", count: PAGE_SIZE, exact })
      .then((response) => {
        if (active) {
          setKeys(response.data.keys);
          setNextCursor(response.data.finished ? null : response.data.cursor);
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
  }, [query, exact, nonce]);

  async function loadMore() {
    if (nextCursor === null || loading) {
      return;
    }
    setLoading(true);
    setError(false);
    try {
      const response = await monitorApi.getRedisKeys({
        pattern: query,
        cursor: nextCursor,
        count: PAGE_SIZE,
        exact
      });
      setKeys((previous) => [...previous, ...response.data.keys]);
      setNextCursor(response.data.finished ? null : response.data.cursor);
    } catch {
      setError(true);
    } finally {
      setLoading(false);
    }
  }

  return {
    error,
    exact,
    hasMore: nextCursor !== null,
    keys,
    loadMore,
    loading,
    pattern,
    refresh: () => setNonce((value) => value + 1),
    setPattern,
    submit: () => {
      const next = pattern.trim() === "" ? "*" : pattern.trim();
      setQuery(next);
      setNonce((value) => value + 1);
    }
  };
}
