import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { createI18n } from '../src/i18n';
import type { I18n } from '../src/i18n';
import {
  I18nProvider,
  LocaleToggle,
  useDocumentTitle,
  useInitialLocale,
  useLocale
} from '../src/react';

const messages = {
  'en-US': {
    app: { title: 'BrainID' },
    language: { switch: 'Switch language' }
  },
  'zh-CN': {
    app: { title: '统一认证' },
    language: { switch: '切换语言' }
  }
};

function createTestI18n(): I18n {
  return createI18n({ defaultLocale: 'en-US', fallbackLocale: 'zh-CN', messages });
}

function LocaleProbe() {
  return <span data-testid="locale">{useLocale()}</span>;
}

function TitleProbe() {
  useDocumentTitle();
  return null;
}

function InitialLocaleProbe() {
  return <span data-testid="ready">{String(useInitialLocale())}</span>;
}

afterEach(() => {
  cleanup();
  window.localStorage.clear();
  document.title = '';
  document.documentElement.lang = '';
});

describe('I18nProvider', () => {
  it('requires a provider for its hooks', () => {
    expect(() => render(<LocaleProbe />)).toThrow('useI18n requires an I18nProvider');
  });
});

describe('useLocale', () => {
  it('follows the locale of the injected i18n instance', async () => {
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <LocaleProbe />
      </I18nProvider>
    );

    expect(screen.getByTestId('locale').textContent).toBe('en-US');

    await act(async () => {
      await i18n.setLocale('zh-CN');
    });

    expect(screen.getByTestId('locale').textContent).toBe('zh-CN');
  });
});

describe('LocaleToggle', () => {
  it('switches to the next locale, persists it, and updates the document language', async () => {
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <LocaleToggle />
        <LocaleProbe />
      </I18nProvider>
    );

    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Switch language' }));
    });

    expect(i18n.locale).toBe('zh-CN');
    expect(window.localStorage.getItem('brainid.locale')).toBe('zh-CN');
    expect(document.documentElement.lang).toBe('zh-CN');
    expect(screen.getByTestId('locale').textContent).toBe('zh-CN');
    expect(screen.getByRole('button', { name: '切换语言' }).textContent).toContain('EN');
  });
});

describe('useDocumentTitle', () => {
  it('writes the application title for the active locale', async () => {
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <TitleProbe />
      </I18nProvider>
    );

    expect(document.title).toBe('BrainID');

    await act(async () => {
      await i18n.setLocale('zh-CN');
    });

    expect(document.title).toBe('统一认证');
  });
});

describe('useInitialLocale', () => {
  it('activates the stored locale before reporting ready', async () => {
    window.localStorage.setItem('brainid.locale', 'zh-CN');
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <InitialLocaleProbe />
      </I18nProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('ready').textContent).toBe('true');
    });
    expect(i18n.locale).toBe('zh-CN');
    expect(document.documentElement.lang).toBe('zh-CN');
  });
});