import { createRoute } from '@tanstack/react-router';

import { OauthApprovePage } from '../../modules/oauth-approve';
import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const oauthApproveRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/oauth2/approve',
  validateSearch: looseSearch,
  component: OauthApprovePage
});
