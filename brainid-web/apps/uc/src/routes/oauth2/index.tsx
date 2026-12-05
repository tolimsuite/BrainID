import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const oauthApproveRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/oauth2/approve',
  validateSearch: looseSearch,
  component: lazyRouteComponent(() => import('../../modules/oauth-approve'), 'OauthApprovePage')
});
