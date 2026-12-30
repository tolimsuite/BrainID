import { I18nProvider } from '@brainid/site-i18n/react';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  fetchAuthorizeInfo: vi.fn(),
  approveAuthorize: vi.fn(),
  denyAuthorize: vi.fn(),
  switchAuthorizeAccount: vi.fn(),
  replace: vi.fn()
}));

vi.mock('../src/modules/authorize/requests', () => ({
  fetchAuthorizeInfo: mocks.fetchAuthorizeInfo,
  approveAuthorize: mocks.approveAuthorize,
  denyAuthorize: mocks.denyAuthorize,
  switchAuthorizeAccount: mocks.switchAuthorizeAccount
}));

import { i18n } from '../src/locales';
import { AuthorizePage } from '../src/modules/authorize';

const originalLocation = window.location;

const baseInfo = {
  token: 'tok',
  appCode: 'acme',
  appName: 'Acme CRM',
  appIcon: '/icon.png',
  protocol: 'OIDC',
  user: {
    id: 'u1',
    username: 'alice',
    fullName: 'Alice Zhang',
    nickName: 'Ali',
    avatar: '/avatar.png'
  },
  scopes: ['openid', 'profile', 'custom_scope', 'profile']
};

function setAuthorizeLocation(search: string): void {
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: {
      pathname: '/authorize',
      search,
      origin: 'http://localhost:3000',
      href: `http://localhost:3000/authorize${search}`,
      replace: mocks.replace
    }
  });
}

function renderAuthorize() {
  return render(
    <I18nProvider i18n={i18n}>
      <AuthorizePage />
    </I18nProvider>
  );
}

beforeEach(() => {
  setAuthorizeLocation('?token=tok');
  mocks.fetchAuthorizeInfo.mockReset();
  mocks.approveAuthorize.mockReset();
  mocks.denyAuthorize.mockReset();
  mocks.switchAuthorizeAccount.mockReset();
  mocks.replace.mockReset();
});

afterEach(async () => {
  cleanup();
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: originalLocation
  });
  vi.restoreAllMocks();
  document.querySelectorAll('form').forEach((form) => form.remove());
  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 0));
  });
});

