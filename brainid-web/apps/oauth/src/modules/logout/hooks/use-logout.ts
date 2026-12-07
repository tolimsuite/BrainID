import { useCallback, useEffect, useState } from 'react';

import { useSession } from '../../../context/session';
import { authClient } from '../../../utils/client';
import { ucHomeUrl } from '../../../utils/uc';

export type LogoutStatus = 'processing' | 'done' | 'failed';

export function useLogout() {
  const { clear } = useSession();
  const [status, setStatus] = useState<LogoutStatus>('processing');
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    setStatus('processing');
    void (async () => {
      try {
        await authClient.logout();
        if (active) {
          clear();
          setStatus('done');
          const target = new URL(ucHomeUrl());
          target.searchParams.set('signedOut', '1');
          window.location.assign(target.toString());
        }
      } catch {
        if (active) {
          setStatus('failed');
        }
      }
    })();
    return () => {
      active = false;
    };
  }, [attempt, clear]);

  const retry = useCallback(() => setAttempt((value) => value + 1), []);

  return { status, retry };
}
