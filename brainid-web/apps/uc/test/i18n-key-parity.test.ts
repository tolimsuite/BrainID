import { describe, expect, it } from 'vitest';

import en from '../src/i18n/locales/en.json';
import zhCn from '../src/i18n/locales/zh_cn.json';

function flattenKeys(value: unknown, prefix = ''): string[] {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) {
    return [prefix];
  }
  return Object.entries(value).flatMap(([key, child]) =>
    flattenKeys(child, prefix ? `${prefix}.${key}` : key)
  );
}

describe('i18n locale keys', () => {
  it('keeps the English and Chinese message trees in sync', () => {
    expect(flattenKeys(zhCn).sort()).toEqual(flattenKeys(en).sort());
  });
});
