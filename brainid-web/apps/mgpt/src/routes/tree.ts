import { accessRoute } from './access';
import { applicationRoute } from './application';
import { configRoute } from './config';
import { consoleRoute } from './console';
import {
  accessLogsRoute,
  connectorLogsRoute,
  connectorRoute,
  emailRoute,
  groupMemberRoute,
  ldapRoute,
  loginLogsRoute,
  passwordPolicyRoute,
  smsRoute,
  socialServiceRoute,
  synchronizerLogsRoute,
  systemLogsRoute
} from './control';
import { dashboardRoute } from './dashboard';
import { errorRoute } from './error';
import { fileRoute } from './file';
import { groupRoute } from './group';
import { historyRoute } from './history';
import { identityRoute } from './identity';
import { impersonateRoute } from './impersonate';
import { indexRoute } from './index';
import { loginRoute } from './login';
import { loginCallbackRoute } from './login/callback';
import { migrationRoute } from './migration';
import { organizationRoute } from './organization';
import { permissionRoute } from './permission';
import { roleRoute } from './role';
import { rootRoute } from './root';
import { scheduleRoute } from './schedule';
import { sessionPolicyRoute } from './session-policy';
import { sessionRoute } from './session';
import { siemRoute } from './siem';
import { synchronizationRoute } from './synchronization';
import { userTagRoute } from './user-tag';

export const routeTree = rootRoute.addChildren([
  indexRoute,
  loginRoute,
  loginCallbackRoute,
  impersonateRoute,
  errorRoute,
  consoleRoute.addChildren([
    dashboardRoute,
    identityRoute,
    organizationRoute,
    groupRoute,
    groupMemberRoute,
    applicationRoute,
    permissionRoute,
    roleRoute,
    accessRoute,
    sessionRoute,
    sessionPolicyRoute,
    userTagRoute,
    historyRoute,
    synchronizationRoute,
    connectorRoute,
    fileRoute,
    configRoute,
    socialServiceRoute,
    ldapRoute,
    emailRoute,
    smsRoute,
    passwordPolicyRoute,
    siemRoute,
    migrationRoute,
    loginLogsRoute,
    accessLogsRoute,
    synchronizerLogsRoute,
    connectorLogsRoute,
    systemLogsRoute,
    scheduleRoute
  ])
]);
