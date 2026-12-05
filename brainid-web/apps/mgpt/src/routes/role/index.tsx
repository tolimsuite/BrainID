import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const roleRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/roles',
  component: lazyRouteComponent(() => import('../../modules/role'), 'RolePage')
});
