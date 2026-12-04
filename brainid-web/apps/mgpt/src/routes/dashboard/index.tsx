import { createRoute } from '@tanstack/react-router';

import { DashboardPage } from '../../modules/dashboard';
import { consoleRoute } from '../console';

export const dashboardRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/dashboard',
  component: DashboardPage
});
