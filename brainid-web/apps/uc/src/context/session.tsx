import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';

import { Loader2Icon } from 'lucide-react';

import type { BrainIdSession } from '@brainid/authentication';

import { useI18n } from '../i18n';
import { authClient } from '../utils/client';

const SIGNED_OUT_PARAM = 'signedOut';
const SIGNED_OUT_STORAGE_KEY = 'brainid.uc.signedOutAt';

type SessionContextValue = {
  session: BrainIdSession | null;
  setSession: (session: BrainIdSession) => void;
  clear: () => void;
};

const SessionContext = createContext<SessionContextValue | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  const signedOut = new URLSearchParams(window.location.search).get(SIGNED_OUT_PARAM) === '1';
  const [session, setSessionState] = useState<BrainIdSession | null>(() =>
    signedOut ? null : authClient.session()
  );
  const [restoring, setRestoring] = useState(() => !signedOut && authClient.session() === null);

  useEffect(() => {
    if (signedOut) {
      return;
    }
    let active = true;
    void authClient.restore().then((restored) => {
      if (!active) {
        return;
      }
      if (restored) {
        setSessionState(restored);
      }
      setRestoring(false);
    });
    return () => {
      active = false;
    };
  }, [signedOut]);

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

  if (restoring) {
    return (
      <div className="grid min-h-svh place-items-center bg-background">
        <Loader2Icon
          className="size-6 animate-spin text-muted-foreground"
          aria-label={t('common.loading')}
        />
      </div>
    );
  }

  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  const context = useContext(SessionContext);
  if (!context) {
    throw new Error('useSession must be used inside SessionProvider');
  }
  return context;
}
