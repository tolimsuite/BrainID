export const LOGIN_PATH = '/login';
export const SESSION_EXPIRED_PATH = '/session-expired';
export const RESET_PASSWORD_PATH = '/user/reset-password';

// The login and logout routes are served by Spring Security, not the contract; keep this path in
// step with the committed OpenAPI version.
const API_PATH = '/apis/brainid.tolim.cn/0.1.0-alpha.1';

export const DEFAULT_LOGIN_URL = `${API_PATH}/login`;
export const DEFAULT_LOGOUT_URL = `${API_PATH}/logout`;
export const DEFAULT_PUBLIC_SECRET_URL = `${API_PATH}/public_secret`;
export const DEFAULT_CURRENT_USER_URL = `${API_PATH}/session/current_user`;

export function isLoginPath(pathname: string): boolean {
  return pathname === LOGIN_PATH;
}

export function isSessionExpiredPath(pathname: string): boolean {
  return pathname === SESSION_EXPIRED_PATH;
}

export function isResetPasswordPath(pathname: string): boolean {
  return pathname === RESET_PASSWORD_PATH;
}
