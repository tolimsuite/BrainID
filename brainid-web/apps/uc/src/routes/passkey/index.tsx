import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { rootRoute } from '../root';

export const passkeyRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/passkey',
  component: lazyRouteComponent(() => import('../../modules/passkey'), 'PasskeyPage')
});
