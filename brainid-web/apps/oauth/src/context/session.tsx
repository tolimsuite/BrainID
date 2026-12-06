import { createContext, useContext, useMemo, useState, type ReactNode } from 'react';

import type { BrainIdSession } from '@brainid/authentication';

export type PendingMfa = {
  token: string;
  twoFactor: number;
  rememberMe: boolean;
};

const PENDING_MFA_KEY = 'brainid.oauth.pending-mfa';

function readPendingMfa(): PendingMfa | null {
  try {
    const raw = sessionStorage.getItem(PENDING_MFA_KEY);
    if (!raw) {
      return null;
    }
    const value = JSON.parse(raw) as Partial<PendingMfa>;
    if (typeof value.token !== 'string' || typeof value.twoFactor !== 'number') {
      return null;
    }
    return {
      token: value.token,
      twoFactor: value.twoFactor,
      rememberMe: value.rememberMe === true
    };
  } catch {
    return null;
  }
}

function writePendingMfa(pending: PendingMfa | null): void {
  try {
    if (pending) {
      sessionStorage.setItem(PENDING_MFA_KEY, JSON.stringify(pending));
      return;
    }
    sessionStorage.removeItem(PENDING_MFA_KEY);
  } catch {
    return;
  }
}

type SessionContextValue = {
  session: BrainIdSession | null;
  pendingMfa: PendingMfa | null;
  setSession: (session: BrainIdSession) => void;
  setPendingMfa: (pending: PendingMfa) => void;
  clear: () => void;
};

const SessionContext = createContext<SessionContextValue | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const [session, setSessionState] = useState<BrainIdSession | null>(null);
  const [pendingMfa, setPendingMfaState] = useState<PendingMfa | null>(readPendingMfa);

  const value = useMemo<SessionContextValue>(
    () => ({
      session,
      pendingMfa,
      setSession: (next) => {
        setSessionState(next);
        setPendingMfaState(null);
        writePendingMfa(null);
      },
      setPendingMfa: (next) => {
        setPendingMfaState(next);
        writePendingMfa(next);
      },
      clear: () => {
        setSessionState(null);
        setPendingMfaState(null);
        writePendingMfa(null);
      }
    }),
    [session, pendingMfa]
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
