import { createRoute } from '@tanstack/react-router';

import { LoginSuccessPage } from '../../modules/login-success';
import { rootRoute } from '../root';

export const loginSuccessRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/success',
  component: LoginSuccessPage
});
