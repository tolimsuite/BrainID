import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { createI18n } from '../src/i18n';
import type { I18n } from '../src/i18n';
import { LOCALE_COOKIE_NAME } from '../src/locale';
import {
  I18nProvider,
  useClientLocaleSync,
  useDocumentTitle,
  useLocale,
  useLocaleSwitcher,
  useTranslation
} from '../src/react';

const messages = {
  'en-US': {
    app: { title: 'BrainID' }
  },
  'zh-CN': {
    app: { title: '统一认证' }
  }
};

function createTestI18n(): I18n {
  return createI18n({ defaultLocale: 'en-US', fallbackLocale: 'zh-CN', messages });
}

function LocaleProbe() {
  const locale = useLocale();
  const switchLocale = useLocaleSwitcher();
  return (
    <button data-testid="locale" type="button" onClick={() => void switchLocale('zh-CN')}>
      {locale}
    </button>
  );
}

function TitleProbe() {
  useDocumentTitle();
  return null;
}

function ClientSyncProbe() {
  useClientLocaleSync();
  return <span data-testid="locale">{useLocale()}</span>;
}

function TranslationProbe() {
  const t = useTranslation();
  return <span data-testid="label">{t('app.title')}</span>;
}

function clearCookies(): void {
  for (const cookie of document.cookie.split(';')) {
    const name = cookie.split('=')[0]?.trim();
    if (name) {
      document.cookie = `${name}=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/`;
    }
  }
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  window.localStorage.clear();
  clearCookies();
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

describe('useLocaleSwitcher', () => {
  it('persists the locale, updates the document language, and switches', async () => {
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <LocaleProbe />
      </I18nProvider>
    );

    await act(async () => {
      fireEvent.click(screen.getByTestId('locale'));
    });

    expect(i18n.locale).toBe('zh-CN');
    expect(window.localStorage.getItem(LOCALE_COOKIE_NAME)).toBe('zh-CN');
    expect(document.cookie).toContain(`${LOCALE_COOKIE_NAME}=zh-CN`);
    expect(document.documentElement.lang).toBe('zh-CN');
    expect(screen.getByTestId('locale').textContent).toBe('zh-CN');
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

describe('useTranslation', () => {
  it('translates and re-renders after a locale change', async () => {
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <TranslationProbe />
      </I18nProvider>
    );

    expect(screen.getByTestId('label').textContent).toBe('BrainID');

    await act(async () => {
      await i18n.setLocale('zh-CN');
    });

    expect(screen.getByTestId('label').textContent).toBe('统一认证');
  });
});

describe('useClientLocaleSync', () => {
  it('activates the stored locale after mounting', async () => {
    window.localStorage.setItem(LOCALE_COOKIE_NAME, 'zh-CN');
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <ClientSyncProbe />
      </I18nProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('locale').textContent).toBe('zh-CN');
    });
    expect(document.documentElement.lang).toBe('zh-CN');
  });

  it('sets the document language when the resolved locale already matches the active locale', async () => {
    window.localStorage.setItem(LOCALE_COOKIE_NAME, 'en-US');
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <ClientSyncProbe />
      </I18nProvider>
    );

    await waitFor(() => {
      expect(document.documentElement.lang).toBe('en-US');
    });
    expect(document.cookie).toContain(`${LOCALE_COOKIE_NAME}=en-US`);
  });

  it('persists the system-detected locale on first mount', async () => {
    vi.stubGlobal('navigator', { languages: ['zh-CN'], language: 'zh-CN' });
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <ClientSyncProbe />
      </I18nProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('locale').textContent).toBe('zh-CN');
    });
    expect(window.localStorage.getItem(LOCALE_COOKIE_NAME)).toBe('zh-CN');
    expect(document.cookie).toContain(`${LOCALE_COOKIE_NAME}=zh-CN`);
    expect(document.documentElement.lang).toBe('zh-CN');
  });

  it('persists the resolved locale when it already matches the active locale', async () => {
    vi.stubGlobal('navigator', { languages: ['en-US'], language: 'en-US' });
    const i18n = createTestI18n();
    render(
      <I18nProvider i18n={i18n}>
        <ClientSyncProbe />
      </I18nProvider>
    );

    await waitFor(() => {
      expect(window.localStorage.getItem(LOCALE_COOKIE_NAME)).toBe('en-US');
    });
    expect(document.cookie).toContain(`${LOCALE_COOKIE_NAME}=en-US`);
  });
});
