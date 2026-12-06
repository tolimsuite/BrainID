import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';

export const appPasswordRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/app-password',
  component: lazyRouteComponent(() => import('../../modules/app-password'), 'AppPasswordPage')
});
