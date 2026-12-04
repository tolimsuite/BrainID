import { createRoute } from '@tanstack/react-router';

import { SessionPage } from '../../modules/session';
import { consoleRoute } from '../console';

export const sessionRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/sessions',
  component: SessionPage
});
