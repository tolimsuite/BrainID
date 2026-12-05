import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const organizationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/organizations',
  component: lazyRouteComponent(() => import('../../modules/organization'), 'OrganizationPage')
});
