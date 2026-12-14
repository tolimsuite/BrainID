import { useAuth } from '@brainid/site-authentication/react';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageLoading, SessionUnavailable } from '@brainid/site-ui';
import { history } from '@@/core/history';
import { useEffect, useState } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { SESSION_STATUS } from '../constant';
import { fetchSessionStatus } from '../requests';
import { RESET_PASSWORD_PATH } from '../utils/redirect';

export const RouteGuard = ({ children }: Readonly<{ children: ReactNode }>): ReactElement => {
  const { currentUser, loading, refresh, sessionError } = useAuth();
  const t = useTranslation();
  const [retrying, setRetrying] = useState(false);

  useEffect(() => {
    if (loading || currentUser !== undefined || sessionError !== undefined) {
      return;
    }
    window.location.assign('/oauth2/authorization/portal');
  }, [currentUser, loading, sessionError]);

  useEffect(() => {
    if (loading || currentUser === undefined) {
      return undefined;
    }
    let active = true;
    void fetchSessionStatus()
      .then((status) => {
        if (
          active &&
          status?.status === SESSION_STATUS.REQUIRE_RESET_PASSWORD &&
          history.location.pathname !== RESET_PASSWORD_PATH
        ) {
          history.replace(RESET_PASSWORD_PATH);
        }
      })
      // A failed status check only skips the forced redirect; the page itself still guards.
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, [currentUser, loading]);

  if (loading) {
    return <PageLoading />;
  }

  if (currentUser === undefined && sessionError !== undefined) {
    return (
      <SessionUnavailable
        title={t('error.title')}
        description={t('error.description')}
        retryLabel={t('error.retry')}
        retrying={retrying}
        onRetry={() => {
          setRetrying(true);
          void refresh()
            .catch(() => undefined)
            .finally(() => setRetrying(false));
        }}
      />
    );
  }

  if (currentUser === undefined) {
    return <PageLoading />;
  }

  return <>{children}</>;
};

export default RouteGuard;
