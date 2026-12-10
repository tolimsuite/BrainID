import { useCallback, useEffect, useState } from 'react';

export interface AsyncDataState<T> {
  data: T | undefined;
  loading: boolean;
  error: Error | undefined;
  refresh: () => void;
}

export function useAsyncData<T>(loader: () => Promise<T>): AsyncDataState<T> {
  const [data, setData] = useState<T>();
  const [error, setError] = useState<Error>();
  const [loading, setLoading] = useState(true);
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(undefined);

    void loader()
      .then(
        (result) => {
          if (active) {
            setData(result);
          }
        },
        (reason: unknown) => {
          if (active) {
            setError(reason instanceof Error ? reason : new Error(String(reason)));
          }
        }
      )
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [loader, version]);

  const refresh = useCallback(() => {
    setVersion((current) => current + 1);
  }, []);

  return { data, loading, error, refresh };
}
