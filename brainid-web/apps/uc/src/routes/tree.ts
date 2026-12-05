import { errorRoute } from './error';
import { forgotPasswordRoute } from './forgot-password';
import { indexRoute } from './index';
import { loginRoute } from './login';
import { loginCallbackRoute } from './login/callback';
import { mfaRoute } from './mfa';
import { oauthApproveRoute } from './oauth2';
import { passkeyRoute } from './passkey';
import { passwordRoute } from './password';
import { profileRoute } from './profile';
import { rootRoute } from './root';
import { socialsRoute } from './socials';

export const routeTree = rootRoute.addChildren([
  indexRoute,
  loginRoute,
  loginCallbackRoute,
  forgotPasswordRoute,
  profileRoute,
  passwordRoute,
  mfaRoute,
  passkeyRoute,
  socialsRoute,
  oauthApproveRoute,
  errorRoute
]);