import { useEffect, useRef, useState } from 'react';

import { getRouteApi, useNavigate } from '@tanstack/react-router';

import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { Button, toast } from '@brainid/share-ui';

import { Brand } from '../../../../components/brand';
import { useSession } from '../../../../context/session';
import { i18n, useI18n } from '../../../../i18n';
import { describeError } from '../../../../utils/errors';
import {
  buildImpersonationSession,
  consumeImpersonationTicket,
  storeImpersonationSession
} from '../../../../utils/impersonation';

const impersonateRouteApi = getRouteApi('/impersonate');

export function ImpersonatePage() {
  const { t } = useI18n();
  const { ticket } = impersonateRouteApi.useSearch();
  const { setSession } = useSession();
  const navigate = useNavigate();
  const started = useRef(false);
  const [failed, setFailed] = useState(false);
  const [reason, setReason] = useState('');

  useEffect(() => {
    if (started.current) {
      return;
    }
    started.current = true;

    if (!ticket) {
      const message = t('impersonation.missingTicket');
      setFailed(true);
      setReason(message);
      toast.error(message, { id: 'impersonation' });
      return;
    }

    void (async () => {
      try {
        const consumption = await consumeImpersonationTicket(ticket);
        const session = buildImpersonationSession(consumption);
        storeImpersonationSession(session);
        setSession(session);
        void navigate({ to: '/home/dashboard', replace: true });
      } catch (error) {
        const message = describeError(error, i18n.t('impersonation.failed'));
        setFailed(true);
        setReason(message);
        toast.error(message, { id: 'impersonation', duration: 8000 });
      }
    })();
  }, [navigate, setSession, t, ticket]);

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand />
      </header>

      <main className="flex flex-1 items-start justify-center px-6 pb-20">
        <div className="flex w-full max-w-sm flex-col items-center gap-3 rounded-xl border border-border bg-card p-8 text-center shadow-sm">
          {failed ? (
            <>
              <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
                <CircleAlertIcon className="size-6" />
              </span>
              <p className="text-sm font-medium">{t('impersonation.title')}</p>
              <p className="text-xs text-muted-foreground">{reason}</p>
              <div className="mt-2 flex w-full flex-col gap-2">
                <Button type="button" variant="outline" onClick={() => window.location.reload()}>
                  {t('common.retry')}
                </Button>
                <Button type="button" variant="ghost" onClick={() => window.close()}>
                  {t('impersonation.close')}
                </Button>
              </div>
            </>
          ) : (
            <>
              <Loader2Icon className="size-6 animate-spin text-muted-foreground" />
              <p className="text-sm font-medium">{t('impersonation.title')}</p>
              <p className="text-xs text-muted-foreground">{t('impersonation.processing')}</p>
            </>
          )}
        </div>
      </main>
    </div>
  );
}
