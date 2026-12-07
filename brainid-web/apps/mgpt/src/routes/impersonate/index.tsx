import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const impersonateRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/impersonate',
  validateSearch: looseSearch,
  component: lazyRouteComponent(() => import('../../modules/users/impersonate'), 'ImpersonatePage')
});
