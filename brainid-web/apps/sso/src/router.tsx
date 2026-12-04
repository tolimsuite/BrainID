import { createRootRoute, createRoute, createRouter, Navigate } from '@tanstack/react-router';

import { ErrorPage } from './pages/ErrorPage';
import { ForgotPasswordPage } from './pages/ForgotPasswordPage';
import { LoginPage } from './pages/LoginPage';
import { LogoutPage } from './pages/LogoutPage';
import { MfaPage } from './pages/MfaPage';
import { SocialCallbackPage } from './pages/SocialCallbackPage';
import { TrustPage } from './pages/TrustPage';

export type SsoSearch = Record<string, string>;

function looseSearch(search: Record<string, unknown>): SsoSearch {
  return search as SsoSearch;
}

function parseSearch(searchStr: string): SsoSearch {
  return Object.fromEntries(new URLSearchParams(searchStr));
}

function stringifySearch(search: SsoSearch): string {
  const searchStr = new URLSearchParams(search).toString();
  return searchStr ? `?${searchStr}` : '';
}

const rootRoute = createRootRoute({
  notFoundComponent: () => <Navigate to="/error" search={{ code: '404' }} replace />
});

const indexRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/',
  component: () => <Navigate to="/login" replace />
});

const loginRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login',
  validateSearch: looseSearch,
  component: LoginPage
});

const mfaRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/mfa',
  validateSearch: looseSearch,
  component: MfaPage
});

const forgotPasswordRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/forgot',
  validateSearch: looseSearch,
  component: ForgotPasswordPage
});

const trustRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/login/trust',
  validateSearch: looseSearch,
  component: TrustPage
});

const socialCallbackRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/passport/callback/$provider',
  validateSearch: looseSearch,
  component: SocialCallbackPage
});

const logoutRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/logout',
  component: LogoutPage
});

const errorRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/error',
  validateSearch: looseSearch,
  component: ErrorPage
});

const routeTree = rootRoute.addChildren([
  indexRoute,
  loginRoute,
  mfaRoute,
  forgotPasswordRoute,
  trustRoute,
  socialCallbackRoute,
  logoutRoute,
  errorRoute
]);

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
