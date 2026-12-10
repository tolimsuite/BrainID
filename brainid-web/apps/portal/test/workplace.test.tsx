import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { WorkplacePage } from '../src/modules/workplace';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

afterEach(cleanup);

describe('WorkplacePage', () => {
  it('renders the welcome banner', () => {
    render(
      <I18nProvider i18n={createTestI18n()}>
        <WorkplacePage />
      </I18nProvider>
    );

    expect(screen.getByText('工作台')).toBeDefined();
    expect(screen.getByText('欢迎使用 BrainID 统一身份管控平台')).toBeDefined();
  });
});
