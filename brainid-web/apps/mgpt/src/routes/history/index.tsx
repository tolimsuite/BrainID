import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const historyRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/history',
  component: lazyRouteComponent(() => import('../../modules/history'), 'HistoryPage')
});
