import { createRoute } from '@tanstack/react-router';

import { IdentityPage } from '../../modules/identity';
import { consoleRoute } from '../console';

export const identityRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/identity',
  component: IdentityPage
});
