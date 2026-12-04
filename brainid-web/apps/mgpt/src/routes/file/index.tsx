import { createRoute } from '@tanstack/react-router';

import { FilePage } from '../../modules/file';
import { consoleRoute } from '../console';

export const fileRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/files',
  component: FilePage
});
