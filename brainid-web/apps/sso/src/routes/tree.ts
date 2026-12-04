import { errorRoute } from './error';
import { forgotPasswordRoute } from './forgot-password';
import { indexRoute } from './index';
import { loginRoute } from './login';
import { loginHandoffRoute } from './login-handoff';
import { logoutRoute } from './logout';
import { mfaRoute } from './mfa';
import { rootRoute } from './root';
import { socialCallbackRoute } from './social-callback';
import { trustRoute } from './trust';

export const routeTree = rootRoute.addChildren([
  indexRoute,
  loginRoute,
  loginHandoffRoute,
  mfaRoute,
  forgotPasswordRoute,
  trustRoute,
  socialCallbackRoute,
  logoutRoute,
  errorRoute
]);
