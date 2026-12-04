import { createRoute } from '@tanstack/react-router';

import { GroupPage } from '../../modules/group';
import { consoleRoute } from '../console';

export const groupRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/groups',
  component: GroupPage
});
