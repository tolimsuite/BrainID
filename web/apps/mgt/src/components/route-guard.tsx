import { useAuth } from '@brainid/site-authentication/react';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageLoading, SessionUnavailable } from '@brainid/site-ui';
import type { CurrentUserResult } from '@brainid/api-client';
import { history } from '@@/core/history';
import { useEffect, useState, useSyncExternalStore } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { SESSION_STATUS } from '../constant';
import { hasRoutePermission, resolveRoutePermission } from '../layouts/menu';
import { ForbiddenPage } from '../modules/error';
import { fetchSessionStatus } from '../requests';
import { RESET_PASSWORD_PATH } from '../utils/redirect';
import { useAdministratorPermission } from './administrator-permission';

interface SessionStatusCheck {
  currentUser: CurrentUserResult;
  result: 'ok' | 'error';
  status?: string;
}

export const RouteGuard = ({ children }: Readonly<{ children: ReactNode }>): ReactElement => {
  const { currentUser, loading, refresh, sessionError } = useAuth();
  const { hasPermission, loading: permissionLoading } = useAdministratorPermission();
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
    window.location.assign('/oauth2/authorization/mgt');
  }, [currentUser, isForbiddenPage, loading, sessionError]);

  useEffect(() => {
    if (loading || currentUser === undefined) {
      return undefined;
    }
    let active = true;
    void fetchSessionStatus()
      .then((status) => {
        if (!active) {
          return;
        }
        if (status === undefined) {
          setStatusCheck({ currentUser, result: 'error' });
          return;
        }
        setStatusCheck({ currentUser, result: 'ok', status: status.status });
        if (
          status.status === SESSION_STATUS.REQUIRE_RESET_PASSWORD &&
          pathname !== RESET_PASSWORD_PATH
        ) {
          history.replace(RESET_PASSWORD_PATH);
        }
      })
      .catch(() => {
        if (active) {
          setStatusCheck({ currentUser, result: 'error' });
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

  const currentStatusCheck = statusCheck?.currentUser === currentUser ? statusCheck : undefined;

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

  const requiredPermission = resolveRoutePermission(pathname);
  if (requiredPermission && pathname !== RESET_PASSWORD_PATH) {
    if (permissionLoading) {
      return <PageLoading />;
    }
    if (!hasRoutePermission(requiredPermission, hasPermission)) {
      return <ForbiddenPage />;
    }
  }

  return <>{children}</>;
};

export default RouteGuard;
