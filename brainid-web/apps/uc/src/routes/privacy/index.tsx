import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';

export const privacyRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/privacy',
  component: lazyRouteComponent(() => import('../../modules/privacy'), 'PrivacyPage')
});
