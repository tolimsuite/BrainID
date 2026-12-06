import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const migrationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/migrations',
  component: lazyRouteComponent(() => import('../../modules/migration'), 'MigrationPage')
});
