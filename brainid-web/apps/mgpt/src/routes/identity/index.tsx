import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const identityRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/identity',
  component: lazyRouteComponent(() => import('../../modules/identity'), 'IdentityPage')
});
