import { createRoute } from '@tanstack/react-router';

import { MfaPage } from '../../modules/mfa';
import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const mfaRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/mfa',
  validateSearch: looseSearch,
  component: MfaPage
});
