import { emailValidator, phoneIsValidNumber, phoneParseNumber } from '../../utils';

export type LoginType = 'account' | 'otp';

export interface LoginFormValues {
  username?: string;
  password?: string;
  recipient?: string;
  code?: string;
  'remember-me'?: boolean;
}

const REDIRECT_PROBE_ORIGIN = 'https://brainid.invalid';

export function resolveSafeRedirect(redirect: string | null | undefined): string | undefined {
  if (
    !redirect ||
    !redirect.startsWith('/') ||
    redirect.startsWith('//') ||
    redirect.includes('\\')
  ) {
    return undefined;
  }
  try {
    const parsed = new URL(redirect, REDIRECT_PROBE_ORIGIN);
    if (parsed.origin !== REDIRECT_PROBE_ORIGIN) {
      return undefined;
    }
    return `${parsed.pathname}${parsed.search}${parsed.hash}`;
  } catch {
    return undefined;
  }
}

export function resolvePostLoginRedirect(
  search: string,
  pathname = '/login'
): string | undefined {
  if (pathname !== '/login') {
    return undefined;
  }
  return resolveSafeRedirect(new URLSearchParams(search).get('redirect'));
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
