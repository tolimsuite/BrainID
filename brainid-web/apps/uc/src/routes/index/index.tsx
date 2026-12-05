import { createRoute } from '@tanstack/react-router';

import { IndexPage } from '../../modules/index';
import { rootRoute } from '../root';

export const indexRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/',
  component: IndexPage
});
