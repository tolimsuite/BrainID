import type { GeoLocationProvider, LoginRecordResult, UserAgent } from '@brainid/api-client';
import type { MessageParams } from '@brainid/site-i18n';

export enum AccountSettingsStateKey {
  apps = 'apps',
  base = 'base',
  bind = 'bind',
  security = 'security',
  devices = 'devices',
  loginRecords = 'loginRecords'
}

export const ACCOUNT_SETTINGS_ORDER: readonly AccountSettingsStateKey[] = [
  AccountSettingsStateKey.apps,
  AccountSettingsStateKey.base,
  AccountSettingsStateKey.bind,
  AccountSettingsStateKey.security,
  AccountSettingsStateKey.devices,
  AccountSettingsStateKey.loginRecords
];

export type Translate = (key: string, params?: MessageParams) => string;

export type AppLoginState = 'all' | 'logged_in' | 'never_logged_in';

export interface GeoLocationLike {
  ip?: string;
  provinceName?: string;
  cityName?: string;
  provider?: GeoLocationProvider | string | null;
}

export type AccountLoginRecord = LoginRecordResult;

export interface LoginRecordPage {
  items: AccountLoginRecord[];
  total: number;
  current: number;
}

export type RelativeTime =
  | { kind: 'just_now' }
  | {
      kind: 'offset';
      direction: 'past' | 'future';
      unit: 'minute' | 'hour' | 'day' | 'month' | 'year';
      count: number;
    };

const VALID_STATE_KEYS = new Set<string>(Object.values(AccountSettingsStateKey));

export function isAccountSettingsStateKey(value: string | null | undefined): value is AccountSettingsStateKey {
  return typeof value === 'string' && VALID_STATE_KEYS.has(value);
}

export function normalizeStateKey(value: string | null | undefined): AccountSettingsStateKey | undefined {
  if (value === 'login_records') {
    return AccountSettingsStateKey.loginRecords;
  }
  return isAccountSettingsStateKey(value) ? value : undefined;
}

export function resolveAccountStateKey(
  pathname: string,
  search = ''
): AccountSettingsStateKey {
  if (pathname === '/apps' || pathname.startsWith('/apps/')) {
    return AccountSettingsStateKey.apps;
  }
  const queryStart = search.indexOf('?');
  const query = queryStart >= 0 ? search.slice(queryStart + 1) : search;
  const raw = new URLSearchParams(query.replace(/^\?/, '')).get('type');
  return normalizeStateKey(raw) ?? AccountSettingsStateKey.base;
}

export function readStateKey(): AccountSettingsStateKey {
  const { pathname, search } = window.location;
  return resolveAccountStateKey(pathname, search || window.location.href);
}

export function accountMenuLabelKey(key: AccountSettingsStateKey): string {
  return key === AccountSettingsStateKey.loginRecords
    ? 'page.account.menu.login_records'
    : `page.account.menu.${key}`;
}

export function parseDateTime(value?: string | null): Date | null {
  if (!value) {
    return null;
  }
  const trimmed = value.trim();
  if (!trimmed) {
    return null;
  }
  const normalized = /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}(?::\d{2})?(?:\.\d+)?$/.test(trimmed)
    ? trimmed.replace(' ', 'T')
    : trimmed;
  const date = new Date(normalized);
  return Number.isNaN(date.getTime()) ? null : date;
}

function pad2(value: number): string {
  return String(value).padStart(2, '0');
}

