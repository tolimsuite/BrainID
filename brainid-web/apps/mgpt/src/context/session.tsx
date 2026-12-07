import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';

import { Loader2Icon } from 'lucide-react';

import type { BrainIdSession } from '@brainid/authentication';

import { useI18n } from '../i18n';
import { authClient } from '../utils/client';

type SessionContextValue = {
  session: BrainIdSession | null;
  setSession: (session: BrainIdSession) => void;
  clear: () => void;
};

const SessionContext = createContext<SessionContextValue | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  const [session, setSessionState] = useState<BrainIdSession | null>(() => authClient.session());
  const [restoring, setRestoring] = useState(() => authClient.session() === null);

  useEffect(() => {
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
  }, []);

  const value = useMemo<SessionContextValue>(
    () => ({
      session,
      setSession: setSessionState,
      clear: () => setSessionState(null)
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
