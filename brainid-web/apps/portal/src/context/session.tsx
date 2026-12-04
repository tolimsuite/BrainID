import { createContext, useContext, useMemo, useState, type ReactNode } from 'react';

import type { BrainIdSession } from '@brainid/authentication';

import { authClient } from '../utils/client';

type SessionContextValue = {
  session: BrainIdSession | null;
  setSession: (session: BrainIdSession) => void;
  clear: () => void;
};

const SessionContext = createContext<SessionContextValue | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const [session, setSessionState] = useState<BrainIdSession | null>(() => authClient.session());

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
