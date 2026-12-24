import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { LocaleSwitch } from '../src/components/locale-switch';
import zhCN from '../src/locales/zh-CN/zh-CN';
import enUS from '../src/locales/en-US/en-US';

function createTestI18n(locale = 'zh-CN') {
  return createI18n({
    defaultLocale: locale,
    fallbackLocale: 'zh-CN',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

afterEach(() => {
  cleanup();
  window.localStorage.clear();
});

describe('LocaleSwitch', () => {
  it('shows the target language for the current locale', () => {
    render(
      <I18nProvider i18n={createTestI18n('zh-CN')}>
        <LocaleSwitch />
      </I18nProvider>
    );

    const button = screen.getByRole('button', { name: '切换语言' });
    expect(button.textContent).toContain('EN');
    expect(button.classList.contains('ant-btn-text')).toBe(true);
    expect(button.querySelector('.lucide-globe')).not.toBeNull();
  });

  it('switches to English and back to Chinese', async () => {
    const i18n = createTestI18n('zh-CN');
    render(
      <I18nProvider i18n={i18n}>
        <LocaleSwitch />
      </I18nProvider>
    );

    fireEvent.click(screen.getByRole('button', { name: '切换语言' }));

    await waitFor(() => {
      expect(i18n.locale).toBe('en-US');
    });
    expect(window.localStorage.getItem('Locale-x122avmn')).toBe('en-US');
    expect(screen.getByRole('button', { name: 'Switch language' }).textContent).toContain('中文');

    fireEvent.click(screen.getByRole('button', { name: 'Switch language' }));

    await waitFor(() => {
      expect(i18n.locale).toBe('zh-CN');
    });
  });
});
