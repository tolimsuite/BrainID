import { createRoute } from '@tanstack/react-router';

import { LoginCallbackPage } from '../../../modules/login/callback';
import { rootRoute } from '../../root';
import { looseSearch } from '../../search';

export const loginCallbackRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/callback',
  validateSearch: looseSearch,
  component: LoginCallbackPage
});
