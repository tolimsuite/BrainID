import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const rolesRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/access/roles',
  component: lazyRouteComponent(() => import('../../modules/access/roles'), 'RolePage')
});

export const permissionsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/access/permissions',
  component: lazyRouteComponent(() => import('../../modules/access/permissions'), 'PermissionPage')
});

export const permissionTemplatesRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/access/permission-templates',
  component: lazyRouteComponent(
    () => import('../../modules/access/permission-templates'),
    'PermissionTemplatesPage'
  )
});

export const authorizationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/access/authorization',
  component: lazyRouteComponent(
    () => import('../../modules/access/authorization'),
    'AuthorizationPage'
  )
});

export const reviewsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/access/reviews',
  component: lazyRouteComponent(() => import('../../modules/access/reviews'), 'GovernancePage')
});

export const socialRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/access/social',
  component: lazyRouteComponent(() => import('../../modules/access/social'), 'SocialServicePage')
});

export const specialAccessRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/access/special-access',
  component: lazyRouteComponent(() => import('../../modules/access/special-access'), 'AccessPage')
});
