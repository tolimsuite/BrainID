import { I18nProvider } from '@brainid/site-i18n/react';
import { SystemConfigProvider } from '@brainid/site-ui';
import type { SystemBranding } from '@brainid/site-ui';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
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
  redirectToContinue: vi.fn(),
  fetchMfaChallenge: vi.fn(),
  sendMfaCode: vi.fn(),
  setupMfaTotp: vi.fn(),
  verifyMfaCode: vi.fn()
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
  redirectToContinue: ReturnType<typeof vi.fn>;
  fetchMfaChallenge: ReturnType<typeof vi.fn>;
  sendMfaCode: ReturnType<typeof vi.fn>;
  setupMfaTotp: ReturnType<typeof vi.fn>;
  verifyMfaCode: ReturnType<typeof vi.fn>;
};

function renderLogin(search = '') {
  window.history.replaceState({}, '', `/login${search}`);
  return render(
    <I18nProvider i18n={i18n}>
      <LoginPage />
    </I18nProvider>
  );
}

function renderBrandedLogin(branding: Partial<SystemBranding>) {
  window.history.replaceState({}, '', '/login');
  return render(
    <I18nProvider i18n={i18n}>
      <SystemConfigProvider loader={() => Promise.resolve(branding)}>
        <LoginPage />
      </SystemConfigProvider>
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
  mocked.redirectToContinue.mockReset();
  mocked.fetchMfaChallenge.mockReset();
  mocked.sendMfaCode.mockReset();
  mocked.setupMfaTotp.mockReset();
  mocked.verifyMfaCode.mockReset();
  mockedShared.fetchSessionStatus.mockResolvedValue({ authenticated: false });
  mocked.fetchMfaChallenge.mockResolvedValue(undefined);
  mocked.fetchLoginConfig.mockResolvedValue([]);
});

afterEach(async () => {
  cleanup();
  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 0));
  });
});

