import { useEffect, useRef, useState } from 'react';

import { getRouteApi, useNavigate } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';
import { Button, Skeleton, toast } from '@brainid/share-ui';
import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { authClient } from '../../utils/client';
import { useFinishLogin } from '../../hooks/use-finish-login';
import { AuthShell } from '../../components/auth-shell';
import { LoginSuccess } from '../../components/login-success';
import { i18n, useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';

const trustRouteApi = getRouteApi('/login/trust');

export function TrustPage() {
  const { t } = useI18n();
  const { ticket = '' } = trustRouteApi.useSearch();
  const navigate = useNavigate();
  const finishLogin = useFinishLogin();
  const started = useRef(false);
  const [completed, setCompleted] = useState<BrainIdSession | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (started.current) {
      return;
    }
    started.current = true;

    if (!ticket) {
      setFailed(true);
      toast.error(i18n.t('trust.failed'), { id: 'trust-error' });
      return;
    }

    authClient
      .trust(ticket)
      .then((session) => {
        if (!finishLogin(session)) {
          setCompleted(session);
        }
      })
      .catch((trustError) => {
        setFailed(true);
        toast.error(describeError(trustError, i18n.t('trust.failed')), {
          id: 'trust-error'
        });
      });
  }, [finishLogin, ticket]);

  if (completed) {
    return (
      <AuthShell>
        <LoginSuccess session={completed} />
      </AuthShell>
    );
  }

  return (
    <AuthShell>
      {failed ? (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
            <CircleAlertIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('error.title')}</h1>
            <p className="text-sm text-muted-foreground">{t('trust.failed')}</p>
          </div>
          <Button
            className="mt-2 w-full bg-brand text-brand-foreground hover:bg-brand/90"
            onClick={() => navigate({ to: '/login', replace: true })}
          >
            {t('error.back')}
          </Button>
        </div>
      ) : (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-muted text-muted-foreground">
            <Loader2Icon className="size-6 animate-spin" />
          </span>
          <p className="text-sm text-muted-foreground">{t('trust.processing')}</p>
          <div className="w-full space-y-2">
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
          </div>
        </div>
      )}
    </AuthShell>
  );
}
