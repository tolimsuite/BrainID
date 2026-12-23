import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import MailTemplateBrowse from '../src/modules/setting/message/components/mail-template/mail-template-browse';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

function renderBrowse(content: string) {
  const i18n = createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
  return render(
    <I18nProvider i18n={i18n}>
      <MailTemplateBrowse visible content={content} onCancel={() => {}} />
    </I18nProvider>
  );
}

afterEach(() => {
  cleanup();
});

describe('MailTemplateBrowse', () => {
  it('renders the template inside a sandboxed iframe', () => {
    renderBrowse('<h3>欢迎</h3>');

    const iframe = document.querySelector('iframe');
    expect(iframe).not.toBeNull();
    expect(iframe?.getAttribute('sandbox')).toBe('');
    expect(iframe?.getAttribute('srcdoc')).toContain('<h3>欢迎</h3>');
    expect(iframe?.getAttribute('title')).toBe('预览');
  });
});
