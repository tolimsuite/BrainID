import { useEffect, useRef, useState } from 'react';

import { getRouteApi, useNavigate } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';
import { Button, Skeleton, toast } from '@brainid/share-ui';

import { authClient } from '../auth/client';
import { useFinishLogin } from '../auth/use-finish-login';
import { AuthShell } from '../components/auth-shell';
import { LoginSuccess } from '../components/login-success';
import { i18n, useI18n } from '../i18n';
import { describeError } from '../lib/errors';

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
      <div className="space-y-4">
        {failed ? (
          <>
            <h1 className="text-xl font-semibold">{t('error.title')}</h1>
            <Button className="w-full" onClick={() => navigate({ to: '/login', replace: true })}>
              {t('error.back')}
            </Button>
          </>
        ) : (
          <>
            <p className="text-sm text-muted-foreground">{t('trust.processing')}</p>
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
          </>
        )}
      </div>
    </AuthShell>
  );
}
