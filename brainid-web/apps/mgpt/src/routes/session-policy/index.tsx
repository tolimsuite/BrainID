import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const sessionPolicyRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/session-policies',
  component: lazyRouteComponent(() => import('../../modules/session-policy'), 'SessionPolicyPage')
});
