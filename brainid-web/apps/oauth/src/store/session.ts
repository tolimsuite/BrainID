import { useEffect, useMemo } from 'react';

import type { BrainIdSession } from '@brainid/authentication';
import { atom, useAtom, useSetAtom } from 'jotai';
import { atomWithStorage } from 'jotai/utils';

import { authClient } from '../utils/client';

export type PendingMfa = {
  token: string;
  twoFactor: number;
  rememberMe: boolean;
};

const PENDING_MFA_KEY = 'brainid.oauth.pending-mfa';
const SESSION_SYNC_CHANNEL = 'brainid.oauth.session';

let sessionChannel: BroadcastChannel | null = null;

function getSessionChannel(): BroadcastChannel | null {
  if (typeof BroadcastChannel === 'undefined') {
    return null;
  }
  sessionChannel ??= new BroadcastChannel(SESSION_SYNC_CHANNEL);
  return sessionChannel;
}

function isPendingMfa(value: unknown): value is PendingMfa {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const candidate = value as Partial<PendingMfa>;
  return typeof candidate.token === 'string' && typeof candidate.twoFactor === 'number';
}

const pendingMfaStorage = {
  getItem(key: string, initialValue: PendingMfa | null): PendingMfa | null {
    try {
      const raw = sessionStorage.getItem(key);
      if (!raw) {
        return initialValue;
      }
      const value: unknown = JSON.parse(raw);
      if (!isPendingMfa(value)) {
        return initialValue;
      }
      return {
        token: value.token,
        twoFactor: value.twoFactor,
        rememberMe: value.rememberMe === true
      };
    } catch {
      return initialValue;
    }
  },
  setItem(key: string, value: PendingMfa | null): void {
    try {
      if (value) {
        sessionStorage.setItem(key, JSON.stringify(value));
        return;
      }
      sessionStorage.removeItem(key);
    } catch {
      return;
    }
  },
  removeItem(key: string): void {
    try {
      sessionStorage.removeItem(key);
    } catch {
      return;
    }
  }
};

export const sessionAtom = atom<BrainIdSession | null>(null);
export const pendingMfaAtom = atomWithStorage<PendingMfa | null>(
  PENDING_MFA_KEY,
  null,
  pendingMfaStorage,
  { getOnInit: true }
);

type SessionState = {
  session: BrainIdSession | null;
  pendingMfa: PendingMfa | null;
  setSession: (session: BrainIdSession) => void;
  setPendingMfa: (pending: PendingMfa) => void;
  clear: () => void;
};

export function useSession(): SessionState {
  const [session, setSessionState] = useAtom(sessionAtom);
  const [pendingMfa, setPendingMfaState] = useAtom(pendingMfaAtom);

  return useMemo(
    () => ({
      session,
      pendingMfa,
      setSession: (next) => {
        setSessionState(next);
        setPendingMfaState(null);
      },
      setPendingMfa: (next) => setPendingMfaState(next),
      clear: () => {
        authClient.clear();
        setSessionState(null);
        setPendingMfaState(null);
        getSessionChannel()?.postMessage('cleared');
      }
    }),
    [pendingMfa, session, setPendingMfaState, setSessionState]
  );
}

export function useSessionSync(): void {
  const setSessionState = useSetAtom(sessionAtom);
  const setPendingMfaState = useSetAtom(pendingMfaAtom);

  useEffect(() => {
    const channel = getSessionChannel();
    if (!channel) {
      return undefined;
    }
    const onMessage = (event: MessageEvent) => {
      if (event.data !== 'cleared') {
        return;
      }
      authClient.clear();
      setSessionState(null);
      setPendingMfaState(null);
    };
    channel.addEventListener('message', onMessage);
    return () => channel.removeEventListener('message', onMessage);
  }, [setPendingMfaState, setSessionState]);
}
