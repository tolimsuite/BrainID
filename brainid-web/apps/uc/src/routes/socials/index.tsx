import { createRoute } from '@tanstack/react-router';

import { SocialsPage } from '../../modules/socials';
import { rootRoute } from '../root';

export const socialsRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/socials',
  component: SocialsPage
});
