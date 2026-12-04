import { createRoute } from '@tanstack/react-router';

import { ApplicationPage } from '../../modules/application';
import { consoleRoute } from '../console';

export const applicationRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/applications',
  component: ApplicationPage
});
