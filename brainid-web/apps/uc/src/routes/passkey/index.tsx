import { createRoute } from '@tanstack/react-router';

import { PasskeyPage } from '../../modules/passkey';
import { rootRoute } from '../root';

export const passkeyRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/passkey',
  component: PasskeyPage
});
