import { createRoute } from '@tanstack/react-router';

import { SocialCallbackPage } from '../../modules/social-callback';
import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const socialCallbackRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/passport/callback/$provider',
  validateSearch: looseSearch,
  component: SocialCallbackPage
});
