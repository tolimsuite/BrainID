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
  storageRoute,
  synchronizerLogsRoute,
  systemLogsRoute
} from './control';
import { dashboardRoute } from './dashboard';
import { dataPolicyRoute } from './data-policy';
import { errorRoute } from './error';
import { fileRoute } from './file';
import { groupRoute } from './group';
import { historyRoute } from './history';
import { identityRoute } from './identity';
import { indexRoute } from './index';
import { loginRoute } from './login';
import { loginCallbackRoute } from './login/callback';
import { organizationRoute } from './organization';
import { permissionRoute } from './permission';
import { roleRoute } from './role';
import { rootRoute } from './root';
import { scheduleRoute } from './schedule';
import { sessionRoute } from './session';
import { synchronizationRoute } from './synchronization';

export const routeTree = rootRoute.addChildren([
  indexRoute,
  loginRoute,
  loginCallbackRoute,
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
    dataPolicyRoute,
    accessRoute,
    sessionRoute,
    historyRoute,
    synchronizationRoute,
    connectorRoute,
    fileRoute,
    configRoute,
    storageRoute,
    socialServiceRoute,
    ldapRoute,
    emailRoute,
    smsRoute,
    passwordPolicyRoute,
    loginLogsRoute,
    accessLogsRoute,
    synchronizerLogsRoute,
    connectorLogsRoute,
    systemLogsRoute,
    scheduleRoute
  ])
]);
