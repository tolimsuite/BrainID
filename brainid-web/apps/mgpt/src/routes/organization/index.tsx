import { createRoute } from '@tanstack/react-router';

import { OrganizationPage } from '../../modules/organization';
import { consoleRoute } from '../console';

export const organizationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/organizations',
  component: OrganizationPage
});
