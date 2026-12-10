import { describe, expect, it, vi } from 'vitest';

import { createI18n } from '../src/i18n';

const messages = {
  'en-US': {
    app: { title: 'BrainID' },
    greeting: 'Hello, {name}',
    only: { english: 'English only' }
  },
  'zh-CN': {
    app: { title: '统一认证' },
    greeting: '你好，{name}'
  }
};

describe('I18n', () => {
  it('translates the active locale with interpolation', () => {
    const i18n = createI18n({ defaultLocale: 'en-US', messages });
    expect(i18n.t('greeting', { name: 'Ada' })).toBe('Hello, Ada');
  });

  it('falls back to the fallback locale for missing keys', () => {
    const i18n = createI18n({ defaultLocale: 'zh-CN', fallbackLocale: 'en-US', messages });
    expect(i18n.t('only.english')).toBe('English only');
  });

  it('uses the missing key handler for unknown keys', () => {
    const missingKey = vi.fn((key: string, locale: string) => `[${locale}] ${key}`);
    const i18n = createI18n({ defaultLocale: 'en-US', messages, missingKey });
    expect(i18n.t('unknown.key')).toBe('[en-US] unknown.key');
    expect(missingKey).toHaveBeenCalledWith('unknown.key', 'en-US');
  });

  it('reports key presence when asked explicitly', () => {
    const i18n = createI18n({ defaultLocale: 'en-US', messages });
    expect(i18n.has('app.title')).toBe(true);
    expect(i18n.has('only.english', 'zh-CN')).toBe(false);
  });

  it('notifies listeners on locale changes and stops after unsubscribe', async () => {
    const i18n = createI18n({ defaultLocale: 'en-US', messages });
    const listener = vi.fn();
    const unsubscribe = i18n.onLocaleChange(listener);

    await i18n.setLocale('zh-CN');
    expect(listener).toHaveBeenCalledWith('zh-CN');

    unsubscribe();
    await i18n.setLocale('en-US');
    expect(listener).toHaveBeenCalledTimes(1);
  });

  it('loads lazy messages through the loader', async () => {
    const loader = {
      load: vi.fn(async (locale: string) => ({ hello: `hello-${locale}` }))
    };
    const i18n = createI18n({ defaultLocale: 'en-US', loader });

    await i18n.init();
    expect(i18n.availableLocales).toEqual(['en-US']);
    expect(i18n.t('hello')).toBe('hello-en-US');

    await i18n.setLocale('de-DE');
    expect(i18n.locale).toBe('de-DE');
    expect(i18n.t('hello')).toBe('hello-de-DE');
  });

  it('keeps the current locale when loading fails', async () => {
    const loader = {
      load: vi.fn(async (locale: string) => {
        if (locale === 'ja-JP') {
          throw new Error('boom');
        }
        return {};
      })
    };
    const i18n = createI18n({ defaultLocale: 'en-US', loader });
    await i18n.init();

    await expect(i18n.setLocale('ja-JP')).rejects.toThrow('boom');
    expect(i18n.locale).toBe('en-US');
  });

  it('honors the initial locale for server rendering', async () => {
    const loader = {
      load: vi.fn(async () => ({ hello: '你好' }))
    };
    const i18n = createI18n({ defaultLocale: 'en-US', initialLocale: 'zh-CN', loader });

    expect(i18n.locale).toBe('zh-CN');
    await i18n.init();
    expect(i18n.t('hello')).toBe('你好');
  });

  it('formats numbers and dates with the active locale', async () => {
    const i18n = createI18n({ defaultLocale: 'en-US', messages });
    expect(i18n.formatNumber(1234.5)).toBe('1,234.5');

    await i18n.setLocale('de-DE');
    expect(i18n.formatNumber(1234.5)).toBe('1.234,5');
    expect(
      i18n.formatDate(new Date(2024, 0, 2), {
        year: 'numeric',
        month: '2-digit',
        day: '2-digit'
      })
    ).toBe('02.01.2024');
  });
});
