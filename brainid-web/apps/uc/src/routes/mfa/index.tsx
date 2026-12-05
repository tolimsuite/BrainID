import { createRoute } from '@tanstack/react-router';

import { MfaPage } from '../../modules/mfa';
import { rootRoute } from '../root';

export const mfaRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/mfa',
  component: MfaPage
});
