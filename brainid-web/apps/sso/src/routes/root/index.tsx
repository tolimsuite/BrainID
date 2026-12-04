import { createRootRoute, Navigate } from '@tanstack/react-router';

export const rootRoute = createRootRoute({
  notFoundComponent: () => <Navigate to="/error" search={{ code: '404' }} replace />
});
