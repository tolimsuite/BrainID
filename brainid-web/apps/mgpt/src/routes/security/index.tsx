import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const riskRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/security/risk',
  component: lazyRouteComponent(() => import('../../modules/security/risk'), 'RiskPage')
});

export const privacyRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/security/privacy',
  component: lazyRouteComponent(() => import('../../modules/security/privacy'), 'PrivacyPage')
});

export const securityDashboardRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/security/dashboard',
  component: lazyRouteComponent(
    () => import('../../modules/security/dashboard'),
    'SecurityDashboardPage'
  )
});
