import { useAuth } from '@brainid/site-authentication/react';
import { PageLoading } from '@brainid/site-ui';
import { history } from '@@/core/history';
import { useEffect } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { SESSION_STATUS } from '../constant';
import { fetchSessionStatus } from '../requests';
import { RESET_PASSWORD_PATH } from '../utils/redirect';

export const RouteGuard = ({ children }: Readonly<{ children: ReactNode }>): ReactElement => {
  const { currentUser, loading } = useAuth();

  useEffect(() => {
    if (loading || currentUser !== undefined) {
      return;
    }
    window.location.assign('/oauth2/authorization/portal');
  }, [currentUser, loading]);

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

  if (loading || currentUser === undefined) {
    return <PageLoading />;
  }

  return <>{children}</>;
};

export default RouteGuard;
