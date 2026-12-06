import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const socialCallbackRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/passport/callback/$provider',
  validateSearch: looseSearch,
  component: lazyRouteComponent(() => import('../../modules/social-callback'), 'SocialCallbackPage')
});
