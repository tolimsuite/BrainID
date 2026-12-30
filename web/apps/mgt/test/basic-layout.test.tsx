import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  useAuth: vi.fn(),
  hasPermission: vi.fn((code: string) => Boolean(code)),
  push: vi.fn()
}));

vi.mock('@brainid/site-authentication/react', () => ({
  useAuth: mocks.useAuth
}));

vi.mock('../src/components/administrator-permission', () => ({
  useAdministratorPermission: () => ({
    roles: [],
    permissions: ['*'],
    status: 'ready',
    loading: false,
    hasPermission: mocks.hasPermission
  })
}));

vi.mock('@@/exports', () => ({
  useLocation: () => ({ pathname: '/dashboard' }),
  Outlet: () => null
}));

vi.mock('@@/core/history', () => ({
  history: { push: mocks.push }
}));

import { BasicLayout } from '../src/layouts/basic-layout';
import { i18n } from '../src/locales';

beforeEach(() => {
  mocks.useAuth.mockReturnValue({
    currentUser: { username: 'admin', fullName: '林知远' },
    loading: false,
    logout: vi.fn(async () => undefined)
  });
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

function renderLayout() {
  return render(
    <I18nProvider i18n={i18n}>
      <App>
        <BasicLayout />
      </App>
    </I18nProvider>
  );
}

describe('BasicLayout', () => {
  it('replaces the default sider trigger with an accessible collapse control', () => {
    renderLayout();

    const collapse = screen.getByRole('button', { name: '收起侧栏' });
    expect(collapse.getAttribute('aria-expanded')).toBe('true');
    expect(document.querySelector('.ant-pro-sider-collapsed-button')).toBeNull();

    fireEvent.click(collapse);

    const expand = screen.getByRole('button', { name: '展开侧栏' });
    expect(expand.getAttribute('aria-expanded')).toBe('false');
    expect(document.querySelector('.ant-pro-sider')?.classList.contains('ant-pro-sider-collapsed')).toBe(true);
    expect(mocks.push).not.toHaveBeenCalled();

    fireEvent.click(expand);
    expect(screen.getByRole('button', { name: '收起侧栏' }).getAttribute('aria-expanded')).toBe('true');
  });

  it('stretches the collapsed menu title to the circular row height for vertical centering', () => {
    renderLayout();

    fireEvent.click(screen.getByRole('button', { name: '收起侧栏' }));

    const title = document.querySelector<HTMLElement>(".ant-pro-base-menu-vertical-item-title-collapsed");
    expect(title).not.toBeNull();
    expect(getComputedStyle(title!).height).toBe('100%');
  });

  it('keeps theme, language and account controls inside the sider footer', () => {
    renderLayout();

    const footer = document.querySelector('.ant-pro-sider-footer');
    expect(footer).not.toBeNull();
    expect(screen.getByRole('button', { name: '切换主题' })).toBeDefined();
    expect(screen.getByRole('button', { name: '切换语言' })).toBeDefined();
    expect(screen.getByRole('button', { name: '林知远' })).toBeDefined();
    expect(footer?.contains(screen.getByRole('button', { name: '切换主题' }))).toBe(true);
    expect(footer?.contains(screen.getByRole('button', { name: '切换语言' }))).toBe(true);
    expect(footer?.contains(screen.getByRole('button', { name: '林知远' }))).toBe(true);
    expect(screen.getByRole('button', { name: '切换语言' }).classList.contains('ant-btn-text')).toBe(true);
    expect(screen.getByRole('button', { name: '切换语言' }).classList.contains('ant-btn-default')).toBe(false);
  });
});
