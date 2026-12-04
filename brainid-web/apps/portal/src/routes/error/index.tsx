import { createRoute } from '@tanstack/react-router';

import { ErrorPage } from '../../modules/error';
import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const errorRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/error',
  validateSearch: looseSearch,
  component: ErrorPage
});
