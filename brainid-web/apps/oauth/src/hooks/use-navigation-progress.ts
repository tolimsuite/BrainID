import { useEffect, useState } from 'react';

import { useRouter } from '@tanstack/react-router';

const MIN_VISIBLE_MS = 300;

export function useNavigationProgress(): boolean {
  const router = useRouter();
  const [active, setActive] = useState(false);

  useEffect(() => {
    let startedAt = 0;
    let hideTimer: number | undefined;

    const unsubscribeBefore = router.subscribe('onBeforeNavigate', () => {
      window.clearTimeout(hideTimer);
      startedAt = Date.now();
      setActive(true);
    });
    const unsubscribeResolved = router.subscribe('onResolved', () => {
      const elapsed = Date.now() - startedAt;
      hideTimer = window.setTimeout(() => setActive(false), Math.max(0, MIN_VISIBLE_MS - elapsed));
    });

    return () => {
      window.clearTimeout(hideTimer);
      unsubscribeBefore();
      unsubscribeResolved();
    };
  }, [router]);

  return active;
}
