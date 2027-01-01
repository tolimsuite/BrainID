import { RESET_PASSWORD_PATH } from '../../constant';
import {
  emailValidator,
  phoneIsValidNumber,
  phoneParseNumber,
  resolveRedirectQuery
} from '../../utils';

export { resolveSafeRedirect } from '../../utils';

export type LoginType = 'account' | 'otp';

export interface LoginFormValues {
  username?: string;
  password?: string;
  recipient?: string;
  code?: string;
  'remember-me'?: boolean;
}

export function resolvePostLoginRedirect(
  search: string,
  pathname = '/login'
): string | undefined {
  if (pathname !== '/login') {
    return undefined;
  }
  return resolveRedirectQuery(search);
}

export function buildResetPasswordRedirect(search: string, pathname = '/login'): string {
  const redirect =
    pathname === '/login'
      ? resolvePostLoginRedirect(search, pathname)
      : resolveRedirectQuery(search);
  return redirect
    ? `${RESET_PASSWORD_PATH}?redirect=${encodeURIComponent(redirect)}`
    : RESET_PASSWORD_PATH;
}

export function isEmailOrValidPhone(value: string): boolean {
  if (emailValidator(value)) {
    return true;
  }
  try {
    const parsed = phoneParseNumber(value);
    const national = parsed.getNationalNumber();
    const country = parsed.getCountryCode();
    if (!national || !country) {
      return false;
    }
    return phoneIsValidNumber(national.toString(), country.toString());
  } catch {
    return false;
  }
}
