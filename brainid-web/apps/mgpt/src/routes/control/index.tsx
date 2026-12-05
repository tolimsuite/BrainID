import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const groupMemberRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/group-members',
  component: lazyRouteComponent(() => import('../../modules/group-member'), 'GroupMemberPage')
});

export const connectorRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/connectors',
  component: lazyRouteComponent(() => import('../../modules/connector'), 'ConnectorPage')
});

export const socialServiceRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/social',
  component: lazyRouteComponent(() => import('../../modules/social-service'), 'SocialServicePage')
});

export const ldapRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/ldap',
  component: lazyRouteComponent(() => import('../../modules/ldap'), 'LdapPage')
});

export const emailRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/email',
  component: lazyRouteComponent(() => import('../../modules/email-settings'), 'EmailSettingsPage')
});

export const smsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/sms',
  component: lazyRouteComponent(() => import('../../modules/sms-settings'), 'SmsSettingsPage')
});

export const passwordPolicyRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/password-policy',
  component: lazyRouteComponent(() => import('../../modules/password-policy'), 'PasswordPolicyPage')
});

export const loginLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/login',
  component: lazyRouteComponent(() => import('../../modules/history/login'), 'LoginLogsPage')
});

export const accessLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/access',
  component: lazyRouteComponent(() => import('../../modules/history/access'), 'AccessLogsPage')
});

export const synchronizerLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/synchronizer',
  component: lazyRouteComponent(() => import('../../modules/history/synchronizer'), 'SynchronizerLogsPage')
});

export const connectorLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/connector',
  component: lazyRouteComponent(() => import('../../modules/history/connector'), 'ConnectorLogsPage')
});

export const systemLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/system',
  component: lazyRouteComponent(() => import('../../modules/history/system'), 'SystemLogsPage')
});
