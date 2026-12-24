import { afterEach, describe, expect, it, vi } from 'vitest';

import {
  applyDocumentLang,
  detectSystemLocale,
  LOCALE_COOKIE_NAME,
  matchSupportedLocale,
  persistLocale,
  readStoredLocale,
  resolveInitialLocale
} from '../src/locale';

const SUPPORTED = ['en-US', 'zh-CN'];

function stubLanguages(languages: string[], language = languages[0] ?? ''): void {
  vi.stubGlobal('navigator', { languages, language });
}

function clearCookies(): void {
  for (const cookie of document.cookie.split(';')) {
    const name = cookie.split('=')[0]?.trim();
    if (name) {
      document.cookie = `${name}=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/`;
    }
  }
}

afterEach(() => {
  vi.unstubAllGlobals();
  window.localStorage.clear();
  clearCookies();
  document.documentElement.lang = '';
});

describe('matchSupportedLocale', () => {
  it('matches a supported locale exactly', () => {
    expect(matchSupportedLocale(['en-US'], SUPPORTED, 'zh-CN')).toBe('en-US');
  });

  it('matches by primary language subtag', () => {
    expect(matchSupportedLocale(['zh-TW'], SUPPORTED, 'en-US')).toBe('zh-CN');
  });

  it('uses the first supported candidate in preference order', () => {
    expect(matchSupportedLocale(['ja-JP', 'zh-HK', 'en-GB'], SUPPORTED, 'en-US')).toBe('zh-CN');
  });

  it('falls back when no candidate is supported', () => {
    expect(matchSupportedLocale(['ja-JP', 'ko-KR'], SUPPORTED, 'en-US')).toBe('en-US');
  });
});

describe('detectSystemLocale', () => {
  it('uses the navigator languages', () => {
    stubLanguages(['en-US']);
    expect(detectSystemLocale(SUPPORTED, 'zh-CN')).toBe('en-US');
  });

  it('matches regional variants by primary language', () => {
    stubLanguages(['zh-TW']);
    expect(detectSystemLocale(SUPPORTED, 'en-US')).toBe('zh-CN');
  });

  it('falls back without navigator', () => {
    vi.stubGlobal('navigator', undefined);
    expect(detectSystemLocale(SUPPORTED, 'en-US')).toBe('en-US');
  });
});

describe('persistLocale', () => {
  it('stores the preference in local storage and the cookie', () => {
    persistLocale('zh-CN');
    expect(readStoredLocale()).toBe('zh-CN');
    expect(document.cookie).toContain(`${LOCALE_COOKIE_NAME}=zh-CN`);
  });
});

describe('applyDocumentLang', () => {
  it('updates the document language', () => {
    applyDocumentLang('zh-CN');
    expect(document.documentElement.lang).toBe('zh-CN');
  });
});

describe('resolveInitialLocale', () => {
  it('prefers a stored supported locale', () => {
    window.localStorage.setItem(LOCALE_COOKIE_NAME, 'zh-CN');
    stubLanguages(['en-US']);
    expect(resolveInitialLocale(SUPPORTED, 'en-US')).toBe('zh-CN');
  });

  it('ignores a stored unsupported locale and detects from the system', () => {
    window.localStorage.setItem(LOCALE_COOKIE_NAME, 'ja-JP');
    stubLanguages(['zh-TW']);
    expect(resolveInitialLocale(SUPPORTED, 'en-US')).toBe('zh-CN');
  });

  it('uses a supported cookie locale when no stored preference exists', () => {
    document.cookie = `${LOCALE_COOKIE_NAME}=zh-CN; path=/`;
    stubLanguages(['en-US']);
    expect(resolveInitialLocale(SUPPORTED, 'en-US')).toBe('zh-CN');
  });

  it('prefers the cookie over stored and system locales', () => {
    window.localStorage.setItem(LOCALE_COOKIE_NAME, 'en-US');
    document.cookie = `${LOCALE_COOKIE_NAME}=zh-CN; path=/`;
    stubLanguages(['en-US']);
    expect(resolveInitialLocale(SUPPORTED, 'en-US')).toBe('zh-CN');
  });
});
