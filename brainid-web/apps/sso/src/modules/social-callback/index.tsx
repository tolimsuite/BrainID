import { useEffect, useRef, useState } from 'react';

import { getRouteApi, useNavigate } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';
import { Button, Skeleton, toast } from '@brainid/share-ui';

import { authClient } from '../../utils/client';
import { useFinishLogin } from '../../hooks/use-finish-login';
import { LoginLayout } from '../../components/login-layout';
import { LoginSuccess } from '../../components/login-success';
import { i18n, useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';

const callbackRouteApi = getRouteApi('/passport/callback/$provider');

export function SocialCallbackPage() {
  const { t } = useI18n();
  const { provider } = callbackRouteApi.useParams();
  const search = callbackRouteApi.useSearch();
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

    authClient
      .socialCallback(provider, search)
      .then((session) => {
        if (!finishLogin(session)) {
          setCompleted(session);
        }
      })
      .catch((socialError) => {
        setFailed(true);
        toast.error(describeError(socialError, i18n.t('login.socialFailed')), {
          id: 'social-callback'
        });
      });
  }, [finishLogin, search, provider]);

  if (completed) {
    return (
      <LoginLayout size="compact">
        <div className="p-8">
          <LoginSuccess session={completed} />
        </div>
      </LoginLayout>
    );
  }

  return (
    <LoginLayout size="compact">
      <div className="space-y-4 p-8 text-center">
        <h1 className="text-xl font-semibold">
          {failed ? t('error.title') : t('login.socialProcessing')}
        </h1>
        {failed ? (
          <>
            <p className="text-sm text-muted-foreground">{t('login.socialFailed')}</p>
            <Button
              type="button"
              className="w-full"
              onClick={() => navigate({ to: '/login', replace: true })}
            >
              {t('error.back')}
            </Button>
          </>
        ) : (
          <>
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
          </>
        )}
      </div>
    </LoginLayout>
  );
}
