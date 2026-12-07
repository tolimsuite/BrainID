import type { UcProfile } from '../../utils/uc-api';

export type ProfileFormValues = {
  displayName: string;
  nickName: string;
  givenName: string;
  familyName: string;
  webSite: string;
  locale: string;
  timeZone: string;
  preferredLanguage: string;
};

export const emptyProfileForm: ProfileFormValues = {
  displayName: '',
  nickName: '',
  givenName: '',
  familyName: '',
  webSite: '',
  locale: '',
  timeZone: '',
  preferredLanguage: ''
};

export type ContactKind = 'email' | 'mobile';

export type ContactFailure = 'valueRequired' | 'valueInvalid' | 'passwordRequired' | 'codeRequired';

export const DEFAULT_RESEND_SECONDS = 60;

const CONTACT_PATTERN: Record<ContactKind, RegExp> = {
  email: /^[^@\s]+@[^@\s.]+(\.[^@\s.]+)+$/,
  mobile: /^\+?[1-9]\d{5,19}$/
};

const CODE_PATTERN = /^\d{6}$/;

export const LANGUAGE_OPTIONS = ['zh-CN', 'en'];
export const TIME_ZONE_OPTIONS = [
  'Asia/Shanghai',
  'Asia/Hong_Kong',
  'Asia/Tokyo',
  'UTC',
  'Europe/London',
  'America/New_York'
];

export function toProfileForm(data: UcProfile): ProfileFormValues {
  return {
    displayName: data.displayName ?? '',
    nickName: data.nickName ?? '',
    givenName: data.givenName ?? '',
    familyName: data.familyName ?? '',
    webSite: data.webSite ?? '',
    locale: data.locale ?? '',
    timeZone: data.timeZone ?? '',
    preferredLanguage: data.preferredLanguage ?? ''
  };
}

export function timeZoneOptions(timeZone: string): string[] {
  if (TIME_ZONE_OPTIONS.includes(timeZone)) {
    return TIME_ZONE_OPTIONS;
  }
  return timeZone ? [timeZone, ...TIME_ZONE_OPTIONS] : TIME_ZONE_OPTIONS;
}

export function avatarInitial(profile: UcProfile): string {
  return (profile.displayName ?? profile.username ?? '?').slice(0, 1);
}

export function normalizeContactValue(kind: ContactKind, value: string): string {
  const trimmed = value.trim();
  return kind === 'email' ? trimmed.toLowerCase() : trimmed;
}

export function validateContactValue(kind: ContactKind, value: string): ContactFailure | null {
  const normalized = normalizeContactValue(kind, value);
  if (!normalized) {
    return 'valueRequired';
  }
  return CONTACT_PATTERN[kind].test(normalized) ? null : 'valueInvalid';
}

export function validateContactPassword(password: string): ContactFailure | null {
  return password.trim() ? null : 'passwordRequired';
}

export function validateContactCode(code: string): ContactFailure | null {
  return CODE_PATTERN.test(code.trim()) ? null : 'codeRequired';
}

export function contactFailureKey(kind: ContactKind, failure: ContactFailure): string {
  switch (failure) {
    case 'valueRequired':
      return 'common.required';
    case 'valueInvalid':
      return kind === 'email' ? 'profile.emailInvalid' : 'profile.mobileInvalid';
    case 'passwordRequired':
      return 'profile.passwordRequired';
    case 'codeRequired':
      return 'profile.codeRequired';
  }
}
