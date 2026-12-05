import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const groupRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/groups',
  component: lazyRouteComponent(() => import('../../modules/group'), 'GroupPage')
});
