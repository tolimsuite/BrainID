import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const applicationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/applications',
  component: lazyRouteComponent(() => import('../../modules/application'), 'ApplicationPage')
});
