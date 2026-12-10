import enUS from 'antd/locale/en_US';
import zhCN from 'antd/locale/zh_CN';
import { describe, expect, it } from 'vitest';

import { antdLocales, getAntdLocale } from '../src/antd';

describe('getAntdLocale', () => {
  it('maps known locales to their antd locale packs', () => {
    expect(getAntdLocale('zh-CN')).toBe(zhCN);
    expect(getAntdLocale('en-US')).toBe(enUS);
  });

  it('falls back to English for unknown locales', () => {
    expect(getAntdLocale('fr-FR')).toBe(enUS);
  });

  it('honors an explicit fallback locale', () => {
    expect(getAntdLocale('fr-FR', 'zh-CN')).toBe(zhCN);
  });

  it('registers every supported locale', () => {
    expect(Object.keys(antdLocales).sort()).toEqual(['en-US', 'zh-CN']);
  });
});
