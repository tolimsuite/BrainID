import { useEffect, useRef, useState } from 'react';

import { getRouteApi } from '@tanstack/react-router';

import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { Button, toast } from '@brainid/share-ui';

import { Brand } from '../../../../components/brand';
import { LocaleButton } from '../../../../components/locale-button';
import { useSession } from '../../../../context/session';
import { useI18n } from '../../../../i18n';
import { authClient } from '../../../../utils/client';
import { describeError } from '../../../../utils/errors';

const loginCallbackRouteApi = getRouteApi('/login/callback');

function safeRedirect(value: string | undefined): string {
  return value && value.startsWith('/') && !value.startsWith('//') ? value : '/home/dashboard';
}

export function LoginCallbackPage() {
  const { t } = useI18n();
  const { congress, redirect } = loginCallbackRouteApi.useSearch();
  const { setSession } = useSession();
  const [attempt, setAttempt] = useState(0);
  const [failed, setFailed] = useState(false);
  const startedAttempt = useRef(-1);

  useEffect(() => {
    if (startedAttempt.current === attempt) {
      return;
    }
    startedAttempt.current = attempt;
    setFailed(false);

    const target = safeRedirect(redirect);
    if (!congress) {
      const local = authClient.session();
      if (local && local.expiresAt > Date.now()) {
        setSession(local);
        window.location.replace(target);
        return;
      }
      setFailed(true);
      toast.error(t('login.callback.missingTicket'), { id: 'login-callback', duration: 8000 });
      return;
    }

    void (async () => {
      try {
        const session = await authClient.loginByCongress(congress, 'MANAGEMENT');
        setSession(session);
        window.location.replace(target);
      } catch (error) {
        const local = authClient.session();
        if (local && local.expiresAt > Date.now()) {
          setSession(local);
          window.location.replace(target);
          return;
        }
        setFailed(true);
        toast.error(describeError(error, t('login.callback.failed')), {
          id: 'login-callback',
          duration: 8000
        });
      }
    })();
  }, [attempt, congress, redirect, setSession, t]);

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand />
        <LocaleButton />
      </header>

      <main className="flex flex-1 items-start justify-center px-6 pb-20">
        <div className="flex w-full max-w-sm flex-col items-center gap-3 rounded-xl border border-border bg-card p-8 text-center shadow-sm">
          {failed ? (
            <>
              <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
                <CircleAlertIcon className="size-6" />
              </span>
              <h1 className="text-lg font-semibold">{t('login.callback.title')}</h1>
              <p className="text-sm text-muted-foreground">
                {congress ? t('login.callback.failed') : t('login.callback.missingTicket')}
              </p>
              <Button
                type="button"
                variant="brand"
                className="mt-2 w-full"
                onClick={() => setAttempt((value) => value + 1)}
              >
                {t('login.callback.retry')}
              </Button>
              <Button
                type="button"
                variant="ghost"
                className="w-full"
                onClick={() => window.location.replace('/login')}
              >
                {t('login.callback.backToLogin')}
              </Button>
            </>
          ) : (
            <>
              <Loader2Icon className="size-6 animate-spin text-muted-foreground" />
              <h1 className="text-lg font-semibold">{t('login.callback.title')}</h1>
              <p className="text-sm text-muted-foreground">{t('login.callback.processing')}</p>
            </>
          )}
        </div>
      </main>
    </div>
  );
}
