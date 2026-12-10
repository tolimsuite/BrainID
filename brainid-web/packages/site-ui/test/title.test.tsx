import { createI18n } from '@brainid/site-i18n';
import type { I18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import type { ReactElement } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { Title } from '../src/components/title';
import { siteUiLocales } from '../src/locales';

function createTestI18n(locale = 'zh-CN'): I18n {
  return createI18n({ defaultLocale: locale, fallbackLocale: 'zh-CN', messages: siteUiLocales });
}

function renderWithI18n(ui: ReactElement, i18n: I18n = createTestI18n()) {
  return render(<I18nProvider i18n={i18n}>{ui}</I18nProvider>);
}

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('Title', () => {
  it('renders the title and the aside content', () => {
    renderWithI18n(<Title title="Users" aside={<span>side content</span>} />);

    expect(screen.getByText('Users')).toBeDefined();
    expect(screen.getByText('side content')).toBeDefined();
  });

  it('hides the back button by default', () => {
    renderWithI18n(<Title title="Users" />);

    expect(screen.queryByRole('button')).toBeNull();
  });

  it('renders the localized back label', () => {
    renderWithI18n(<Title title="Users" hasBack />);

    expect(screen.getByRole('button', { name: /返\s?回/ })).toBeDefined();
  });

  it('renders the English back label for the en-US locale', () => {
    renderWithI18n(<Title title="Users" hasBack />, createTestI18n('en-US'));

    expect(screen.getByRole('button', { name: 'Back' })).toBeDefined();
  });

  it('re-renders the back label after a locale change', async () => {
    const i18n = createTestI18n();
    renderWithI18n(<Title title="Users" hasBack />, i18n);

    await act(async () => {
      await i18n.setLocale('en-US');
    });

    expect(screen.getByRole('button', { name: 'Back' })).toBeDefined();
  });

  it('calls the provided back handler', () => {
    const onBack = vi.fn();
    renderWithI18n(<Title title="Users" hasBack onBack={onBack} />);

    fireEvent.click(screen.getByRole('button', { name: /返\s?回/ }));

    expect(onBack).toHaveBeenCalledTimes(1);
  });

  it('falls back to browser history when no handler is provided', () => {
    const back = vi.spyOn(window.history, 'back').mockImplementation(() => {});
    renderWithI18n(<Title title="Users" hasBack />);

    fireEvent.click(screen.getByRole('button', { name: /返\s?回/ }));

    expect(back).toHaveBeenCalledTimes(1);
  });
});
