import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const fileRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/files',
  component: lazyRouteComponent(() => import('../../modules/file'), 'FilePage')
});
