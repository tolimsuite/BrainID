import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('../src/requests', () => ({
  fetchSessionStatus: vi.fn(),
  continueLogin: vi.fn()
}));

vi.mock('../src/modules/reset-password/service', () => ({
  resetPassword: vi.fn()
}));

import { i18n } from '../src/locales';
import { ResetPasswordPage } from '../src/modules/reset-password';
import { resetPassword } from '../src/modules/reset-password/service';
import { continueLogin, fetchSessionStatus } from '../src/requests';

const mockedFetchSessionStatus = vi.mocked(fetchSessionStatus);
const mockedContinueLogin = vi.mocked(continueLogin);
const mockedResetPassword = vi.mocked(resetPassword);

// ProForm fields are lazily loaded; leave margin for slow CI runners.
const UI_WAIT = { timeout: 5000 };
vi.setConfig({ testTimeout: 20000 });

const originalLocation = window.location;

function mockLocation(search: string) {
  const replace = vi.fn();
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: {
      ...originalLocation,
      pathname: '/reset-password',
      search,
      replace
    }
  });
  return replace;
}

function renderResetPassword(search: string) {
  const replace = mockLocation(search);
  render(
    <I18nProvider i18n={i18n}>
      <ResetPasswordPage />
    </I18nProvider>
  );
  return replace;
}

async function submitResetForm() {
  fireEvent.change(await screen.findByLabelText('当前密码', {}, UI_WAIT), {
    target: { value: 'old-secret' }
  });
  fireEvent.change(await screen.findByLabelText('新密码', {}, UI_WAIT), {
    target: { value: 'new-secret' }
  });
  fireEvent.change(await screen.findByLabelText('确认新密码', {}, UI_WAIT), {
    target: { value: 'new-secret' }
  });
  fireEvent.click(await screen.findByRole('button', { name: '确认修改' }, UI_WAIT));
}

beforeEach(() => {
  mockedFetchSessionStatus.mockReset();
  mockedContinueLogin.mockReset();
  mockedResetPassword.mockReset();
  mockedFetchSessionStatus.mockResolvedValue({
    authenticated: true,
    status: 'require_reset_password'
  });
  mockedResetPassword.mockResolvedValue({ success: true, result: true });
});

afterEach(() => {
  cleanup();
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: originalLocation
  });
});

describe('ResetPasswordPage', () => {
  it('returns to a safe redirect after the password reset succeeds', async () => {
    const replace = renderResetPassword('?redirect=%2Fauthorize%3Ftoken%3Dabc');

    await submitResetForm();

    await waitFor(() => {
      expect(replace).toHaveBeenCalledWith('/authorize?token=abc');
    }, UI_WAIT);
    expect(mockedContinueLogin).not.toHaveBeenCalled();
  });

  it.each(['', '?redirect=%2F%2Fevil.com', '?redirect=%2F..%2F%2Fevil.com'])(
    'uses continueLogin when redirect is absent or unsafe (%s)',
    async (search) => {
      const replace = renderResetPassword(search);

      await submitResetForm();

      await waitFor(() => {
        expect(mockedContinueLogin).toHaveBeenCalledTimes(1);
      }, UI_WAIT);
      expect(replace).not.toHaveBeenCalled();
    }
  );
});
