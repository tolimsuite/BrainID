import { useEffect, useRef, useState } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { Button, Skeleton, toast } from '@brainid/share-ui';
import { CircleCheckIcon, Loader2Icon } from 'lucide-react';

import { authClient } from '../../utils/client';
import { useSession } from '../../context/session';
import { StatusLayout } from '../../components/status-layout';
import { i18n, useI18n } from '../../i18n';

export function LogoutPage() {
  const { t } = useI18n();
  const { session, clear } = useSession();
  const navigate = useNavigate();
  const started = useRef(false);
  const [done, setDone] = useState(false);

  useEffect(() => {
    if (started.current) {
      return;
    }
    started.current = true;

    void (async () => {
      let failed = false;
      if (session) {
        try {
          await authClient.logout();
        } catch {
          failed = true;
        }
      }
      clear();
      if (failed) {
        toast.error(i18n.t('logout.failed'), { id: 'logout-error', duration: 8000 });
      }
      setDone(true);
    })();
  }, [clear, session]);

  return (
    <StatusLayout>
      {done ? (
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
