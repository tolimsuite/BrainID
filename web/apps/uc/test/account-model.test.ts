import { describe, expect, it } from 'vitest';

import {
  ACCOUNT_SETTINGS_ORDER,
  AccountSettingsStateKey,
  accountMenuLabelKey,
  formatDateTime,
  formatGeoLocation,
  formatRelativeTime,
  formatUserAgent,
  loginRecordAppName,
  loginRecordIconUrl,
  loginRecordMethodLabel,
  readStateKey,
  relativeTime,
  resolveAccountStateKey
} from '../src/modules/account/model';

const t = (key: string, params?: Record<string, string | number | boolean | null | undefined>) =>
  params && 'count' in params ? `${key}:${params.count}` : key;

describe('account settings model helpers', () => {
  it('orders the account sections as required', () => {
    expect(ACCOUNT_SETTINGS_ORDER).toEqual([
      AccountSettingsStateKey.apps,
      AccountSettingsStateKey.base,
      AccountSettingsStateKey.bind,
      AccountSettingsStateKey.security,
      AccountSettingsStateKey.devices,
      AccountSettingsStateKey.loginRecords
    ]);
    expect(accountMenuLabelKey(AccountSettingsStateKey.loginRecords)).toBe(
      'page.account.menu.login_records'
    );
    expect(accountMenuLabelKey(AccountSettingsStateKey.apps)).toBe(
      'page.account.menu.apps'
    );
  });

  it('resolves section state from query parameters and the /apps path', () => {
    expect(resolveAccountStateKey('/account', '')).toBe(AccountSettingsStateKey.base);
    expect(resolveAccountStateKey('/account', '?type=security')).toBe(
      AccountSettingsStateKey.security
    );
    expect(resolveAccountStateKey('/account', '?type=bind')).toBe(
      AccountSettingsStateKey.bind
    );
    expect(resolveAccountStateKey('/account', '?type=devices')).toBe(
      AccountSettingsStateKey.devices
    );
    expect(resolveAccountStateKey('/account', '?type=loginRecords')).toBe(
      AccountSettingsStateKey.loginRecords
    );
    expect(resolveAccountStateKey('/account', '?type=login_records')).toBe(
      AccountSettingsStateKey.loginRecords
    );
    expect(resolveAccountStateKey('/account', '?type=apps')).toBe(
      AccountSettingsStateKey.apps
    );
    expect(resolveAccountStateKey('/account', '?type=unknown')).toBe(
      AccountSettingsStateKey.base
    );
    expect(resolveAccountStateKey('/apps', '')).toBe(AccountSettingsStateKey.apps);
    expect(resolveAccountStateKey('/apps', '?type=base')).toBe(
      AccountSettingsStateKey.apps
    );
  });

  it('reads the state key from window location', () => {
    window.history.replaceState({}, '', '/account?type=security');
    expect(readStateKey()).toBe(AccountSettingsStateKey.security);
    window.history.replaceState({}, '', '/apps');
    expect(readStateKey()).toBe(AccountSettingsStateKey.apps);
  });

  it('formats relative times for past and future values', () => {
    const now = new Date('2026-01-01T12:00:00Z');
    expect(relativeTime('2026-01-01T12:00:30Z', now)).toEqual({ kind: 'just_now' });
    expect(relativeTime('2026-01-01T11:50:00Z', now)).toEqual({
      kind: 'offset',
      direction: 'past',
      unit: 'minute',
      count: 10
    });
    expect(relativeTime('2026-01-30T12:00:00Z', now)).toEqual({
      kind: 'offset',
      direction: 'future',
      unit: 'day',
      count: 29
    });
    expect(
      formatRelativeTime('2026-01-01T11:50:00Z', t, now)
    ).toBe('page.account.relative.past.minute:10');
    expect(formatRelativeTime(undefined, t, now)).toBeUndefined();
  });

  it('formats date-times and preserves invalid input', () => {
    expect(formatDateTime(undefined)).toBeUndefined();
    expect(formatDateTime('2026-01-02T03:04:05')).toBe('2026-01-02 03:04:05');
    expect(formatDateTime('2026-01-02 03:04:05')).toBe('2026-01-02 03:04:05');
    expect(formatDateTime('not-a-date')).toBe('not-a-date');
  });

  it('formats user agent and geo location details with fallbacks', () => {
    expect(
      formatUserAgent({
        browser: 'Chrome',
        browserMajorVersion: '120',
        platform: 'macOS',
        platformVersion: '14.5'
      })
    ).toEqual({ device: 'Chrome 120', system: 'macOS 14.5' });
    expect(
      formatUserAgent({
        browser: 'Chrome',
        browserMajorVersion: '0',
        platform: 'Win10',
        platformVersion: '10.0'
      })
    ).toEqual({ device: 'Chrome', system: 'Win10 10.0' });
    expect(formatUserAgent({})).toEqual({ device: undefined, system: undefined });
    expect(formatUserAgent(undefined)).toEqual({});

    expect(
      formatGeoLocation({
        ip: ' 10.0.0.1 ',
        provinceName: '广东省',
        cityName: '深圳市',
        provider: { name: '中国移动' }
      })
    ).toEqual({ ip: '10.0.0.1', location: '广东省深圳市 中国移动' });
    expect(
      formatGeoLocation({
        provinceName: '上海市',
        cityName: '上海市',
        provider: { provider: '中国电信' }
      })
    ).toEqual({ ip: undefined, location: '上海市 中国电信' });
    expect(formatGeoLocation({ provider: '联通' })).toEqual({
      ip: undefined,
      location: '联通'
    });
    expect(formatGeoLocation(undefined)).toEqual({});
  });

  it('maps login record app names, methods and icons', () => {
    expect(loginRecordAppName({ eventType: 'login_uc' }, t)).toBe(
      'page.account.login_records.apps.login_uc'
    );
    expect(loginRecordAppName({ eventType: 'login_mgt' }, t)).toBe(
      'page.account.login_records.apps.login_mgt'
    );
    expect(loginRecordAppName({ eventType: 'app_sso', appName: ' 审批门户 ' }, t)).toBe(
      '审批门户'
    );
    expect(loginRecordAppName({ eventType: 'app_sso' }, t)).toBe(
      'page.account.login_records.apps.app_sso'
    );

    expect(loginRecordMethodLabel({ eventType: 'app_sso', method: 'oidc' }, t)).toBe(
      'page.account.login_records.entered_app'
    );
    expect(
      loginRecordMethodLabel({ eventType: 'login_uc', method: 'username_password' }, t)
    ).toBe('page.account.login_records.method.username_password');
    expect(loginRecordMethodLabel({ eventType: 'login_uc', method: 'mail' }, t)).toBe(
      'page.account.login_records.method.mail'
    );
    expect(loginRecordMethodLabel({ eventType: 'login_uc', method: 'sms' }, t)).toBe(
      'page.account.login_records.method.sms'
    );
    expect(
      loginRecordMethodLabel({ eventType: 'login_uc', method: 'feishu_oauth' }, t)
    ).toBe('page.account.login_records.method.feishu_oauth');
    expect(
      loginRecordMethodLabel({ eventType: 'login_uc', method: 'dingtalk_oauth' }, t)
    ).toBe('page.account.login_records.method.dingtalk_oauth');
    expect(loginRecordMethodLabel({ eventType: 'login_uc', method: 'oidc' }, t)).toBe(
      'page.account.login_records.method.oidc'
    );
    expect(loginRecordMethodLabel({ eventType: 'login_uc', method: 'custom' }, t)).toBe(
      'custom'
    );
    expect(loginRecordMethodLabel({ eventType: 'login_uc' }, t)).toBe(
      'page.account.login_records.method.fallback'
    );

    expect(
      loginRecordIconUrl({ eventType: 'app_sso', appIcon: 'https://app.example/icon.png' }, '/brand.svg')
    ).toBe('https://app.example/icon.png');
    expect(loginRecordIconUrl({ eventType: 'login_uc' }, '/brand.svg')).toBe('/brand.svg');
  });
});
