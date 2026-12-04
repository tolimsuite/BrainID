import { createRoute } from '@tanstack/react-router';

import { ConsoleLayout } from '../../components/console-layout';
import { rootRoute } from '../root';

export const consoleRoute = createRoute({
  getParentRoute: () => rootRoute,
  id: 'console',
  component: ConsoleLayout
});
