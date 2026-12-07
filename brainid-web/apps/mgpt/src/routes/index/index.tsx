import { createRoute, Navigate } from '@tanstack/react-router';

import { rootRoute } from '../root';

export const indexRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/',
  component: () => <Navigate to="/home/dashboard" replace />
});
