import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const loginHandoffRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/handoff',
  validateSearch: looseSearch,
  component: lazyRouteComponent(() => import('../../modules/login-handoff'), 'LoginHandoffPage')
});
