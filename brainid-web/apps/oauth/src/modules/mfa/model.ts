export function methodMessage(twoFactor: number, t: (key: string) => string): string {
  if (twoFactor === 2) {
    return t('mfa.email');
  }
  if (twoFactor === 3) {
    return t('mfa.sms');
  }
  return t('mfa.totp');
}
