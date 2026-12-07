import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const sessionsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/tools/sessions',
  component: lazyRouteComponent(() => import('../../modules/tools/sessions'), 'SessionPage')
});

export const sessionPoliciesRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/tools/session-policies',
  component: lazyRouteComponent(
    () => import('../../modules/tools/session-policies'),
    'SessionPolicyPage'
  )
});

export const radiusRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/tools/radius',
  component: lazyRouteComponent(() => import('../../modules/tools/radius'), 'RadiusPage')
});

export const migrationsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/tools/migrations',
  component: lazyRouteComponent(() => import('../../modules/tools/migrations'), 'MigrationPage')
});

export const filesRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/tools/files',
  component: lazyRouteComponent(() => import('../../modules/tools/files'), 'FilesPage')
});

export const scheduleRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/tools/schedule',
  component: lazyRouteComponent(() => import('../../modules/tools/schedule'), 'SchedulePage')
});

export const fileRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/tools/file',
  component: lazyRouteComponent(() => import('../../modules/tools/file'), 'FilePage')
});
