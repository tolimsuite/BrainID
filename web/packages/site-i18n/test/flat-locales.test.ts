import { describe, expect, it } from 'vitest';

import { createI18n } from '../src/i18n';
import { createObjectLoader } from '../src/loader';
import enUS from './fixtures/en-US';
import zhCN from './fixtures/zh-CN';

function createFlatI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    loader: createObjectLoader({ 'zh-CN': zhCN, 'en-US': enUS })
  });
}

describe('flat dotted-key locale modules', () => {
  it('serves translations from default-exported flat modules', async () => {
    const i18n = createFlatI18n();
    await i18n.init();

    expect(i18n.t('component.tagSelect.expand')).toBe('展开');
    expect(i18n.t('components.right_content.logout')).toBe('退出登录');
    expect(i18n.t('component.excel.import.problem_row')).toBe('行');
  });

  it('interpolates params in flat translation values', async () => {
    const i18n = createFlatI18n();
    await i18n.init();

    expect(i18n.t('component.excel.import.problem_prompt', { success: 3, failure: 2 })).toBe(
      '当前导入成功3条数据，失败2条数据，请修改错误数据后重新导入。'
    );
  });

  it('falls back to the fallback locale for keys missing from the active one', async () => {
    const i18n = createFlatI18n();
    await i18n.init();

    expect(i18n.t('component.right_content.about.title')).toBe('About');
  });

  it('accepts flat modules registered eagerly through the messages option', async () => {
    const i18n = createI18n({
      defaultLocale: 'zh-CN',
      messages: { 'zh-CN': zhCN, 'en-US': enUS }
    });

    expect(i18n.t('component.tagSelect.all')).toBe('全部');
  });

  it('accepts readonly resource literals', () => {
    const readonly = { 'a.b': 'B' } as const;
    const i18n = createI18n({ defaultLocale: 'x', messages: { x: readonly } });

    expect(i18n.t('a.b')).toBe('B');
  });
});
