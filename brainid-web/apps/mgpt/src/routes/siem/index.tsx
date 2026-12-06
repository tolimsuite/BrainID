import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const siemRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/siem',
  component: lazyRouteComponent(() => import('../../modules/siem'), 'SiemPage')
});
