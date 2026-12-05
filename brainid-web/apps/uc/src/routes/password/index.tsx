import { createRoute } from '@tanstack/react-router';

import { PasswordPage } from '../../modules/password';
import { rootRoute } from '../root';

export const passwordRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/password',
  component: PasswordPage
});
