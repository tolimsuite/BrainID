import { useAuth } from '@brainid/site-authentication/react';
import { history } from '@@/core/history';
import { useEffect } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { SESSION_STATUS } from '../constant';
import { fetchSessionStatus } from '../requests';
import { buildLoginPath, RESET_PASSWORD_PATH } from '../utils/redirect';

export const RouteGuard = ({ children }: Readonly<{ children: ReactNode }>): ReactElement => {
  const { currentUser, loading } = useAuth();

  useEffect(() => {
    const check = (): void => {
      if (loading || currentUser !== undefined) {
        return;
      }
      const { pathname, search } = history.location;
      const loginPath = buildLoginPath(pathname, search);
      if (loginPath) {
        history.replace(loginPath);
      }
    };
    check();
    return history.listen(() => check());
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

  return <>{children}</>;
};

export default RouteGuard;
