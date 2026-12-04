import { createRoute } from '@tanstack/react-router';

import { DataPolicyPage } from '../../modules/data-policy';
import { consoleRoute } from '../console';

export const dataPolicyRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/data-policies',
  component: DataPolicyPage
});
