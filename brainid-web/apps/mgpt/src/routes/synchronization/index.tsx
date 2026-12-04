import { createRoute } from '@tanstack/react-router';

import { SynchronizationPage } from '../../modules/synchronization';
import { consoleRoute } from '../console';

export const synchronizationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/synchronization',
  component: SynchronizationPage
});
