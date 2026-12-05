import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';

import type { BrainIdSession } from '@brainid/authentication';

import { authClient } from '../utils/client';

const SIGNED_OUT_PARAM = 'signedOut';
const SIGNED_OUT_STORAGE_KEY = 'brainid.portal.signedOutAt';

type SessionContextValue = {
  session: BrainIdSession | null;
  setSession: (session: BrainIdSession) => void;
  clear: () => void;
};

const SessionContext = createContext<SessionContextValue | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const signedOut = new URLSearchParams(window.location.search).get(SIGNED_OUT_PARAM) === '1';
  const [session, setSessionState] = useState<BrainIdSession | null>(() =>
    signedOut ? null : authClient.session()
  );

  useEffect(() => {
    function handleSignedOut(event: StorageEvent) {
      if (event.key !== SIGNED_OUT_STORAGE_KEY) {
        return;
      }
      authClient.clear();
      setSessionState(null);
    }
    window.addEventListener('storage', handleSignedOut);
    return () => window.removeEventListener('storage', handleSignedOut);
  }, []);

  useEffect(() => {
    if (!signedOut) {
      return;
    }
    const url = new URL(window.location.href);
    url.searchParams.delete(SIGNED_OUT_PARAM);
    window.history.replaceState(
      window.history.state,
      '',
      `${url.pathname}${url.search}${url.hash}`
    );
    localStorage.setItem(SIGNED_OUT_STORAGE_KEY, String(Date.now()));
    if (authClient.session()) {
      void authClient.logout().catch(() => undefined);
    } else {
      authClient.clear();
    }
  }, [signedOut]);

  const value = useMemo<SessionContextValue>(
    () => ({
      session,
      setSession: setSessionState,
      clear: () => {
        authClient.clear();
        setSessionState(null);
      }
    }),
    [session]
  );

  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  const context = useContext(SessionContext);
  if (!context) {
    throw new Error('useSession must be used inside SessionProvider');
  }
  return context;
}
