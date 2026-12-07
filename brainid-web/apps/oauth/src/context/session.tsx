import {
  createContext,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode
} from 'react';

import type { BrainIdSession } from '@brainid/authentication';

import { authClient } from '../utils/client';

export type PendingMfa = {
  token: string;
  twoFactor: number;
  rememberMe: boolean;
};

const PENDING_MFA_KEY = 'brainid.oauth.pending-mfa';
const SESSION_SYNC_CHANNEL = 'brainid.oauth.session';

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
  const channelRef = useRef<BroadcastChannel | null>(null);

  useEffect(() => {
    if (typeof BroadcastChannel === 'undefined') {
      return undefined;
    }
    const channel = new BroadcastChannel(SESSION_SYNC_CHANNEL);
    channel.onmessage = (event) => {
      if (event.data !== 'cleared') {
        return;
      }
      authClient.clear();
      setSessionState(null);
      setPendingMfaState(null);
      writePendingMfa(null);
    };
    channelRef.current = channel;
    return () => {
      channel.close();
      if (channelRef.current === channel) {
        channelRef.current = null;
      }
    };
  }, []);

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
        authClient.clear();
        setSessionState(null);
        setPendingMfaState(null);
        writePendingMfa(null);
        channelRef.current?.postMessage('cleared');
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
