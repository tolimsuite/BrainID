import { createRoute } from '@tanstack/react-router';

import { PermissionPage } from '../../modules/permission';
import { consoleRoute } from '../console';

export const permissionRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/permissions',
  component: PermissionPage
});
