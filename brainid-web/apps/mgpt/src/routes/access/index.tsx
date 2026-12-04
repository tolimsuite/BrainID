import { createRoute } from '@tanstack/react-router';

import { AccessPage } from '../../modules/access';
import { consoleRoute } from '../console';

export const accessRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/access',
  component: AccessPage
});
