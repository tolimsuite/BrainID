import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const deviceRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/device',
  validateSearch: looseSearch,
  component: lazyRouteComponent(() => import('../../modules/device'), 'DevicePage')
});
