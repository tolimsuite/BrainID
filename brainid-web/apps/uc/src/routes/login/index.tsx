import { createRoute } from '@tanstack/react-router';

import { LoginPage } from '../../modules/login';
import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const loginRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login',
  validateSearch: looseSearch,
  component: LoginPage
});
