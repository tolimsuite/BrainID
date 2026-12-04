import { createRoute } from '@tanstack/react-router';

import { MgptLayout } from '../../components/mgpt-layout';
import { rootRoute } from '../root';

export const consoleRoute = createRoute({
  getParentRoute: () => rootRoute,
  id: 'console',
  component: MgptLayout
});
