import { useEffect, useRef, useState } from 'react';

import { getRouteApi } from '@tanstack/react-router';

import { Button, Skeleton, toast } from '@brainid/share-ui';

import { authClient } from '../../utils/client';
import { useFinishLogin } from '../../hooks/use-finish-login';
import { LoginLayout } from '../../components/login-layout';
import { i18n, useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { takeSocialLoginSearch } from '../../utils/social-login';

const callbackRouteApi = getRouteApi('/passport/callback/$provider');

export function SocialCallbackPage() {
  const { t } = useI18n();
  const { provider } = callbackRouteApi.useParams();
  const search = callbackRouteApi.useSearch();
  const finishLogin = useFinishLogin();
  const started = useRef(false);
  const [failed, setFailed] = useState(false);
  const [retrySearch] = useState(() => takeSocialLoginSearch() ?? '');

  useEffect(() => {
    if (started.current) {
      return;
    }
    started.current = true;

    authClient
      .socialCallback(provider, search)
      .then((session) => {
        finishLogin(session, retrySearch || undefined);
      })
      .catch((socialError) => {
        setFailed(true);
        toast.error(describeError(socialError, i18n.t('login.socialFailed')), {
          id: 'social-callback'
        });
      });
  }, [finishLogin, search, provider, retrySearch]);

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
              variant="brand"
              className="w-full"
              onClick={() => window.location.assign(`/login${retrySearch}`)}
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
