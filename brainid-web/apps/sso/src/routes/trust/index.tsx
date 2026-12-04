import { createRoute } from '@tanstack/react-router';

import { TrustPage } from '../../modules/trust';
import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const trustRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/trust',
  validateSearch: looseSearch,
  component: TrustPage
});
