import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const sessionRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/sessions',
  component: lazyRouteComponent(() => import('../../modules/session'), 'SessionPage')
});
