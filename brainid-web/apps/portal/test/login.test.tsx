import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('../src/requests', () => ({
  fetchSessionStatus: vi.fn()
}));

vi.mock('../src/modules/login/requests', () => ({
  authService: { login: vi.fn() },
  fetchLoginConfig: vi.fn(),
  sendLoginOtp: vi.fn(),
  otpLogin: vi.fn(),
  bindIdp: vi.fn(),
  sendForgetPasswordCode: vi.fn(),
  prepareForgetPassword: vi.fn(),
  resetForgottenPassword: vi.fn(),
  redirectTo: vi.fn(),
  redirectToJump: vi.fn()
}));

import { i18n } from '../src/locales';
import { LoginPage } from '../src/modules/login';
import * as requests from '../src/modules/login/requests';
import * as sharedRequests from '../src/requests';

const mockedShared = sharedRequests as unknown as {
  fetchSessionStatus: ReturnType<typeof vi.fn>;
};

const mocked = requests as unknown as {
  authService: { login: ReturnType<typeof vi.fn> };
  fetchLoginConfig: ReturnType<typeof vi.fn>;
  sendLoginOtp: ReturnType<typeof vi.fn>;
  otpLogin: ReturnType<typeof vi.fn>;
  bindIdp: ReturnType<typeof vi.fn>;
  sendForgetPasswordCode: ReturnType<typeof vi.fn>;
  prepareForgetPassword: ReturnType<typeof vi.fn>;
  resetForgottenPassword: ReturnType<typeof vi.fn>;
  redirectTo: ReturnType<typeof vi.fn>;
  redirectToJump: ReturnType<typeof vi.fn>;
};

function renderLogin(search = '') {
  window.history.replaceState({}, '', `/login${search}`);
  return render(
    <I18nProvider i18n={i18n}>
      <LoginPage />
    </I18nProvider>
  );
}

async function fillAccountAndSubmit(username = 'admin', password = 'secret') {
  fireEvent.change(await screen.findByPlaceholderText('请输入用户名 / +区号手机号 / 邮箱'), {
    target: { value: username }
  });
  fireEvent.change(await screen.findByPlaceholderText('请输入登录密码'), {
    target: { value: password }
  });
  fireEvent.click(await screen.findByRole('button', { name: /登\s?录/ }));
}

beforeEach(() => {
  mocked.authService.login.mockReset();
  mockedShared.fetchSessionStatus.mockReset();
  mocked.fetchLoginConfig.mockReset();
  mocked.sendLoginOtp.mockReset();
  mocked.otpLogin.mockReset();
  mocked.bindIdp.mockReset();
  mocked.sendForgetPasswordCode.mockReset();
  mocked.prepareForgetPassword.mockReset();
  mocked.resetForgottenPassword.mockReset();
  mocked.redirectTo.mockReset();
  mocked.redirectToJump.mockReset();
  mockedShared.fetchSessionStatus.mockResolvedValue({ authenticated: false });
  mocked.fetchLoginConfig.mockResolvedValue([]);
});

afterEach(cleanup);

