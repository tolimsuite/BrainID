import { describe, expect, it, vi } from 'vitest';

import { createI18n } from '../src/i18n';
import type { MessageLoader } from '../src/types';

const messages = {
  'zh-CN': {
    greeting: '你好 {name}',
    nested: { label: '标签' },
    onlyZh: '仅中文'
  },
  'en-US': {
    greeting: 'Hello {name}',
    nested: { label: 'Label' }
  }
};

describe('I18n', () => {
  it('translates the current locale and falls back', () => {
    const i18n = createI18n({
      defaultLocale: 'zh-CN',
      fallbackLocale: 'en-US',
      messages
    });

    expect(i18n.t('greeting', { name: 'A' })).toBe('你好 A');
    expect(i18n.t('onlyZh')).toBe('仅中文');
    expect(i18n.t('nested.label')).toBe('标签');
    expect(i18n.t('missing')).toBe('missing');
  });

  it('switches locale and notifies listeners', async () => {
    const i18n = createI18n({
      defaultLocale: 'zh-CN',
      fallbackLocale: 'en-US',
      messages
    });
    const locales: string[] = [];
    const unsubscribe = i18n.onLocaleChange((locale) => locales.push(locale));

    await i18n.setLocale('en-US');

    expect(i18n.locale).toBe('en-US');
    expect(i18n.t('greeting', { name: 'A' })).toBe('Hello A');
    expect(locales).toEqual(['en-US']);

    unsubscribe();
    await i18n.setLocale('zh-CN');
    expect(locales).toEqual(['en-US']);
  });

  it('loads locales lazily once', async () => {
    const load = vi.fn(async (locale: string) => ({
      greeting: locale === 'en-US' ? 'Hello' : '你好'
    }));
    const loader: MessageLoader = { load };
    const i18n = createI18n({ defaultLocale: 'en-US', loader });

    await i18n.init();
    await i18n.init();
    await i18n.setLocale('zh-CN');
    await i18n.setLocale('zh-CN');

    expect(load).toHaveBeenCalledTimes(2);
    expect(i18n.t('greeting')).toBe('你好');
  });

  it('falls back when the current locale misses a key', () => {
    const i18n = createI18n({
      defaultLocale: 'zh-CN',
      fallbackLocale: 'en-US',
      messages
    });

    expect(i18n.t('greeting')).toBe('你好 {name}');
    expect(i18n.has('onlyZh')).toBe(true);
    expect(i18n.has('greeting', 'en-US')).toBe(true);
    expect(i18n.has('missing')).toBe(false);
  });
});
