import { createI18n } from '@brainid/site-i18n';
import type { I18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { AvatarDropdown } from '../src/components/right-content';
import RightContent from '../src/components/right-content';
import { siteUiLocales } from '../src/locales';

function createTestI18n(locale = 'zh-CN'): I18n {
  return createI18n({ defaultLocale: locale, fallbackLocale: 'zh-CN', messages: siteUiLocales });
}

function renderWithI18n(ui: React.ReactElement, i18n: I18n = createTestI18n()) {
  return render(<I18nProvider i18n={i18n}>{ui}</I18nProvider>);
}

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('AvatarDropdown', () => {
  it('shows a spinner while the user is unavailable', () => {
    const { container } = renderWithI18n(<AvatarDropdown />);

    expect(container.querySelector('.ant-spin')).not.toBeNull();
  });

  it('renders the trigger and menu for a signed-in user', async () => {
    renderWithI18n(
      <AvatarDropdown currentUser={{ username: 'admin' }} onProfile={vi.fn()}>
        <span>avatar</span>
      </AvatarDropdown>
    );

    fireEvent.mouseEnter(screen.getByText('avatar'));

    expect(await screen.findByText('我的账户')).toBeDefined();
    expect(screen.getByText('退出登录')).toBeDefined();
  });

  it('invokes the profile and logout handlers', async () => {
    const onProfile = vi.fn();
    const onLogout = vi.fn();
    renderWithI18n(
      <AvatarDropdown currentUser={{ username: 'admin' }} onProfile={onProfile} onLogout={onLogout}>
        <span>avatar</span>
      </AvatarDropdown>
    );

    fireEvent.mouseEnter(screen.getByText('avatar'));
    fireEvent.click(await screen.findByText('退出登录'));
    expect(onLogout).toHaveBeenCalledTimes(1);

    fireEvent.mouseEnter(screen.getByText('avatar'));
    fireEvent.click(await screen.findByText('我的账户'));
    expect(onProfile).toHaveBeenCalledTimes(1);
  });
});

describe('RightContent', () => {
  it('renders about, language switch, and avatar', () => {
    renderWithI18n(
      <RightContent currentUser={{ username: 'admin' }}>
        <span>avatar</span>
      </RightContent>
    );

    expect(screen.getByRole('button', { name: '关于' })).toBeDefined();
    expect(screen.getByRole('button', { name: 'language' })).toBeDefined();
    expect(screen.getByText('avatar')).toBeDefined();
  });

  it('switches the locale from the language menu', async () => {
    const i18n = createTestI18n();
    renderWithI18n(
      <RightContent currentUser={{ username: 'admin' }}>
        <span>avatar</span>
      </RightContent>,
      i18n
    );

    fireEvent.mouseEnter(screen.getByRole('button', { name: 'language' }));
    fireEvent.click(await screen.findByText('EN'));

    await waitFor(() => {
      expect(i18n.locale).toBe('en-US');
    });
  });
});