export function formatDateTime(value?: string | null): string | undefined {
  if (!value?.trim()) {
    return undefined;
  }
  const date = parseDateTime(value);
  if (!date) {
    return value.trim();
  }
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())} ${pad2(
    date.getHours()
  )}:${pad2(date.getMinutes())}:${pad2(date.getSeconds())}`;
}

const RELATIVE_UNITS: ReadonlyArray<{
  unit: 'year' | 'month' | 'day' | 'hour' | 'minute';
  milliseconds: number;
}> = [
  { unit: 'year', milliseconds: 365 * 24 * 60 * 60 * 1000 },
  { unit: 'month', milliseconds: 30 * 24 * 60 * 60 * 1000 },
  { unit: 'day', milliseconds: 24 * 60 * 60 * 1000 },
  { unit: 'hour', milliseconds: 60 * 60 * 1000 },
  { unit: 'minute', milliseconds: 60 * 1000 }
];

export function relativeTime(value?: string | null, now: number | Date = Date.now()): RelativeTime | null {
  const date = parseDateTime(value);
  if (!date) {
    return null;
  }
  const nowMs = now instanceof Date ? now.getTime() : now;
  const diff = date.getTime() - nowMs;
  const absolute = Math.abs(diff);
  if (absolute < 60 * 1000) {
    return { kind: 'just_now' };
  }
  const direction = diff < 0 ? 'past' : 'future';
  for (const { unit, milliseconds } of RELATIVE_UNITS) {
    if (absolute >= milliseconds) {
      return {
        kind: 'offset',
        direction,
        unit,
        count: Math.max(1, Math.floor(absolute / milliseconds))
      };
    }
  }
  return { kind: 'just_now' };
}

export function formatRelativeTime(
  value: string | null | undefined,
  t: Translate,
  now: number | Date = Date.now()
): string | undefined {
  const relative = relativeTime(value, now);
  if (!relative) {
    return undefined;
  }
  if (relative.kind === 'just_now') {
    return t('page.account.relative.just_now');
  }
  return t(`page.account.relative.${relative.direction}.${relative.unit}`, {
    count: relative.count
  });
}

export interface UserAgentParts {
  device?: string;
  system?: string;
}

export function formatUserAgent(userAgent?: UserAgent | null): UserAgentParts {
  if (!userAgent) {
    return {};
  }
  const join = (...parts: Array<string | undefined>): string | undefined => {
    const value = parts
      .map((part) => part?.trim())
      .filter((part): part is string => Boolean(part))
      .join(' ');
    return value || undefined;
  };
  const browserMajorVersion = userAgent.browserMajorVersion?.trim();
  return {
    device: join(
      userAgent.browser,
      browserMajorVersion && browserMajorVersion !== '0' ? browserMajorVersion : undefined
    ),
    system: join(userAgent.platform, userAgent.platformVersion)
  };
}

function providerText(provider: GeoLocationLike['provider']): string | undefined {
  if (typeof provider === 'string') {
    return provider.trim() || undefined;
  }
  if (provider && typeof provider === 'object') {
    const name = typeof provider.name === 'string' ? provider.name.trim() : '';
    if (name) {
      return name;
    }
    const value = typeof provider.provider === 'string' ? provider.provider.trim() : '';
    if (value) {
      return value;
    }
  }
  return undefined;
}

export interface GeoLocationParts {
  ip?: string;
  location?: string;
}

export function formatGeoLocation(geoLocation?: GeoLocationLike | null): GeoLocationParts {
  if (!geoLocation) {
    return {};
  }
  const ip = geoLocation.ip?.trim() || undefined;
  const province = geoLocation.provinceName?.trim() ?? '';
  const city = geoLocation.cityName?.trim() ?? '';
  const area = province === city ? province || city : `${province}${city}`;
  const provider = providerText(geoLocation.provider);
  const location = [area, provider].filter(Boolean).join(' ') || undefined;
  return { ip, location };
}

export function loginRecordAppName(
  record: Pick<AccountLoginRecord, 'eventType' | 'appName'>,
  t: Translate
): string {
  switch (record.eventType) {
    case 'login_uc':
      return t('page.account.login_records.apps.login_uc');
    case 'login_mgt':
      return t('page.account.login_records.apps.login_mgt');
    case 'app_sso':
      return record.appName?.trim() || t('page.account.login_records.apps.app_sso');
    default:
      return record.appName?.trim() || t('page.account.login_records.apps.app_sso');
  }
}

const KNOWN_LOGIN_METHODS = new Set([
  'username_password',
  'mail',
  'sms',
  'feishu_oauth',
  'dingtalk_oauth',
  'oidc'
]);

export function loginRecordMethodLabel(
  record: Pick<AccountLoginRecord, 'eventType' | 'method'>,
  t: Translate
): string {
  if (record.eventType === 'app_sso') {
    return t('page.account.login_records.entered_app');
  }
  const method = record.method?.trim();
  if (method && KNOWN_LOGIN_METHODS.has(method)) {
    return t(`page.account.login_records.method.${method}`);
  }
  if (method) {
    return method;
  }
  return t('page.account.login_records.method.fallback');
}

export function loginRecordIconUrl(
  record: Pick<AccountLoginRecord, 'eventType' | 'appIcon'>,
  systemIconUrl: string
): string | undefined {
  if (record.eventType === 'app_sso') {
    return record.appIcon?.trim() || undefined;
  }
  return systemIconUrl || undefined;
}
