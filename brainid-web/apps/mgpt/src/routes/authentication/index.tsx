import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const applicationsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/authentication/applications',
  component: lazyRouteComponent(
    () => import('../../modules/authentication/applications'),
    'ApplicationPage'
  )
});

export const applicationSettingsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/authentication/application-settings',
  component: lazyRouteComponent(
    () => import('../../modules/authentication/application-settings'),
    'AppAdminPage'
  )
});

export const federationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/authentication/federation',
  component: lazyRouteComponent(
    () => import('../../modules/authentication/federation'),
    'FederationPage'
  )
});

export const resourcesRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/authentication/resources',
  component: lazyRouteComponent(
    () => import('../../modules/authentication/resources'),
    'ResourcesPage'
  )
});

export const signingKeysRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/authentication/keys',
  component: lazyRouteComponent(
    () => import('../../modules/authentication/keys'),
    'SigningKeysPage'
  )
});
