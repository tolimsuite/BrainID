import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const userTagRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/tags',
  component: lazyRouteComponent(() => import('../../modules/user-tag'), 'UserTagPage')
});
