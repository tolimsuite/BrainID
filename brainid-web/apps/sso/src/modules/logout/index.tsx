import { useEffect, useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { Button, Skeleton } from '@brainid/share-ui';
import { CircleAlertIcon, CircleCheckIcon, Loader2Icon } from 'lucide-react';

import { authClient } from '../../utils/client';
import { useSession } from '../../context/session';
import { StatusLayout } from '../../components/status-layout';
import { useI18n } from '../../i18n';
import { portalHomeUrl } from '../../utils/portal';

type LogoutStatus = 'processing' | 'done' | 'failed';

export function LogoutPage() {
  const { t } = useI18n();
  const { clear } = useSession();
  const navigate = useNavigate();
  const [status, setStatus] = useState<LogoutStatus>('processing');
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    setStatus('processing');
    void (async () => {
      try {
        await authClient.logout();
        if (active) {
          clear();
          setStatus('done');
          const target = new URL(portalHomeUrl());
          target.searchParams.set('signedOut', '1');
          window.location.assign(target.toString());
        }
      } catch {
        if (active) {
          clear();
          setStatus('failed');
        }
      }
    })();
    return () => {
      active = false;
    };
  }, [attempt, clear]);

  return (
    <StatusLayout>
      {status === 'done' ? (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
            <CircleCheckIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('logout.done')}</h1>
            <p className="text-sm text-muted-foreground">{t('logout.subtitle')}</p>
          </div>
          <Button
            className="mt-2 bg-brand px-8 text-brand-foreground hover:bg-brand/90"
            onClick={() => navigate({ to: '/login', replace: true })}
          >
            {t('logout.back')}
          </Button>
        </div>
      ) : status === 'failed' ? (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
            <CircleAlertIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('logout.failedTitle')}</h1>
            <p className="text-sm text-muted-foreground">{t('logout.failed')}</p>
          </div>
          <div className="mt-2 flex flex-col gap-2 sm:flex-row">
            <Button
              className="bg-brand px-6 text-brand-foreground hover:bg-brand/90"
              onClick={() => setAttempt((value) => value + 1)}
            >
              {t('logout.retry')}
            </Button>
            <Button variant="outline" onClick={() => navigate({ to: '/login', replace: true })}>
              {t('logout.back')}
            </Button>
          </div>
        </div>
      ) : (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-muted text-muted-foreground">
            <Loader2Icon className="size-6 animate-spin" />
          </span>
          <p className="text-sm text-muted-foreground">{t('logout.processing')}</p>
          <Skeleton className="h-9 w-full" />
        </div>
      )}
    </StatusLayout>
  );
}
