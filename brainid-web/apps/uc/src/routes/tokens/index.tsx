import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';

export const tokensRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/tokens',
  component: lazyRouteComponent(() => import('../../modules/tokens'), 'TokensPage')
});
