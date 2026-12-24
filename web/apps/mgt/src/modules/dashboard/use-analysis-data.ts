import { useCallback, useEffect, useRef, useState } from 'react';

import type { TimeRangeQuery } from './requests';

export interface AnalysisData<T> {
  loading: boolean;
  data: T[];
  load: (startTime: string, endTime: string) => Promise<void>;
}

export function useAnalysisData<T>(
  loader: (range: TimeRangeQuery) => Promise<T[]>
): AnalysisData<T> {
  const [loading, setLoading] = useState(true);
  const [data, setData] = useState<T[]>([]);
  const requestRef = useRef(0);

  useEffect(
    () => () => {
      requestRef.current += 1;
    },
    []
  );

  const load = useCallback(
    async (startTime: string, endTime: string): Promise<void> => {
      const requestId = ++requestRef.current;
      setLoading(true);
      try {
        const result = await loader({ startTime, endTime });
        if (requestId !== requestRef.current) {
          return;
        }
        setData(result);
      } catch {
        if (requestId !== requestRef.current) {
          return;
        }
        setData([]);
      } finally {
        if (requestId === requestRef.current) {
          setLoading(false);
        }
      }
    },
    [loader]
  );

  return { loading, data, load };
}
