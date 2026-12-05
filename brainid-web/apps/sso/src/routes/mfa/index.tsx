import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const mfaRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/mfa',
  validateSearch: looseSearch,
  component: lazyRouteComponent(() => import('../../modules/mfa'), 'MfaPage')
});
