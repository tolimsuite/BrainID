import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const scheduleRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/jobs',
  component: lazyRouteComponent(() => import('../../modules/schedule'), 'SchedulePage')
});
