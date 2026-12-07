import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../../root';
import { looseSearch } from '../../search';

export const loginCallbackRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/callback',
  validateSearch: looseSearch,
  component: lazyRouteComponent(
    () => import('../../../modules/login/callback'),
    'LoginCallbackPage'
  )
});
