import { useAuth } from '@brainid/site-authentication/react';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageLoading, SessionUnavailable } from '@brainid/site-ui';
import type { CurrentUserResult } from '@brainid/api-client';
import { history } from '@@/core/history';
import { useEffect, useState, useSyncExternalStore } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { SESSION_STATUS } from '../constant';
import { fetchSessionStatus } from '../requests';
import { RESET_PASSWORD_PATH } from '../utils/redirect';

interface SessionStatusCheck {
  currentUser: CurrentUserResult;
  pathname: string;
  result: 'ok' | 'error';
  status?: string;
}

export const RouteGuard = ({ children }: Readonly<{ children: ReactNode }>): ReactElement => {
  const { currentUser, loading, refresh, sessionError } = useAuth();
  const t = useTranslation();
  const pathname = useSyncExternalStore(
    (onStoreChange) => history.listen(onStoreChange),
    () => history.location.pathname
  );
  const isForbiddenPage = pathname === '/403';
  const [retrying, setRetrying] = useState(false);
  const [statusCheck, setStatusCheck] = useState<SessionStatusCheck>();
  const [statusCheckAttempt, setStatusCheckAttempt] = useState(0);

  useEffect(() => {
    if (isForbiddenPage || loading || currentUser !== undefined || sessionError !== undefined) {
      return;
    }
    window.location.assign('/oauth2/authorization/portal');
  }, [currentUser, isForbiddenPage, loading, sessionError]);

  useEffect(() => {
    if (loading || currentUser === undefined) {
      return undefined;
    }
    let active = true;
    setStatusCheck(undefined);
    void fetchSessionStatus()
      .then((status) => {
        if (!active) {
          return;
        }
        if (status === undefined) {
          setStatusCheck({ currentUser, pathname, result: 'error' });
          return;
        }
        setStatusCheck({ currentUser, pathname, result: 'ok', status: status.status });
        if (
          status.status === SESSION_STATUS.REQUIRE_RESET_PASSWORD &&
          pathname !== RESET_PASSWORD_PATH
        ) {
          history.replace(RESET_PASSWORD_PATH);
        }
      })
      .catch(() => {
        if (active) {
          setStatusCheck({ currentUser, pathname, result: 'error' });
        }
      });
    return () => {
      active = false;
    };
  }, [currentUser, loading, pathname, statusCheckAttempt]);

  if (isForbiddenPage) {
    return <>{children}</>;
  }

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

  const currentStatusCheck =
    statusCheck?.currentUser === currentUser && statusCheck?.pathname === pathname
      ? statusCheck
      : undefined;

  if (currentStatusCheck === undefined) {
    return <PageLoading />;
  }

  if (currentStatusCheck.result === 'error') {
    return (
      <SessionUnavailable
        title={t('error.title')}
        description={t('error.description')}
        retryLabel={t('error.retry')}
        onRetry={() => setStatusCheckAttempt((attempt) => attempt + 1)}
      />
    );
  }

  if (
    currentStatusCheck.status === SESSION_STATUS.REQUIRE_RESET_PASSWORD &&
    pathname !== RESET_PASSWORD_PATH
  ) {
    return <PageLoading />;
  }

  return <>{children}</>;
};

export default RouteGuard;
