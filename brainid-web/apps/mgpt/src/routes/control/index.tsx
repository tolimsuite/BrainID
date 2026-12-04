import { createRoute } from '@tanstack/react-router';

import { ConnectorPage } from '../../modules/connector';
import { EmailSettingsPage } from '../../modules/email-settings';
import { GroupMemberPage } from '../../modules/group-member';
import { AccessLogsPage } from '../../modules/history/access';
import { ConnectorLogsPage } from '../../modules/history/connector';
import { LoginLogsPage } from '../../modules/history/login';
import { SynchronizerLogsPage } from '../../modules/history/synchronizer';
import { SystemLogsPage } from '../../modules/history/system';
import { LdapPage } from '../../modules/ldap';
import { PasswordPolicyPage } from '../../modules/password-policy';
import { SmsSettingsPage } from '../../modules/sms-settings';
import { SocialServicePage } from '../../modules/social-service';
import { StoragePage } from '../../modules/storage';
import { consoleRoute } from '../console';

export const groupMemberRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/group-members',
  component: GroupMemberPage
});

export const storageRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/storage',
  component: StoragePage
});

export const connectorRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/connectors',
  component: ConnectorPage
});

export const socialServiceRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/social',
  component: SocialServicePage
});

export const ldapRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/ldap',
  component: LdapPage
});

export const emailRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/email',
  component: EmailSettingsPage
});

export const smsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/sms',
  component: SmsSettingsPage
});

export const passwordPolicyRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings/password-policy',
  component: PasswordPolicyPage
});

export const loginLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/login',
  component: LoginLogsPage
});

export const accessLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/access',
  component: AccessLogsPage
});

export const synchronizerLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/synchronizer',
  component: SynchronizerLogsPage
});

export const connectorLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/connector',
  component: ConnectorLogsPage
});

export const systemLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/logs/system',
  component: SystemLogsPage
});
