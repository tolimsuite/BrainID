import { createRoute } from '@tanstack/react-router';

import { LoginHandoffPage } from '../../modules/login-handoff';
import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const loginHandoffRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/handoff',
  validateSearch: looseSearch,
  component: LoginHandoffPage
});
