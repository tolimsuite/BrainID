import { act, cleanup, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  t: vi.fn((key: string) => key),
  toastError: vi.fn(),
  toastSuccess: vi.fn()
}));

vi.mock('@brainid/share-ui', () => ({
  toast: { error: mocks.toastError, success: mocks.toastSuccess }
}));

vi.mock('../../../i18n', () => ({
  useI18n: () => ({ locale: 'en', setLocale: vi.fn(), t: mocks.t })
}));

vi.mock('../../../utils/uc-api', () => ({
  ucApi: {
    confirmEmailChange: vi.fn(),
    confirmMobileChange: vi.fn(),
    sendEmailChange: vi.fn(),
    sendMobileChange: vi.fn()
  }
}));

import type { UcProfile } from '../../../utils/uc-api';
import { DEFAULT_RESEND_SECONDS } from '../model';
import { useContactChange } from './use-contact-change';
import { ucApi } from '../../../utils/uc-api';

const sendEmailChange = vi.mocked(ucApi.sendEmailChange);
const confirmEmailChange = vi.mocked(ucApi.confirmEmailChange);
const sendMobileChange = vi.mocked(ucApi.sendMobileChange);
const confirmMobileChange = vi.mocked(ucApi.confirmMobileChange);

describe('useContactChange', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    vi.useRealTimers();
    cleanup();
  });

  it('requires the current password before sending a code', async () => {
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('new@example.com');
    });

    let accepted = true;
    await act(async () => {
      accepted = await result.current.requestCode();
    });

    expect(accepted).toBe(false);
    expect(mocks.toastError).toHaveBeenCalledWith('profile.passwordRequired', {
      id: 'profile-contact-email'
    });
    expect(result.current.step).toBe('request');
    expect(sendEmailChange).not.toHaveBeenCalled();
  });

  it('requires a contact value before sending a code', async () => {
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setPassword('secret');
    });

    let accepted = true;
    await act(async () => {
      accepted = await result.current.requestCode();
    });

    expect(accepted).toBe(false);
    expect(mocks.toastError).toHaveBeenCalledWith('common.required', {
      id: 'profile-contact-email'
    });
    expect(sendEmailChange).not.toHaveBeenCalled();
  });

  it('rejects malformed email addresses', async () => {
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('not-an-email');
      result.current.setPassword('secret');
    });

    let accepted = true;
    await act(async () => {
      accepted = await result.current.requestCode();
    });

    expect(accepted).toBe(false);
    expect(mocks.toastError).toHaveBeenCalledWith('profile.emailInvalid', {
      id: 'profile-contact-email'
    });
    expect(sendEmailChange).not.toHaveBeenCalled();
  });

  it('rejects malformed mobile numbers', async () => {
    const { result } = renderHook(() => useContactChange('mobile'));

    act(() => {
      result.current.setValue('12345');
      result.current.setPassword('secret');
    });

    let accepted = true;
    await act(async () => {
      accepted = await result.current.requestCode();
    });

    expect(accepted).toBe(false);
    expect(mocks.toastError).toHaveBeenCalledWith('profile.mobileInvalid', {
      id: 'profile-contact-mobile'
    });
    expect(sendMobileChange).not.toHaveBeenCalled();
  });

  it('sends the normalized email through the email wrapper and enters the code step', async () => {
    sendEmailChange.mockResolvedValue({
      destination: 'new@example.com',
      resendIntervalSeconds: 30
    });
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('  New@Example.com  ');
      result.current.setPassword('secret');
    });

    let accepted = false;
    await act(async () => {
      accepted = await result.current.requestCode();
    });

    expect(accepted).toBe(true);
    expect(sendEmailChange).toHaveBeenCalledTimes(1);
    expect(sendEmailChange).toHaveBeenCalledWith('new@example.com', 'secret');
    expect(result.current.step).toBe('confirm');
    expect(result.current.destination).toBe('new@example.com');
    expect(result.current.countdown).toBe(30);
    expect(mocks.t).toHaveBeenCalledWith('profile.codeSent', { destination: 'new@example.com' });
    expect(mocks.toastSuccess).toHaveBeenCalledWith('profile.codeSent', {
      id: 'profile-contact-email'
    });
  });

  it('uses the mobile wrapper for mobile changes', async () => {
    sendMobileChange.mockResolvedValue({ resendIntervalSeconds: 45 });
    const { result } = renderHook(() => useContactChange('mobile'));

    act(() => {
      result.current.setValue(' +8613800138000 ');
      result.current.setPassword('secret');
    });

    let accepted = false;
    await act(async () => {
      accepted = await result.current.requestCode();
    });

    expect(accepted).toBe(true);
    expect(sendMobileChange).toHaveBeenCalledWith('+8613800138000', 'secret');
    expect(sendEmailChange).not.toHaveBeenCalled();
    expect(result.current.step).toBe('confirm');
    expect(result.current.destination).toBe('+8613800138000');
    expect(result.current.countdown).toBe(45);
  });

  it('falls back to the normalized destination and default cooldown', async () => {
    sendEmailChange.mockResolvedValue({});
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('  User@Example.com ');
      result.current.setPassword('secret');
    });

    await act(async () => {
      await result.current.requestCode();
    });

    expect(result.current.destination).toBe('user@example.com');
    expect(result.current.countdown).toBe(DEFAULT_RESEND_SECONDS);
    expect(mocks.t).toHaveBeenCalledWith('profile.codeSent', { destination: 'user@example.com' });
  });

  it('refuses to resend while the challenge cooldown is active', async () => {
    sendEmailChange.mockResolvedValue({ resendIntervalSeconds: 2 });
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('new@example.com');
      result.current.setPassword('secret');
    });

    await act(async () => {
      await result.current.requestCode();
    });
    expect(result.current.countdown).toBe(2);

    let accepted = true;
    await act(async () => {
      accepted = await result.current.requestCode();
    });

    expect(accepted).toBe(false);
    expect(sendEmailChange).toHaveBeenCalledTimes(1);
    expect(result.current.countdown).toBe(2);
  });

  it('counts down the cooldown reported by the challenge', async () => {
    vi.useFakeTimers();
    sendEmailChange.mockResolvedValue({ resendIntervalSeconds: 3 });
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('new@example.com');
      result.current.setPassword('secret');
    });
    await act(async () => {
      await result.current.requestCode();
    });
    expect(result.current.countdown).toBe(3);

    act(() => {
      vi.advanceTimersByTime(1000);
    });
    expect(result.current.countdown).toBe(2);

    act(() => {
      vi.advanceTimersByTime(1000);
    });
    expect(result.current.countdown).toBe(1);

    act(() => {
      vi.advanceTimersByTime(1000);
    });
    expect(result.current.countdown).toBe(0);

    let accepted = false;
    await act(async () => {
      accepted = await result.current.requestCode();
    });
    expect(accepted).toBe(true);
    expect(sendEmailChange).toHaveBeenCalledTimes(2);
  });

  it('confirms the email change and returns the updated profile', async () => {
    confirmEmailChange.mockResolvedValue({ email: 'new@example.com' });
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('New@Example.com');
      result.current.setPassword('secret');
      result.current.setCode(' 123456 ');
    });

    let updated: UcProfile | null = null;
    await act(async () => {
      updated = await result.current.confirmChange();
    });

    expect(confirmEmailChange).toHaveBeenCalledTimes(1);
    expect(confirmEmailChange).toHaveBeenCalledWith('new@example.com', '123456', 'secret');
    expect(updated).toEqual({ email: 'new@example.com' });
    expect(result.current.confirming).toBe(false);
    expect(mocks.toastSuccess).toHaveBeenCalledWith('profile.contactChanged', {
      id: 'profile-contact-email'
    });
  });

  it('confirms mobile changes through the mobile wrapper', async () => {
    confirmMobileChange.mockResolvedValue({ mobile: '+8613800138000' });
    const { result } = renderHook(() => useContactChange('mobile'));

    act(() => {
      result.current.setValue(' +8613800138000 ');
      result.current.setPassword('secret');
      result.current.setCode('654321');
    });

    let updated: UcProfile | null = null;
    await act(async () => {
      updated = await result.current.confirmChange();
    });

    expect(confirmMobileChange).toHaveBeenCalledWith('+8613800138000', '654321', 'secret');
    expect(confirmEmailChange).not.toHaveBeenCalled();
    expect(updated).toEqual({ mobile: '+8613800138000' });
    expect(mocks.toastSuccess).toHaveBeenCalledWith('profile.contactChanged', {
      id: 'profile-contact-mobile'
    });
  });

  it('rejects verification codes that are not six digits', async () => {
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('new@example.com');
      result.current.setPassword('secret');
      result.current.setCode('12345a');
    });

    let updated: UcProfile | null = { email: 'placeholder' };
    await act(async () => {
      updated = await result.current.confirmChange();
    });

    expect(updated).toBeNull();
    expect(mocks.toastError).toHaveBeenCalledWith('profile.codeRequired', {
      id: 'profile-contact-email'
    });
    expect(confirmEmailChange).not.toHaveBeenCalled();
  });

  it('shows the API problem message when the code request fails', async () => {
    sendEmailChange.mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: 'Email already registered' } }
    });
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('new@example.com');
      result.current.setPassword('secret');
    });

    let accepted = true;
    await act(async () => {
      accepted = await result.current.requestCode();
    });

    expect(accepted).toBe(false);
    expect(mocks.toastError).toHaveBeenCalledWith('Email already registered', {
      id: 'profile-contact-email',
      duration: 8000
    });
    expect(result.current.step).toBe('request');
    expect(result.current.sending).toBe(false);
    expect(mocks.toastSuccess).not.toHaveBeenCalled();
  });

  it('falls back to the localized message when the request fails without a body', async () => {
    sendEmailChange.mockRejectedValue({ isAxiosError: true });
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('new@example.com');
      result.current.setPassword('secret');
    });

    await act(async () => {
      await result.current.requestCode();
    });

    expect(mocks.toastError).toHaveBeenCalledWith('profile.contactChangeFailed', {
      id: 'profile-contact-email',
      duration: 8000
    });
  });

  it('shows the API problem message when confirmation fails', async () => {
    confirmEmailChange.mockRejectedValue(new Error('Code expired'));
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('new@example.com');
      result.current.setPassword('secret');
      result.current.setCode('123456');
    });

    let updated: UcProfile | null = { email: 'placeholder' };
    await act(async () => {
      updated = await result.current.confirmChange();
    });

    expect(updated).toBeNull();
    expect(mocks.toastError).toHaveBeenCalledWith('Code expired', {
      id: 'profile-contact-email',
      duration: 8000
    });
    expect(result.current.confirming).toBe(false);
    expect(mocks.toastSuccess).not.toHaveBeenCalled();
  });

  it('resets the form state', async () => {
    sendEmailChange.mockResolvedValue({
      destination: 'new@example.com',
      resendIntervalSeconds: 30
    });
    const { result } = renderHook(() => useContactChange('email'));

    act(() => {
      result.current.setValue('new@example.com');
      result.current.setPassword('secret');
    });
    await act(async () => {
      await result.current.requestCode();
    });
    expect(result.current.step).toBe('confirm');

    act(() => {
      result.current.reset();
    });

    expect(result.current.step).toBe('request');
    expect(result.current.value).toBe('');
    expect(result.current.password).toBe('');
    expect(result.current.code).toBe('');
    expect(result.current.destination).toBe('');
    expect(result.current.countdown).toBe(0);
  });
});
