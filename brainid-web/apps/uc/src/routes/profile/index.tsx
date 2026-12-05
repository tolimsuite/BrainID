import { createRoute } from '@tanstack/react-router';

import { ProfilePage } from '../../modules/profile';
import { rootRoute } from '../root';

export const profileRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/profile',
  component: ProfilePage
});
