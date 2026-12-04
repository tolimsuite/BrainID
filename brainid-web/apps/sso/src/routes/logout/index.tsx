import { createRoute } from '@tanstack/react-router';

import { LogoutPage } from '../../modules/logout';
import { rootRoute } from '../root';

export const logoutRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/logout',
  component: LogoutPage
});
