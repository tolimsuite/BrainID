import { createRoute } from '@tanstack/react-router';

import { ForgotPasswordPage } from '../../modules/forgot-password';
import { rootRoute } from '../root';

export const forgotPasswordRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/forgot-password',
  component: ForgotPasswordPage
});
