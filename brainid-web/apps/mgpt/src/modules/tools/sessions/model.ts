import type { HistoryLoginView } from '@brainid/api-client';

export const PAGE_SIZES = [10, 20, 50];
export const LOGIN_TYPE_ALL = 'all';

export const LOGIN_TYPE_OPTIONS = [
  { value: 'Local Login', labelKey: 'sessions.loginTypes.local' },
  { value: 'Social Sign On', labelKey: 'sessions.loginTypes.social' },
  { value: 'Congress', labelKey: 'sessions.loginTypes.congress' },
  { value: 'RemeberMe', labelKey: 'sessions.loginTypes.rememberMe' },
  { value: 'Desktop', labelKey: 'sessions.loginTypes.desktop' },
  { value: 'CAS', labelKey: 'sessions.loginTypes.cas' },
  { value: 'SAML v2.0 Trust', labelKey: 'sessions.loginTypes.samlTrust' },
  { value: 'Jwt', labelKey: 'sessions.loginTypes.jwt' }
] as const;

export type SelectOption = { value: string; label: string };

export function locationLabel(session: HistoryLoginView): string {
  if (session.location) {
    return session.location;
  }
  const parts = [session.city, session.province, session.country].filter(Boolean);
  return parts.join(' · ') || '—';
}

export function resolveLoginTypeLabel(
  items: ReadonlyArray<SelectOption>,
  value: string | undefined
): string {
  return items.find((item) => item.value === value)?.label ?? value ?? '—';
}
