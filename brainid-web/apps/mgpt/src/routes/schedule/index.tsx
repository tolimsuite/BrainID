import { createRoute } from '@tanstack/react-router';

import { SchedulePage } from '../../modules/schedule';
import { consoleRoute } from '../console';

export const scheduleRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/jobs',
  component: SchedulePage
});
