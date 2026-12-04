import { createRoute } from '@tanstack/react-router';

import { HistoryPage } from '../../modules/history';
import { consoleRoute } from '../console';

export const historyRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/history',
  component: HistoryPage
});
