import { emailValidator, phoneIsValidNumber, phoneParseNumber } from '../../utils';

export type LoginType = 'account' | 'otp';

export interface LoginFormValues {
  username?: string;
  password?: string;
  recipient?: string;
  code?: string;
  'remember-me'?: boolean;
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
