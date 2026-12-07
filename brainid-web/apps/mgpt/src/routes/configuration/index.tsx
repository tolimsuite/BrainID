import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const configurationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/system',
  component: lazyRouteComponent(
    () => import('../../modules/configuration/system'),
    'ConfigurationPage'
  )
});

export const connectorsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/connectors',
  component: lazyRouteComponent(
    () => import('../../modules/configuration/connectors'),
    'ConnectorPage'
  )
});

export const synchronizersRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/synchronizers',
  component: lazyRouteComponent(
    () => import('../../modules/configuration/synchronizers'),
    'SynchronizationPage'
  )
});

export const syncAdvancedRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/sync-advanced',
  component: lazyRouteComponent(
    () => import('../../modules/configuration/sync-advanced'),
    'SyncAdminPage'
  )
});

export const ldapRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/ldap',
  component: lazyRouteComponent(() => import('../../modules/configuration/ldap'), 'LdapPage')
});

export const emailRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/email',
  component: lazyRouteComponent(
    () => import('../../modules/configuration/email'),
    'EmailSettingsPage'
  )
});

export const smsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/sms',
  component: lazyRouteComponent(() => import('../../modules/configuration/sms'), 'SmsSettingsPage')
});

export const notificationsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/notifications',
  component: lazyRouteComponent(
    () => import('../../modules/configuration/notifications'),
    'NotificationsPage'
  )
});

export const passwordPolicyRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/password-policy',
  component: lazyRouteComponent(
    () => import('../../modules/configuration/password-policy'),
    'PasswordPolicyPage'
  )
});

export const siemRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/configuration/siem',
  component: lazyRouteComponent(() => import('../../modules/configuration/siem'), 'SiemPage')
});
