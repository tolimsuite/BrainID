import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const synchronizationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/synchronization',
  component: lazyRouteComponent(() => import('../../modules/synchronization'), 'SynchronizationPage')
});
