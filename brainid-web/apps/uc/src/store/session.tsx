import { useEffect, useMemo, type ReactNode } from 'react';

import type { BrainIdSession } from '@brainid/authentication';
import { atom, useAtom, useAtomValue, useSetAtom } from 'jotai';
import { Loader2Icon } from 'lucide-react';

import { useI18n } from '../i18n';
import { authClient } from '../utils/client';

const SIGNED_OUT_PARAM = 'signedOut';
const SIGNED_OUT_STORAGE_KEY = 'brainid.uc.signedOutAt';

const signedOutOnLoad =
  typeof window !== 'undefined' &&
  new URLSearchParams(window.location.search).get(SIGNED_OUT_PARAM) === '1';
const initialSession = typeof window !== 'undefined' ? authClient.session() : null;

export const sessionAtom = atom<BrainIdSession | null>(signedOutOnLoad ? null : initialSession);
export const restoringAtom = atom(
  typeof window !== 'undefined' && !signedOutOnLoad && initialSession === null
);

export function useSession() {
  const [session, setSessionState] = useAtom(sessionAtom);

  return useMemo(
    () => ({
      session,
      setSession: setSessionState,
      clear: () => {
        authClient.clear();
        setSessionState(null);
      }
    }),
    [session, setSessionState]
  );
}

export function SessionBootstrap({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  const restoring = useAtomValue(restoringAtom);
  const setSession = useSetAtom(sessionAtom);
  const setRestoring = useSetAtom(restoringAtom);

  useEffect(() => {
    if (signedOutOnLoad) {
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
      setSession(null);
      setRestoring(false);
      return undefined;
    }

    const existing = authClient.session();
    if (existing) {
      setSession(existing);
      setRestoring(false);
      return undefined;
    }

    let active = true;
    setRestoring(true);
    void authClient
      .restore()
      .then((restored) => {
        if (!active) {
          return;
        }
        if (restored) {
          setSession(restored);
        }
        setRestoring(false);
      })
      .catch(() => {
        if (active) {
          setRestoring(false);
        }
      });
    return () => {
      active = false;
    };
  }, [setRestoring, setSession]);

  useEffect(() => {
    function handleSignedOut(event: StorageEvent) {
      if (event.key !== SIGNED_OUT_STORAGE_KEY) {
        return;
      }
      authClient.clear();
      setSession(null);
    }
    window.addEventListener('storage', handleSignedOut);
    return () => window.removeEventListener('storage', handleSignedOut);
  }, [setSession]);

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

  return <>{children}</>;
}
