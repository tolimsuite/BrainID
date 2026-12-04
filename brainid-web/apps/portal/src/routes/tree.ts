import { errorRoute } from './error';
import { indexRoute } from './index';
import { loginRoute } from './login';
import { loginCallbackRoute } from './login/callback';
import { rootRoute } from './root';

export const routeTree = rootRoute.addChildren([
  indexRoute,
  loginRoute,
  loginCallbackRoute,
  errorRoute
]);