describe('LoginPage', () => {
  it('renders the login form for anonymous visitors', async () => {
    renderLogin();

    expect(
      await screen.findByPlaceholderText('请输入用户名 / +区号手机号 / 邮箱')
    ).toBeDefined();
    expect(await screen.findByPlaceholderText('请输入登录密码')).toBeDefined();
  });

  it('redirects authenticated visitors to the redirect target', async () => {
    mockedShared.fetchSessionStatus.mockResolvedValue({ authenticated: true });
    renderLogin('?redirect_uri=https%3A%2F%2Fexample.com%2Fcb');

    await waitFor(() => {
      expect(mocked.redirectTo).toHaveBeenCalledWith('https://example.com/cb');
    });
  });

  it('logs in and redirects to the redirect target', async () => {
    mocked.authService.login.mockResolvedValue({ success: true });
    renderLogin('?redirect_uri=https%3A%2F%2Fexample.com%2Fcb');

    await fillAccountAndSubmit('admin', 'secret');

    await waitFor(() => {
      expect(mocked.authService.login).toHaveBeenCalledWith({
        username: 'admin',
        password: 'secret',
        rememberMe: false,
        redirectUri: 'https://example.com/cb'
      });
    });
    expect(mocked.redirectToJump).toHaveBeenCalled();
    expect(mocked.redirectTo).not.toHaveBeenCalled();
  });

  it('redirects to the reset-password page when the initial password must be changed', async () => {
    mocked.authService.login.mockResolvedValue({ success: true });
    mockedShared.fetchSessionStatus
      .mockResolvedValueOnce({ authenticated: false })
      .mockResolvedValueOnce({ authenticated: true, status: 'require_reset_password' });
    renderLogin();

    await fillAccountAndSubmit();

    await waitFor(() => {
      expect(mocked.redirectTo).toHaveBeenCalledWith('/reset-password');
    });
    expect(mocked.redirectToJump).not.toHaveBeenCalled();
  });

  it('defaults the redirect target to the portal root', async () => {
    mocked.authService.login.mockResolvedValue({ success: true });
    renderLogin();

    await fillAccountAndSubmit();

    await waitFor(() => {
      expect(mocked.authService.login).toHaveBeenCalledWith(
        expect.objectContaining({ redirectUri: '/' })
      );
    });
    expect(mocked.redirectToJump).toHaveBeenCalled();
  });

  it('retries once when the signature check fails', async () => {
    mocked.authService.login
      .mockResolvedValueOnce({ success: false, status: 'EX900005' })
      .mockResolvedValueOnce({ success: true });
    renderLogin();

    await fillAccountAndSubmit();

    await waitFor(() => {
      expect(mocked.authService.login).toHaveBeenCalledTimes(2);
    });
    expect(mocked.redirectToJump).toHaveBeenCalled();
  });

  it('shows the server error message on failure', async () => {
    mocked.authService.login.mockResolvedValue({
      success: false,
      message: '用户名或密码错误'
    });
    renderLogin();

    await fillAccountAndSubmit();

    expect(await screen.findByText('用户名或密码错误')).toBeDefined();
    expect(mocked.redirectTo).not.toHaveBeenCalled();
  });

  it('shows a friendly message for transport failures', async () => {
    mocked.authService.login.mockRejectedValue(new Error('Request failed with status code 502'));
    renderLogin();

    await fillAccountAndSubmit();

    expect(await screen.findByText('服务暂时不可用，请稍后重试')).toBeDefined();
    expect(mocked.redirectTo).not.toHaveBeenCalled();
  });

  it('renders the identity provider shortcuts from the login config', async () => {
    mocked.fetchLoginConfig.mockResolvedValue([
      { code: 'dingtalk', name: '钉钉', type: 'dingtalk', authorizationUri: '/oauth/dingtalk' }
    ]);
    renderLogin();

    expect(await screen.findByText('其他登录方式')).toBeDefined();
  });

  it('signs in with a one-time code', async () => {
    mocked.otpLogin.mockResolvedValue({ success: true });
    renderLogin();

    fireEvent.click(await screen.findByRole('tab', { name: '验证码登录' }));
    fireEvent.change(await screen.findByPlaceholderText('请输入+区号手机号 / 邮箱'), {
      target: { value: 'admin@example.com' }
    });
    fireEvent.change(await screen.findByPlaceholderText('请输入验证码'), {
      target: { value: '123456' }
    });
    fireEvent.click(await screen.findByRole('button', { name: /登\s?录/ }));

    await waitFor(() => {
      expect(mocked.otpLogin).toHaveBeenCalledWith(true, {
        recipient: 'admin@example.com',
        code: '123456',
        rememberMe: false,
        redirectUri: '/'
      });
    });
    expect(mocked.redirectToJump).toHaveBeenCalled();
  });

  it('sends a one-time code to the recipient', async () => {
    mocked.sendLoginOtp.mockResolvedValue({ success: true });
    renderLogin();

    fireEvent.click(await screen.findByRole('tab', { name: '验证码登录' }));
    fireEvent.change(await screen.findByPlaceholderText('请输入+区号手机号 / 邮箱'), {
      target: { value: 'admin@example.com' }
    });
    fireEvent.click(await screen.findByRole('button', { name: '获取验证码' }));

    await waitFor(() => {
      expect(mocked.sendLoginOtp).toHaveBeenCalledWith(true, 'admin@example.com');
    });
  });

  it('binds the account when the identity is not bound yet', async () => {
    mocked.authService.login.mockResolvedValue({
      success: false,
      status: 'require_user_bind',
      message: 'require_user_bind'
    });
    mocked.bindIdp.mockResolvedValue({ success: true });
    renderLogin('?redirect_uri=https%3A%2F%2Fexample.com%2Fcb');

    await fillAccountAndSubmit('admin', 'secret');
    expect(await screen.findByText('身份绑定')).toBeDefined();

    fireEvent.change(await screen.findByPlaceholderText('请输入用户名 / +区号手机号 / 邮箱'), {
      target: { value: 'admin' }
    });
    fireEvent.change(await screen.findByPlaceholderText('请输入登录密码'), {
      target: { value: 'secret' }
    });
    fireEvent.click(await screen.findByRole('button', { name: /登\s?录/ }));

    await waitFor(() => {
      expect(mocked.bindIdp).toHaveBeenCalledWith(
        'admin',
        'secret',
        'https://example.com/cb'
      );
    });
    expect(mocked.redirectToJump).toHaveBeenCalled();
  });

  it('resets the password through the forget-password wizard', async () => {
    mocked.sendForgetPasswordCode.mockResolvedValue({ success: true });
    mocked.prepareForgetPassword.mockResolvedValue({ success: true });
    mocked.resetForgottenPassword.mockResolvedValue({ success: true });
    renderLogin();

    fireEvent.click(await screen.findByText('忘记密码'));
    expect(await screen.findByText('重置密码')).toBeDefined();

    fireEvent.change(await screen.findByPlaceholderText('请输入「+区号 手机号」 / 邮箱'), {
      target: { value: 'admin@example.com' }
    });
    fireEvent.change(await screen.findByPlaceholderText('请输入验证码'), {
      target: { value: '123456' }
    });
    fireEvent.click(await screen.findByRole('button', { name: '下一步' }));

    await waitFor(() => {
      expect(mocked.prepareForgetPassword).toHaveBeenCalledWith('admin@example.com', '123456');
    });

    fireEvent.change(await screen.findByPlaceholderText('请输入新密码'), {
      target: { value: 'newpass' }
    });
    fireEvent.change(await screen.findByPlaceholderText('请确认新密码'), {
      target: { value: 'newpass' }
    });
    fireEvent.click(await screen.findByRole('button', { name: '下一步' }));

    await waitFor(() => {
      expect(mocked.resetForgottenPassword).toHaveBeenCalledWith('newpass');
    });
    expect(await screen.findByText('重置成功')).toBeDefined();
  });
});
