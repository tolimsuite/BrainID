import '@testing-library/jest-dom/vitest';

import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { message } from 'antd';
import { act, cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { siteUiLocales } from '../src/locales';
import { SiteThemeProvider } from '../src/theme/provider';
import {
  SITE_ACCENT_CSS_VARIABLES,
  getSiteThemeConfig,
  useThemeStore
} from '../src/theme/theme';
import { ThemeToggle } from '../src/theme/theme-toggle';

const originalMatchMedia = window.matchMedia;

function mockPrefersDark(matches: boolean): void {
  window.matchMedia = vi.fn().mockImplementation((query: string) => ({
    matches: query === '(prefers-color-scheme: dark)' && matches,
    media: query,
    onchange: null,
    addListener: vi.fn(),
    removeListener: vi.fn(),
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    dispatchEvent: vi.fn()
  })) as unknown as typeof window.matchMedia;
}

function renderToggle() {
  const i18n = createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: siteUiLocales
  });

  return render(
    <I18nProvider i18n={i18n}>
      <SiteThemeProvider>
        <ThemeToggle />
      </SiteThemeProvider>
    </I18nProvider>
  );
}

beforeEach(() => {
  window.localStorage.clear();
  useThemeStore.setState({ mode: 'system', explicit: false, primaryColor: '' });
  mockPrefersDark(false);
  document.documentElement.removeAttribute('data-theme');
  for (const name of SITE_ACCENT_CSS_VARIABLES) {
    document.documentElement.style.removeProperty(name);
  }
});

afterEach(() => {
  cleanup();
  window.matchMedia = originalMatchMedia;
});

describe('site theme foundation', () => {
  it('maps the QwenPaw-inspired accents for light and dark themes', () => {
    const light = getSiteThemeConfig('light');
    const dark = getSiteThemeConfig('dark');

    expect(light.token?.colorPrimary).toBe('#ff7f16');
    expect(dark.token?.colorPrimary).toBe('#ff9d4d');
    expect(light.token?.colorBgLayout).toBe('#f9f8f4');
    expect(dark.token?.colorBgLayout).toBe('#141414');
    expect(light.token?.fontFamily).toContain('system-ui');
    expect(light.components?.Button?.primaryColor).toBe('#ffffff');
    expect(dark.components?.Button?.primaryColor).toBe('#ffffff');
    expect(light.components?.Button?.solidTextColor).toBe('#ffffff');
  });

  it('applies the resolved system preference to the document', () => {
    mockPrefersDark(true);
    renderToggle();

    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
    expect(document.documentElement.style.colorScheme).toBe('dark');
  });

  it('switches theme from the menu and persists the choice', async () => {
    const user = userEvent.setup();
    renderToggle();

    await user.click(screen.getByRole('button', { name: '切换主题' }));
    await user.click(await screen.findByText('深色'));

    await waitFor(() => {
      expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
    });
    expect(useThemeStore.getState().mode).toBe('dark');
    expect(window.localStorage.getItem('brainid-theme')).toContain('"mode":"dark"');
  });

  it('keeps an explicit theme instead of the system preference', () => {
    mockPrefersDark(true);
    useThemeStore.setState({ mode: 'light' });

    renderToggle();

    expect(document.documentElement).toHaveAttribute('data-theme', 'light');
  });

  it('falls back to the system theme when the persisted mode is invalid', async () => {
    window.localStorage.setItem(
      'brainid-theme',
      JSON.stringify({ state: { mode: 'bogus' }, version: 1 })
    );
    await useThemeStore.persist.rehydrate();
    mockPrefersDark(true);
    renderToggle();

    expect(useThemeStore.getState().mode).toBe('system');
    expect(document.documentElement.dataset.theme).toBe('dark');
  });

  it('overrides accent tokens with a valid configured primary color without changing dark surfaces', () => {
    const light = getSiteThemeConfig('light', '#1a66ff');
    const dark = getSiteThemeConfig('dark', '#1a66ff');

    expect(light.token?.colorPrimary).toBe('#1a66ff');
    expect(dark.token?.colorPrimary).toBe('#1a66ff');
    expect(dark.token?.colorBgLayout).toBe('#141414');
    expect(light.token?.colorBgLayout).toBe('#f9f8f4');
    expect(getSiteThemeConfig('light', 'not-a-color').token?.colorPrimary).toBe('#ff7f16');
    expect(getSiteThemeConfig('dark', '#12345').token?.colorPrimary).toBe('#ff9d4d');
  });

  it('sets and clears the configured accent CSS variables', async () => {
    useThemeStore.setState({ mode: 'light', explicit: true, primaryColor: '#1a66ff' });
    render(
      <SiteThemeProvider>
        <span>content</span>
      </SiteThemeProvider>
    );

    expect(document.documentElement.style.getPropertyValue('--brainid-accent')).toBe('#1a66ff');
    expect(document.documentElement.style.getPropertyValue('--brainid-accent-soft')).not.toBe('');

    act(() => {
      useThemeStore.setState({ primaryColor: '' });
    });

    await waitFor(() => {
      expect(document.documentElement.style.getPropertyValue('--brainid-accent')).toBe('');
    });
  });

  it('renders static feedback inside the resolved theme', async () => {
    useThemeStore.setState({ mode: 'dark' });
    renderToggle();

    message.error('Theme feedback');
    try {
      const notice = await screen.findByText('Theme feedback');
      const wrapper = notice.closest('.ant-message-notice-wrapper');

      expect(wrapper).not.toBeNull();
      expect(getComputedStyle(wrapper as Element).getPropertyValue('--ant-color-bg-elevated').trim()).toBe(
        '#262626'
      );
      expect(getComputedStyle(wrapper as Element).color).toBe('rgba(255, 255, 255, 0.85)');
    } finally {
      message.destroy();
    }
  });
});
