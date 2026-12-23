import { describe, expect, it } from 'vitest';

import { parseAcceptLanguage, resolveServerLocale } from '../src/negotiation';

const SUPPORTED = ['en-US', 'zh-CN'];

describe('parseAcceptLanguage', () => {
  it('returns tags in quality order', () => {
    expect(parseAcceptLanguage('zh-CN,zh;q=0.9,en-US;q=0.8,en;q=0.7')).toEqual([
      'zh-CN',
      'zh',
      'en-US',
      'en'
    ]);
  });

  it('sorts by explicit quality weights', () => {
    expect(parseAcceptLanguage('fr;q=0.2, zh-CN;q=0.9, en;q=0.5')).toEqual([
      'zh-CN',
      'en',
      'fr'
    ]);
  });

  it('excludes tags that are explicitly not acceptable', () => {
    expect(parseAcceptLanguage('fr;q=0, en')).toEqual(['en']);
  });

  it('handles empty headers', () => {
    expect(parseAcceptLanguage(null)).toEqual([]);
    expect(parseAcceptLanguage(undefined)).toEqual([]);
    expect(parseAcceptLanguage('')).toEqual([]);
  });
});

describe('resolveServerLocale', () => {
  it('prefers a supported cookie locale', () => {
    expect(
      resolveServerLocale({
        cookieLocale: 'zh-CN',
        acceptLanguage: 'en-US,en;q=0.9',
        supportedLocales: SUPPORTED,
        fallback: 'en-US'
      })
    ).toBe('zh-CN');
  });

  it('ignores an unsupported cookie locale', () => {
    expect(
      resolveServerLocale({
        cookieLocale: 'ja-JP',
        acceptLanguage: 'zh-CN,zh;q=0.9',
        supportedLocales: SUPPORTED,
        fallback: 'en-US'
      })
    ).toBe('zh-CN');
  });

  it('matches the accept-language header by primary language', () => {
    expect(
      resolveServerLocale({
        acceptLanguage: 'zh-TW,zh;q=0.9',
        supportedLocales: SUPPORTED,
        fallback: 'en-US'
      })
    ).toBe('zh-CN');
  });

  it('falls back when nothing matches', () => {
    expect(
      resolveServerLocale({
        acceptLanguage: 'ja-JP',
        supportedLocales: SUPPORTED,
        fallback: 'en-US'
      })
    ).toBe('en-US');
  });
});
