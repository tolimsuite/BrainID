import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';

export const socialsRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/socials',
  component: lazyRouteComponent(() => import('../../modules/socials'), 'SocialsPage')
});
