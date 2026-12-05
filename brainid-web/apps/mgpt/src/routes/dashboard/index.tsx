import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const dashboardRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/dashboard',
  component: lazyRouteComponent(() => import('../../modules/dashboard'), 'DashboardPage')
});