describe('AuthorizePage', () => {
  it('loads and renders the application, account and localized permissions', async () => {
    mocks.fetchAuthorizeInfo.mockResolvedValue({ success: true, result: baseInfo });
    renderAuthorize();

    expect(
      await screen.findByRole('heading', { level: 1, name: '授权登录' })
    ).toBeDefined();
    expect(mocks.fetchAuthorizeInfo).toHaveBeenCalledWith('tok');
    expect(screen.getByText('Acme CRM')).toBeDefined();
    expect(screen.getByText('Alice Zhang')).toBeDefined();
    expect(screen.getByText('@alice')).toBeDefined();
    expect(screen.getByText('登录并访问你的账号')).toBeDefined();
    expect(screen.getAllByText('确认你的身份标识（OpenID）')).toHaveLength(1);
    expect(screen.getByText('读取你的基本资料（姓名、昵称、头像等）')).toBeDefined();
    expect(screen.getByText('custom_scope')).toBeDefined();
    expect(screen.getByRole('button', { name: '同意授权' })).toBeDefined();
    expect(screen.getByRole('button', { name: '拒绝授权' })).toBeDefined();
    expect(screen.getByRole('button', { name: '切换账号' })).toBeDefined();
  });

  it('approves and follows the returned redirect URL', async () => {
    mocks.fetchAuthorizeInfo.mockResolvedValue({ success: true, result: baseInfo });
    mocks.approveAuthorize.mockResolvedValue({
      success: true,
      result: {
        token: 'tok',
        decision: 'approved',
        redirectUrl: 'https://app.example/callback?code=1'
      }
    });
    renderAuthorize();

    fireEvent.click(await screen.findByRole('button', { name: '同意授权' }));

    await waitFor(() => {
      expect(mocks.approveAuthorize).toHaveBeenCalledWith('tok');
    });
    await waitFor(() => {
      expect(mocks.replace).toHaveBeenCalledWith('https://app.example/callback?code=1');
    });
  });

  it('approves and submits the protocol POST form when no redirect URL is returned', async () => {
    const submitSpy = vi
      .spyOn(HTMLFormElement.prototype, 'submit')
      .mockImplementation(() => undefined);
    mocks.fetchAuthorizeInfo.mockResolvedValue({ success: true, result: baseInfo });
    mocks.approveAuthorize.mockResolvedValue({
      success: true,
      result: {
        token: 'tok',
        decision: 'approved',
        form: {
          action: 'https://app.example/saml/acs',
          method: 'POST',
          fields: [
            { name: 'SAMLResponse', value: 'abc' },
            { name: '_csrf', value: 'csrf-token' }
          ]
        }
      }
    });
    renderAuthorize();

    fireEvent.click(await screen.findByRole('button', { name: '同意授权' }));

    await waitFor(() => {
      expect(submitSpy).toHaveBeenCalledTimes(1);
    });
    expect(mocks.replace).not.toHaveBeenCalled();
  });

  it('redirects to login with the authorize return path when the session is missing', async () => {
    mocks.fetchAuthorizeInfo.mockRejectedValue({
      response: { status: 401, data: { success: false } }
    });
    renderAuthorize();

    await waitFor(() => {
      expect(mocks.replace).toHaveBeenCalledWith(
        '/login?redirect=%2Fauthorize%3Ftoken%3Dtok'
      );
    });
  });

  it('shows the envelope message when the authorization request is rejected', async () => {
    mocks.fetchAuthorizeInfo.mockRejectedValue({
      response: {
        status: 400,
        data: { success: false, message: '授权链接已过期' }
      }
    });
    renderAuthorize();

    expect(
      await screen.findByRole('heading', { level: 1, name: '无法加载授权请求' })
    ).toBeDefined();
    expect(screen.getByText('授权链接已过期')).toBeDefined();
    expect(screen.getByRole('button', { name: '返回登录' })).toBeDefined();
  });

  it('shows a network error and retries the authorization request', async () => {
    mocks.fetchAuthorizeInfo
      .mockRejectedValueOnce(new Error('Network Error'))
      .mockResolvedValueOnce({ success: true, result: baseInfo });
    renderAuthorize();

    expect(await screen.findByText('服务暂时不可用，请稍后重试。')).toBeDefined();
    fireEvent.click(screen.getByRole('button', { name: /重\s?试/ }));

    expect(
      await screen.findByRole('heading', { level: 1, name: '授权登录' })
    ).toBeDefined();
    expect(mocks.fetchAuthorizeInfo).toHaveBeenCalledTimes(2);
  });

  it('shows the missing state and returns to login without a token', async () => {
    setAuthorizeLocation('');
    renderAuthorize();

    expect(
      await screen.findByRole('heading', { level: 1, name: '缺少授权信息' })
    ).toBeDefined();
    expect(mocks.fetchAuthorizeInfo).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: '返回登录' }));
    expect(mocks.replace).toHaveBeenCalledWith('/login');
  });

  it('renders the denied state and switches account through the API', async () => {
    mocks.fetchAuthorizeInfo.mockResolvedValue({ success: true, result: baseInfo });
    mocks.denyAuthorize.mockResolvedValue({
      success: true,
      result: { token: 'tok', decision: 'denied' }
    });
    mocks.switchAuthorizeAccount.mockResolvedValue({
      success: true,
      result: { loginUrl: '/login?redirect=%2Fauthorize%3Ftoken%3Dtok' }
    });
    renderAuthorize();

    fireEvent.click(await screen.findByRole('button', { name: '拒绝授权' }));

    expect(
      await screen.findByRole('heading', { level: 1, name: '已拒绝授权' })
    ).toBeDefined();
    expect(screen.getByText(/你已拒绝 Acme CRM/)).toBeDefined();

    fireEvent.click(screen.getByRole('button', { name: '切换账号' }));
    await waitFor(() => {
      expect(mocks.switchAuthorizeAccount).toHaveBeenCalledWith('tok');
    });
    await waitFor(() => {
      expect(mocks.replace).toHaveBeenCalledWith('/login?redirect=%2Fauthorize%3Ftoken%3Dtok');
    });
  });

  it('follows the error redirect URL returned by a denial', async () => {
    mocks.fetchAuthorizeInfo.mockResolvedValue({ success: true, result: baseInfo });
    mocks.denyAuthorize.mockResolvedValue({
      success: true,
      result: {
        token: 'tok',
        decision: 'denied',
        errorRedirectUrl: 'https://app.example/?error=access_denied'
      }
    });
    renderAuthorize();

    fireEvent.click(await screen.findByRole('button', { name: '拒绝授权' }));

    await waitFor(() => {
      expect(mocks.replace).toHaveBeenCalledWith(
        'https://app.example/?error=access_denied'
      );
    });
  });
});
