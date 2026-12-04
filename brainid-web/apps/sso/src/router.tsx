import { createRouter } from '@tanstack/react-router';

import { parseSearch, stringifySearch } from './routes/search';
import { routeTree } from './routes/tree';

export const router = createRouter({
  routeTree,
  parseSearch,
  stringifySearch
});

declare module '@tanstack/react-router' {
  interface Register {
    router: typeof router;
  }
}
