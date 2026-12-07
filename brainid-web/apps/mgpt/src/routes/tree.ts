import {
  reviewsRoute,
  authorizationRoute,
  permissionTemplatesRoute,
  permissionsRoute,
  rolesRoute,
  socialRoute,
  specialAccessRoute
} from './access';
import {
  accessLogsRoute,
  auditEventsRoute,
  connectorLogsRoute,
  loginLogsRoute,
  logsRoute,
  synchronizerLogsRoute,
  systemLogsRoute
} from './audit';
import {
  applicationSettingsRoute,
  applicationsRoute,
  federationRoute,
  resourcesRoute,
  signingKeysRoute
} from './authentication';
import {
  configurationRoute,
  connectorsRoute,
  emailRoute,
  ldapRoute,
  notificationsRoute,
  passwordPolicyRoute,
  siemRoute,
  smsRoute,
  syncAdvancedRoute,
  synchronizersRoute
} from './configuration';
import { consoleRoute } from './console';
import { errorRoute } from './error';
import { aboutRoute, appListRoute, dashboardRoute, quickActionsRoute } from './home';
import { impersonateRoute } from './impersonate';
import { indexRoute } from './index';
import { loginRoute } from './login';
import { loginCallbackRoute } from './login/callback';
import { rootRoute } from './root';
import { privacyRoute, riskRoute, securityDashboardRoute } from './security';
import {
  fileRoute,
  filesRoute,
  migrationsRoute,
  radiusRoute,
  scheduleRoute,
  sessionPoliciesRoute,
  sessionsRoute
} from './tools';
import {
  groupMembersRoute,
  groupsRoute,
  invitationsRoute,
  organizationCreateRoute,
  organizationEditRoute,
  organizationsRoute,
  tagsRoute,
  userCreateRoute,
  userEditRoute,
  userLifecycleRoute,
  usersRoute
} from './users';

export const routeTree = rootRoute.addChildren([
  indexRoute,
  loginRoute,
  loginCallbackRoute,
  impersonateRoute,
  errorRoute,
  consoleRoute.addChildren([
    dashboardRoute,
    quickActionsRoute,
    appListRoute,
    aboutRoute,

    organizationsRoute,
    organizationCreateRoute,
    organizationEditRoute,
    usersRoute,
    userCreateRoute,
    userEditRoute,
    groupsRoute,
    groupMembersRoute,
    tagsRoute,
    userLifecycleRoute,
    invitationsRoute,

    applicationsRoute,
    applicationSettingsRoute,
    federationRoute,
    resourcesRoute,
    signingKeysRoute,

    rolesRoute,
    permissionsRoute,
    permissionTemplatesRoute,
    authorizationRoute,
    reviewsRoute,
    socialRoute,
    specialAccessRoute,

    riskRoute,
    privacyRoute,
    securityDashboardRoute,

    sessionsRoute,
    sessionPoliciesRoute,
    radiusRoute,
    migrationsRoute,
    filesRoute,
    scheduleRoute,
    fileRoute,

    configurationRoute,
    connectorsRoute,
    synchronizersRoute,
    syncAdvancedRoute,
    ldapRoute,
    emailRoute,
    smsRoute,
    notificationsRoute,
    passwordPolicyRoute,
    siemRoute,

    logsRoute,
    loginLogsRoute,
    accessLogsRoute,
    synchronizerLogsRoute,
    connectorLogsRoute,
    systemLogsRoute,
    auditEventsRoute
  ])
]);
