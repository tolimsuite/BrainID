import { useAuth } from '@brainid/site-authentication/react';
import { history } from '@@/core/history';
import { useEffect } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { buildLoginPath } from '../utils/redirect';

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

  return <>{children}</>;
};

export default RouteGuard;
