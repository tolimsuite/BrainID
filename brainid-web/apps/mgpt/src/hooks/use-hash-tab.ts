import { useEffect, useMemo, useState } from 'react';

import { useLocation } from '@tanstack/react-router';

export function useHashTab(defaultTab: string, allowed?: readonly string[]) {
  const location = useLocation();
  const routerHash = location.hash.replace(/^#/, '');
  const allowedKey = useMemo(() => allowed?.join('|') ?? '', [allowed]);

  function readTab(): string {
    if (typeof window === 'undefined') {
      return defaultTab;
    }
    const hash = window.location.hash.replace(/^#/, '');
    if (!hash) {
      return defaultTab;
    }
    if (allowed && allowed.length > 0 && !allowed.includes(hash)) {
      return defaultTab;
    }
    return hash;
  }

  const [tab, setTab] = useState(readTab);

  useEffect(() => {
    if (!routerHash) {
      setTab(defaultTab);
      return;
    }
    if (allowed && allowed.length > 0 && !allowed.includes(routerHash)) {
      setTab(defaultTab);
      return;
    }
    setTab(routerHash);
  }, [defaultTab, allowedKey, routerHash]);

  function changeTab(value: string | null) {
    if (!value) {
      return;
    }
    setTab(value);
    if (typeof window !== 'undefined' && window.location.hash !== `#${value}`) {
      window.history.replaceState(
        null,
        '',
        `${window.location.pathname}${window.location.search}#${value}`
      );
    }
  }

  return [tab, changeTab] as const;
}
