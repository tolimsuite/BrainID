import { act, renderHook } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  AuthenticationError,
  type BrainIdLoginOptions,
  type BrainIdSession
} from '@brainid/authentication';

import { i18n } from '../../../i18n';
import { useLoginForm } from './use-login-form';

const mocks = vi.hoisted(() => ({
  signIn: vi.fn(),
  sendMobileCode: vi.fn(),
  toastError: vi.fn(),
  toastSuccess: vi.fn(),
  toastDismiss: vi.fn()
}));

vi.mock('../../../utils/client', () => ({
  authClient: {
    signIn: mocks.signIn,
    sendMobileCode: mocks.sendMobileCode
  }
}));

vi.mock('@brainid/share-ui', () => ({
  toast: {
    error: mocks.toastError,
    success: mocks.toastSuccess,
    dismiss: mocks.toastDismiss
  }
}));

const options = { state: 'state', captcha: 'NONE' } as BrainIdLoginOptions;

function submitEvent() {
  return { preventDefault: vi.fn() } as unknown as Parameters<
    ReturnType<typeof useLoginForm>['handleSubmit']
  >[0];
}

function renderFormHook(overrides: Partial<Parameters<typeof useLoginForm>[0]> = {}) {
  return renderHook(() =>
    useLoginForm({
      options,
      captchaState: 'state',
      initialUsername: '',
      redirectBlocked: false,
      onUntrustedRedirect: vi.fn(),
      onRefreshCaptcha: vi.fn(),
      onLogin: vi.fn(),
      ...overrides
    })
  );
}

describe('useLoginForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('rejects an empty identifier before signing in', async () => {
    const { result } = renderFormHook();

    await act(async () => {
      await result.current.handleSubmit(submitEvent());
    });

    expect(result.current.fieldError?.field).toBe('identifier');
    expect(mocks.signIn).not.toHaveBeenCalled();
  });

  it('refreshes the captcha after the server rejects the credentials', async () => {
    const onRefreshCaptcha = vi.fn();
    const { result } = renderFormHook({ onRefreshCaptcha });
    act(() => {
      result.current.setUsername('demo');
      result.current.setPassword('wrong');
    });
    mocks.signIn.mockRejectedValueOnce(new AuthenticationError('Invalid username or password', 2));

    await act(async () => {
      await result.current.handleSubmit(submitEvent());
    });

    expect(mocks.toastError).toHaveBeenCalledWith(i18n.t('login.invalidCredentials'), {
      id: 'login-submit',
      duration: 8000
    });
    expect(onRefreshCaptcha).toHaveBeenCalledTimes(1);
    expect(result.current.submitting).toBe(false);
  });

  it('hands successful sessions to the login callback with the remember-me choice', async () => {
    const onLogin = vi.fn();
    const session = {
      accessToken: 'token',
      type: 'Bearer',
      expiresAt: Date.now() + 3600,
      twoFactor: 2,
      authorities: [],
      user: {}
    } as BrainIdSession;
    const { result } = renderFormHook({ onLogin });
    act(() => {
      result.current.setUsername('demo');
      result.current.setPassword('secret');
      result.current.setRememberMe(true);
    });
    mocks.signIn.mockResolvedValueOnce(session);

    await act(async () => {
      await result.current.handleSubmit(submitEvent());
    });

    expect(onLogin).toHaveBeenCalledWith(session, true);
  });
});
