import { apiBasePath } from '@brainid/api-client';

export const LOGIN_PATH = '/login';
export const SESSION_EXPIRED_PATH = '/session-expired';
export const RESET_PASSWORD_PATH = '/user/reset-password';

export const DEFAULT_LOGIN_URL = `${apiBasePath}/login`;
export const DEFAULT_LOGOUT_URL = `${apiBasePath}/logout`;
export const DEFAULT_PUBLIC_SECRET_URL = `${apiBasePath}/public_secret`;
export const DEFAULT_CURRENT_USER_URL = `${apiBasePath}/session/current_user`;

export function isLoginPath(pathname: string): boolean {
  return pathname === LOGIN_PATH;
}

export function isSessionExpiredPath(pathname: string): boolean {
  return pathname === SESSION_EXPIRED_PATH;
}

export function isResetPasswordPath(pathname: string): boolean {
  return pathname === RESET_PASSWORD_PATH;
}
