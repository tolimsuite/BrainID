import { useEffect, useRef, useState } from 'react';

import { getRouteApi, useNavigate } from '@tanstack/react-router';

import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { Button, toast } from '@brainid/share-ui';

import { Brand } from '../../../components/brand';
import { LocaleButton } from '../../../components/locale-button';
import { useSession } from '../../../context/session';
import { i18n, useI18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { describeError } from '../../../utils/errors';

const callbackRouteApi = getRouteApi('/login/callback');

export function LoginCallbackPage() {
  const { t } = useI18n();
  const { congress } = callbackRouteApi.useSearch();
  const { setSession } = useSession();
  const navigate = useNavigate();
  const started = useRef(false);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (started.current) {
      return;
    }
    started.current = true;

    if (!congress) {
      const existing = authClient.session();
      if (existing && existing.expiresAt > Date.now()) {
        setSession(existing);
        void navigate({ to: '/dashboard', replace: true });
        return;
      }
      setFailed(true);
      toast.error(i18n.t('login.callbackMissing'), { id: 'login-callback' });
      return;
    }

    void (async () => {
      try {
        const session = await authClient.loginByCongress(congress, 'MANAGEMENT');
        setSession(session);
        await navigate({ to: '/dashboard', replace: true });
      } catch (error) {
        const local = authClient.session();
        if (local && local.expiresAt > Date.now()) {
          setSession(local);
          await navigate({ to: '/dashboard', replace: true });
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('login.exchangeFailed')), {
          id: 'login-callback',
          duration: 8000
        });
      }
    })();
  }, [congress, navigate, setSession]);

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand />
        <LocaleButton />
      </header>

      <main className="flex flex-1 flex-col items-center justify-center gap-3 px-6 pb-20 text-center">
        {failed ? (
          <>
            <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
              <CircleAlertIcon className="size-6" />
            </span>
            <p className="max-w-sm text-sm text-muted-foreground">{t('login.exchangeFailed')}</p>
            <Button
              type="button"
              className="mt-2 bg-brand px-8 text-brand-foreground hover:bg-brand/90"
              onClick={() => void navigate({ to: '/login', replace: true })}
            >
              {t('login.retry')}
            </Button>
          </>
        ) : (
          <>
            <Loader2Icon className="size-6 animate-spin text-muted-foreground" />
            <p className="text-sm text-muted-foreground">{t('login.exchanging')}</p>
          </>
        )}
      </main>
    </div>
  );
}