describe('LoginPage', () => {
  it('renders the login form for anonymous visitors', async () => {
    renderLogin();

    expect(await screen.findByPlaceholderText('请输入用户名 / +区号手机号 / 邮箱')).toBeDefined();
    expect(await screen.findByPlaceholderText('请输入登录密码')).toBeDefined();
    expect(await screen.findByRole('link', { name: '忘记密码' })).toHaveProperty('href');
  });

  it('continues the saved authorization request for authenticated visitors', async () => {
    mockedShared.fetchSessionStatus.mockResolvedValue({ authenticated: true });
    renderLogin();

    await waitFor(() => {
      expect(mocked.redirectToContinue).toHaveBeenCalled();
    });
  });

  it('logs in and continues the saved authorization request', async () => {
    mocked.authService.login.mockResolvedValue({ success: true });
    renderLogin();

    await fillAccountAndSubmit('admin', 'secret');

    await waitFor(() => {
      expect(mocked.authService.login).toHaveBeenCalledWith({
        username: 'admin',
        password: 'secret',
        rememberMe: false
      });
    });
    expect(mocked.redirectToContinue).toHaveBeenCalled();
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
    expect(mocked.redirectToContinue).not.toHaveBeenCalled();
  });

  it('carries a safe redirect to reset-password when the initial password must be changed', async () => {
    mocked.authService.login.mockResolvedValue({ success: true });
    mockedShared.fetchSessionStatus
      .mockResolvedValueOnce({ authenticated: false })
      .mockResolvedValueOnce({ authenticated: true, status: 'require_reset_password' });
    renderLogin('?redirect=%2Fauthorize%3Ftoken%3Dabc');

    await fillAccountAndSubmit();

    await waitFor(() => {
      expect(mocked.redirectTo).toHaveBeenCalledWith(
        '/reset-password?redirect=%2Fauthorize%3Ftoken%3Dabc'
      );
    });
    expect(mocked.redirectToContinue).not.toHaveBeenCalled();
  });

  it('does not carry a dot-segment bypass redirect to reset-password', async () => {
    mocked.authService.login.mockResolvedValue({ success: true });
    mockedShared.fetchSessionStatus
      .mockResolvedValueOnce({ authenticated: false })
      .mockResolvedValueOnce({ authenticated: true, status: 'require_reset_password' });
    renderLogin('?redirect=%2F..%2F%2Fevil.com');

    await fillAccountAndSubmit();

    await waitFor(() => {
      expect(mocked.redirectTo).toHaveBeenCalledWith('/reset-password');
    });
    expect(mocked.redirectToContinue).not.toHaveBeenCalled();
  });

  it('carries a safe redirect to reset-password after MFA requires a password reset', async () => {
    mocked.fetchMfaChallenge.mockResolvedValue({ methods: ['SMS'], totpBound: false });
    mocked.verifyMfaCode.mockResolvedValue({ success: true });
    mockedShared.fetchSessionStatus
      .mockResolvedValueOnce({ authenticated: false })
      .mockResolvedValueOnce({ authenticated: true, status: 'require_reset_password' });
    renderLogin('?redirect=%2Fauthorize%3Ftoken%3Dabc');

    expect(await screen.findByText('二次验证')).toBeDefined();
    fireEvent.change(await screen.findByPlaceholderText('请输入 6 位验证码'), {
      target: { value: '123456' }
    });
    fireEvent.click(await screen.findByRole('button', { name: /^验\s?证$/ }));

    await waitFor(() => {
      expect(mocked.redirectTo).toHaveBeenCalledWith(
        '/reset-password?redirect=%2Fauthorize%3Ftoken%3Dabc'
      );
    });
    expect(mocked.redirectToContinue).not.toHaveBeenCalled();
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
    expect(mocked.redirectToContinue).toHaveBeenCalled();
  });

  it('shows the server error message on failure', async () => {
    mocked.authService.login.mockResolvedValue({
      success: false,
      message: '用户名或密码错误'
    });
    renderLogin();

    await fillAccountAndSubmit();

    expect(await screen.findByText('用户名或密码错误')).toBeDefined();
    expect(mocked.redirectToContinue).not.toHaveBeenCalled();
  });

  it('continues to MFA and completes a verification code challenge', async () => {
    mocked.authService.login.mockResolvedValue({
      success: false,
      status: 'require_mfa',
      message: 'require_mfa'
    });
    mocked.fetchMfaChallenge
      .mockResolvedValueOnce(undefined)
      .mockResolvedValue({
        methods: ['SMS', 'EMAIL'],
        totpBound: false
      });
    mocked.sendMfaCode.mockResolvedValue({ success: true });
    mocked.verifyMfaCode.mockResolvedValue({ success: true });
    renderLogin();

    await fillAccountAndSubmit('admin', 'secret');
    expect(await screen.findByText('二次验证')).toBeDefined();

    fireEvent.click(await screen.findByRole('button', { name: '发送验证码' }));
    await waitFor(() => {
      expect(mocked.sendMfaCode).toHaveBeenCalledWith('SMS');
    });

    fireEvent.change(await screen.findByPlaceholderText('请输入 6 位验证码'), {
      target: { value: '123456' }
    });
    fireEvent.click(await screen.findByRole('button', { name: /^验\s?证$/ }));

    await waitFor(() => {
      expect(mocked.verifyMfaCode).toHaveBeenCalledWith('SMS', '123456');
      expect(mocked.redirectToContinue).toHaveBeenCalled();
    });
  });

  it('restores an unfinished MFA challenge when the login page reloads', async () => {
    mocked.fetchMfaChallenge.mockResolvedValue({
      methods: ['EMAIL'],
      totpBound: true
    });
    renderLogin();

    expect(await screen.findByText('二次验证')).toBeDefined();
    expect(await screen.findByText('邮箱验证码')).toBeDefined();
    expect(screen.queryByPlaceholderText('请输入登录密码')).toBeNull();
  });

  it('shows a warning when the pending challenge has no available method', async () => {
    mocked.fetchMfaChallenge.mockResolvedValue({
      methods: [],
      totpBound: false
    });
    renderLogin();

    expect(
      await screen.findByText('当前账户没有可用的二次验证方式，请联系管理员。')
    ).toBeDefined();
  });

  it('shows a friendly message for transport failures', async () => {
    mocked.authService.login.mockRejectedValue(new Error('Request failed with status code 502'));
    renderLogin();

    await fillAccountAndSubmit();

    expect(await screen.findByText('服务暂时不可用，请稍后重试')).toBeDefined();
    expect(mocked.redirectToContinue).not.toHaveBeenCalled();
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
        rememberMe: false
      });
    });
    expect(mocked.redirectToContinue).toHaveBeenCalled();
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

  it('uses the mail OTP channel for an email with RFC characters', async () => {
    mocked.otpLogin.mockResolvedValue({ success: true });
    renderLogin();

    fireEvent.click(await screen.findByRole('tab', { name: '验证码登录' }));
    fireEvent.change(await screen.findByPlaceholderText('请输入+区号手机号 / 邮箱'), {
      target: { value: "o'brien@example.com" }
    });
    fireEvent.change(await screen.findByPlaceholderText('请输入验证码'), {
      target: { value: '123456' }
    });
    fireEvent.click(await screen.findByRole('button', { name: /登\s?录/ }));

    await waitFor(() => {
      expect(mocked.otpLogin).toHaveBeenCalledWith(true, {
        recipient: "o'brien@example.com",
        code: '123456',
        rememberMe: false
      });
    });
  });

  it('sends a login code to an email with RFC characters through the mail endpoint', async () => {
    mocked.sendLoginOtp.mockResolvedValue({ success: true });
    renderLogin();

    fireEvent.click(await screen.findByRole('tab', { name: '验证码登录' }));
    fireEvent.change(await screen.findByPlaceholderText('请输入+区号手机号 / 邮箱'), {
      target: { value: "o'brien@example.com" }
    });
    fireEvent.click(await screen.findByRole('button', { name: '获取验证码' }));

    await waitFor(() => {
      expect(mocked.sendLoginOtp).toHaveBeenCalledWith(true, "o'brien@example.com");
    });
  });

  it('accepts an email with RFC characters in the forget-password flow', async () => {
    mocked.prepareForgetPassword.mockResolvedValue({ success: true });
    renderLogin();

    fireEvent.click(await screen.findByText('忘记密码'));
    fireEvent.change(await screen.findByPlaceholderText('请输入「+区号 手机号」 / 邮箱'), {
      target: { value: "o'brien@example.com" }
    });
    fireEvent.change(await screen.findByPlaceholderText('请输入验证码'), {
      target: { value: '123456' }
    });
    fireEvent.click(await screen.findByRole('button', { name: '下一步' }));

    await waitFor(() => {
      expect(mocked.prepareForgetPassword).toHaveBeenCalledWith(
        "o'brien@example.com",
        '123456'
      );
    });
  });

  it('binds the account when the identity is not bound yet', async () => {
    mocked.authService.login.mockResolvedValue({
      success: false,
      status: 'require_user_bind',
      message: 'require_user_bind'
    });
    mocked.bindIdp.mockResolvedValue({ success: true });
    renderLogin();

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
      expect(mocked.bindIdp).toHaveBeenCalledWith('admin', 'secret');
    });
    expect(mocked.redirectToContinue).toHaveBeenCalled();
  });

  it('resets the password through the forget-password wizard', async () => {
    mocked.sendForgetPasswordCode.mockResolvedValue({ success: true });
    mocked.prepareForgetPassword.mockResolvedValue({ success: true });
    mocked.resetForgottenPassword.mockResolvedValue({ success: true, result: true });
    renderLogin();

    fireEvent.click(await screen.findByText('忘记密码'));
    expect(await screen.findByText('重置密码')).toBeDefined();
    const codeLock = document.querySelector('main .anticon-lock svg');
    expect(codeLock?.getAttribute('fill')).toBe('currentColor');
    expect(codeLock?.querySelector('path[fill]')).toBeNull();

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

    await screen.findByPlaceholderText('请输入新密码');
    const passwordLocks = [...document.querySelectorAll('main .anticon-lock svg')];
    expect(passwordLocks).toHaveLength(2);
    for (const lock of passwordLocks) {
      expect(lock.getAttribute('fill')).toBe('currentColor');
      expect(lock.querySelector('path[fill]')).toBeNull();
    }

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

  it('returns to the verification step when the reset token is no longer valid', async () => {
    mocked.prepareForgetPassword.mockResolvedValue({ success: true });
    mocked.resetForgottenPassword.mockResolvedValue({ success: true, result: false });
    renderLogin();

    fireEvent.click(await screen.findByText('忘记密码'));
    fireEvent.change(await screen.findByPlaceholderText('请输入「+区号 手机号」 / 邮箱'), {
      target: { value: 'admin@example.com' }
    });
    fireEvent.change(await screen.findByPlaceholderText('请输入验证码'), {
      target: { value: '123456' }
    });
    fireEvent.click(await screen.findByRole('button', { name: '下一步' }));

    await screen.findByPlaceholderText('请输入新密码');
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
    expect(await screen.findByPlaceholderText('请输入「+区号 手机号」 / 邮箱')).toBeDefined();
    expect(screen.queryByText('重置成功')).toBeNull();
  });

  it('shows a network error and stays on the first step when the forget-password code request fails', async () => {
    mocked.prepareForgetPassword.mockRejectedValue(new Error('Request failed with status code 502'));
    renderLogin();

    fireEvent.click(await screen.findByText('忘记密码'));
    fireEvent.change(await screen.findByPlaceholderText('请输入「+区号 手机号」 / 邮箱'), {
      target: { value: 'admin@example.com' }
    });
    fireEvent.change(await screen.findByPlaceholderText('请输入验证码'), {
      target: { value: '123456' }
    });
    fireEvent.click(await screen.findByRole('button', { name: '下一步' }));

    expect((await screen.findAllByText('服务暂时不可用，请稍后重试')).length).toBeGreaterThan(0);
    expect(screen.getByPlaceholderText('请输入「+区号 手机号」 / 邮箱')).toBeDefined();
  });

  it('shows a network error and stays on the password step when resetting the password fails', async () => {
    mocked.prepareForgetPassword.mockResolvedValue({ success: true });
    mocked.resetForgottenPassword.mockRejectedValue(
      new Error('Request failed with status code 502')
    );
    renderLogin();

    fireEvent.click(await screen.findByText('忘记密码'));
    fireEvent.change(await screen.findByPlaceholderText('请输入「+区号 手机号」 / 邮箱'), {
      target: { value: 'admin@example.com' }
    });
    fireEvent.change(await screen.findByPlaceholderText('请输入验证码'), {
      target: { value: '123456' }
    });
    fireEvent.click(await screen.findByRole('button', { name: '下一步' }));

    fireEvent.change(await screen.findByPlaceholderText('请输入新密码'), {
      target: { value: 'newpass' }
    });
    fireEvent.change(await screen.findByPlaceholderText('请确认新密码'), {
      target: { value: 'newpass' }
    });
    fireEvent.click(await screen.findByRole('button', { name: '下一步' }));

    expect((await screen.findAllByText('服务暂时不可用，请稍后重试')).length).toBeGreaterThan(0);
    expect(screen.getByPlaceholderText('请输入新密码')).toBeDefined();
  });
  it('continues binding an IdP account with an MFA challenge when required', async () => {
    mocked.authService.login.mockResolvedValue({
      success: false,
      status: 'require_user_bind',
      message: 'require_user_bind'
    });
    mocked.bindIdp.mockResolvedValue({
      success: false,
      status: 'require_mfa',
      message: 'require_mfa'
    });
    mocked.fetchMfaChallenge
      .mockResolvedValueOnce(undefined)
      .mockResolvedValue({ methods: ['SMS'], totpBound: false });
    renderLogin();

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
      expect(mocked.bindIdp).toHaveBeenCalledWith('admin', 'secret');
    });
    expect(await screen.findByText('二次验证')).toBeDefined();
    expect(await screen.findByText('短信验证码')).toBeDefined();
  });

  it('notifies the IdP popup opener after MFA verification completes', async () => {
    const postMessage = vi.fn();
    const originalOpener = window.opener;
    Object.defineProperty(window, 'opener', {
      configurable: true,
      value: { postMessage }
    });
    const closeSpy = vi.spyOn(window, 'close').mockImplementation(() => undefined);
    mocked.fetchMfaChallenge.mockResolvedValue({
      methods: ['SMS'],
      totpBound: false,
      bindRedirect: true
    });
    mocked.verifyMfaCode.mockResolvedValue({ success: true });
    renderLogin();

    try {
      expect(await screen.findByText('二次验证')).toBeDefined();
      fireEvent.change(await screen.findByPlaceholderText('请输入 6 位验证码'), {
        target: { value: '123456' }
      });
      fireEvent.click(await screen.findByRole('button', { name: /^验\s?证$/ }));

      await waitFor(() => {
        expect(postMessage).toHaveBeenCalledWith(
          JSON.stringify({ success: true }),
          window.location.origin
        );
        expect(closeSpy).toHaveBeenCalled();
      });
      expect(mocked.redirectToContinue).not.toHaveBeenCalled();
    } finally {
      closeSpy.mockRestore();
      Object.defineProperty(window, 'opener', {
        configurable: true,
        value: originalOpener
      });
    }
  });

  it('applies configured login branding, background and footer', async () => {
    renderBrandedLogin({
      name: 'Acme',
      iconUrl: '/assets/login-logo.png',
      loginSubtitle: 'Sign in to continue to Acme',
      loginBackground: 'ocean',
      footerText: 'Need help?',
      copyright: '© Acme',
      showFooter: true
    });

    const heading = await screen.findByRole('heading', {
      level: 1,
      name: 'Sign in to continue to Acme'
    });
    expect(heading.id).toBe('login-hero-title');
    expect(document.querySelector('header img')?.getAttribute('src')).toBe(
      '/assets/login-logo.png'
    );
    expect(document.querySelector('video')).toBeNull();
    const visual = document.querySelector(
      'section[aria-labelledby="login-hero-title"]'
    ) as HTMLElement;
    expect(visual.className).not.toBe('');
    expect(visual.getAttribute('style')).toBeNull();
    expect(screen.getByText('Need help?')).toBeDefined();
    expect(screen.getByText('© Acme')).toBeDefined();
    expect(document.querySelector('footer')).not.toBeNull();
  });

  it('hides the footer when disabled and keeps default hero copy without configured text', async () => {
    renderBrandedLogin({
      name: 'Acme',
      loginBackground: 'warm',
      footerText: 'Hidden help',
      copyright: '© Acme',
      showFooter: false
    });

    await screen.findByRole('heading', { level: 1, name: /一个身份/ });
    await waitFor(() => expect(document.querySelector('video')).toBeNull());
    const heading = screen.getByRole('heading', { level: 1, name: /一个身份/ });
    expect(heading.textContent).toBe('一个身份，\n连接每一次访问');
    expect(screen.queryByText('Hidden help')).toBeNull();
    expect(document.querySelector('footer')).toBeNull();
  });

  it('shows the looping video hero with only the brand and the single heading', async () => {
    renderLogin();

    const heading = await screen.findByRole('heading', { level: 1 });
    const topbar = heading.closest('main')?.querySelector('header');
    expect(topbar?.querySelector('img[alt="BrainID"]')).not.toBeNull();
    expect(topbar?.textContent).toContain('统一身份');
    expect(screen.getByText('BrainID统一身份')).toBeDefined();
    expect(topbar?.querySelector('button[aria-label="切换主题"]')).not.toBeNull();
    expect(topbar?.querySelector('button[aria-label="切换语言"]')).not.toBeNull();
    expect(heading.textContent).toBe('一个身份，\n连接每一次访问');
    expect(screen.getAllByRole('heading', { level: 1 })).toHaveLength(1);

    const video = document.querySelector('video');
    expect(video).not.toBeNull();
    expect(video?.getAttribute('src')).toBe('/ui-assets/login-visual.mp4');
    expect(video?.getAttribute('poster')).toBe('/ui-assets/login-visual-poster.jpg');
    expect(video?.autoplay).toBe(true);
    expect(video?.loop).toBe(true);
    expect(video?.muted).toBe(true);
    expect(video?.hasAttribute('playsinline')).toBe(true);
    expect(video?.getAttribute('aria-hidden')).toBe('true');

    const poster = document.querySelector('img[src="/ui-assets/login-visual-poster.jpg"]');
    expect(poster?.getAttribute('alt')).toBe('');
    expect(poster?.getAttribute('aria-hidden')).toBe('true');

    for (const removed of [
      '统一身份与访问管理',
      '统一账号、认证与应用访问，让每一次登录都清晰、安全、从容。',
      '统一身份',
      '安全访问',
      '可追溯审计',
      'BrainID 账号'
    ]) {
      expect(screen.queryByText(removed)).toBeNull();
    }
  });
});
