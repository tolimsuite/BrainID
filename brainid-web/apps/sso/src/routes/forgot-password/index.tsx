import { createRoute } from '@tanstack/react-router';

import { ForgotPasswordPage } from '../../modules/forgot-password';
import { rootRoute } from '../root';
import { looseSearch } from '../search';

export const forgotPasswordRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/forgot',
  validateSearch: looseSearch,
  component: ForgotPasswordPage
});
