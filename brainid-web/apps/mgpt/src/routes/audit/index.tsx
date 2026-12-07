import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const logsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/audit/logs',
  component: lazyRouteComponent(() => import('../../modules/audit/logs'), 'HistoryPage')
});

export const loginLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/audit/logs/login',
  component: lazyRouteComponent(() => import('../../modules/audit/logs/login'), 'LoginLogsPage')
});

export const accessLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/audit/logs/access',
  component: lazyRouteComponent(() => import('../../modules/audit/logs/access'), 'AccessLogsPage')
});

export const synchronizerLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/audit/logs/synchronizer',
  component: lazyRouteComponent(
    () => import('../../modules/audit/logs/synchronizer'),
    'SynchronizerLogsPage'
  )
});

export const connectorLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/audit/logs/connector',
  component: lazyRouteComponent(
    () => import('../../modules/audit/logs/connector'),
    'ConnectorLogsPage'
  )
});

export const systemLogsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/audit/logs/system',
  component: lazyRouteComponent(() => import('../../modules/audit/logs/system'), 'SystemLogsPage')
});

export const auditEventsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/audit/events',
  component: lazyRouteComponent(() => import('../../modules/audit/events'), 'AuditPage')
});
