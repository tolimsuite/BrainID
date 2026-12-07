import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const dashboardRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/home/dashboard',
  component: lazyRouteComponent(() => import('../../modules/home/dashboard'), 'DashboardPage')
});

export const quickActionsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/home/quick-actions',
  component: lazyRouteComponent(
    () => import('../../modules/home/quick-actions'),
    'QuickActionsPage'
  )
});

export const appListRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/home/app-list',
  component: lazyRouteComponent(() => import('../../modules/home/app-list'), 'AppListPage')
});

export const aboutRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/home/about',
  component: lazyRouteComponent(() => import('../../modules/home/about'), 'AboutPage')
});
