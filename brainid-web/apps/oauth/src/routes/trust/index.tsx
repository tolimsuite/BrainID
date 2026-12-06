import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const trustRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/trust',
  validateSearch: looseSearch,
  component: lazyRouteComponent(() => import('../../modules/trust'), 'TrustPage')
});
