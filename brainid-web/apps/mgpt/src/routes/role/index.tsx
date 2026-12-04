import { createRoute } from '@tanstack/react-router';

import { RolePage } from '../../modules/role';
import { consoleRoute } from '../console';

export const roleRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/roles',
  component: RolePage
});
