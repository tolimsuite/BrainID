import { createRoute } from '@tanstack/react-router';

import { ConfigurationPage } from '../../modules/config';
import { consoleRoute } from '../console';

export const configRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/settings',
  component: ConfigurationPage
});
