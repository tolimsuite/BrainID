import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const permissionRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/permissions',
  component: lazyRouteComponent(() => import('../../modules/permission'), 'PermissionPage')
});
