import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const accessRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/access',
  component: lazyRouteComponent(() => import('../../modules/access'), 'AccessPage')
});
