import { act, cleanup, renderHook, waitFor } from '@testing-library/react';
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
    mfaRecoveryGenerate: vi.fn(),
    mfaRecoveryRevoke: vi.fn(),
    mfaRecoveryStatus: vi.fn()
  }
}));

import type { MfaStatus, RecoveryCodes } from '../../../utils/uc-api';
import { useMfaRecovery } from './use-mfa-recovery';
import { ucApi } from '../../../utils/uc-api';

const recoveryStatus = vi.mocked(ucApi.mfaRecoveryStatus);
const generate = vi.mocked(ucApi.mfaRecoveryGenerate);
const revoke = vi.mocked(ucApi.mfaRecoveryRevoke);

function statusOf(recoveryRemaining?: number): MfaStatus {
  return { totpEnabled: true, digits: 6, period: 30, recoveryRemaining };
}

describe('useMfaRecovery', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    cleanup();
  });

  it('seeds the remaining count from the status without calling the status API', async () => {
    const { result } = renderHook(() => useMfaRecovery(statusOf(5)));

    expect(result.current.remaining).toBe(5);
    expect(result.current.codes).toBeNull();

    await act(async () => {
      await Promise.resolve();
    });

    expect(recoveryStatus).not.toHaveBeenCalled();
  });

  it('loads the remaining count from the status API when the status omits it', async () => {
    recoveryStatus.mockResolvedValue({ remaining: 4 });

    const { result } = renderHook(() => useMfaRecovery(statusOf()));

    expect(result.current.remaining).toBeNull();
    await waitFor(() => expect(result.current.remaining).toBe(4));
    expect(recoveryStatus).toHaveBeenCalledTimes(1);
    expect(mocks.toastError).not.toHaveBeenCalled();
  });

  it('toasts when the fallback status lookup fails and keeps the count unknown', async () => {
    recoveryStatus.mockRejectedValue(new Error('offline'));

    const { result } = renderHook(() => useMfaRecovery(statusOf()));

    await waitFor(() =>
      expect(mocks.toastError).toHaveBeenCalledWith('offline', { id: 'mfa-recovery' })
    );
    expect(result.current.remaining).toBeNull();
    expect(result.current.codes).toBeNull();
  });

  it('generates codes, updates the remaining count, and opens the dialog', async () => {
    generate.mockResolvedValue({ codes: ['alpha', 'beta', 'gamma'] });

    const { result } = renderHook(() => useMfaRecovery(statusOf(5)));

    await act(async () => {
      await result.current.generateRecovery();
    });

    expect(generate).toHaveBeenCalledTimes(1);
    expect(result.current.codes).toEqual(['alpha', 'beta', 'gamma']);
    expect(result.current.remaining).toBe(3);
    expect(result.current.busy).toBe(false);
    expect(mocks.toastSuccess).toHaveBeenCalledWith('mfa.recoveryGenerated', {
      id: 'mfa-recovery'
    });
  });

  it('marks the hook busy while generating codes', async () => {
    let resolveGenerate: ((value: RecoveryCodes) => void) | undefined;
    generate.mockImplementation(
      () =>
        new Promise<RecoveryCodes>((resolve) => {
          resolveGenerate = resolve;
        })
    );

    const { result } = renderHook(() => useMfaRecovery(statusOf(5)));

    let pending: Promise<void> = Promise.resolve();
    act(() => {
      pending = result.current.generateRecovery();
    });
    expect(result.current.busy).toBe(true);
    expect(result.current.remaining).toBe(5);

    await act(async () => {
      resolveGenerate?.({ codes: ['alpha'] });
      await pending;
    });

    expect(result.current.busy).toBe(false);
    expect(result.current.remaining).toBe(1);
  });

  it('rejects empty code lists without changing the remaining count', async () => {
    generate.mockResolvedValue({ codes: [] });

    const { result } = renderHook(() => useMfaRecovery(statusOf(5)));

    await act(async () => {
      await result.current.generateRecovery();
    });

    expect(result.current.codes).toBeNull();
    expect(result.current.remaining).toBe(5);
    expect(result.current.busy).toBe(false);
    expect(mocks.toastError).toHaveBeenCalledWith('mfa.recoveryFailed', {
      id: 'mfa-recovery'
    });
    expect(mocks.toastSuccess).not.toHaveBeenCalled();
  });

  it('toasts generation failures and preserves the current state', async () => {
    generate.mockRejectedValue(new Error('limit reached'));

    const { result } = renderHook(() => useMfaRecovery(statusOf(2)));

    await act(async () => {
      await result.current.generateRecovery();
    });

    expect(result.current.codes).toBeNull();
    expect(result.current.remaining).toBe(2);
    expect(result.current.busy).toBe(false);
    expect(mocks.toastError).toHaveBeenCalledWith('limit reached', { id: 'mfa-recovery' });
  });

  it('revokes the codes after confirmation and sets the count to zero', async () => {
    generate.mockResolvedValue({ codes: ['alpha', 'beta'] });
    revoke.mockResolvedValue(undefined);

    const { result } = renderHook(() => useMfaRecovery(statusOf(5)));

    await act(async () => {
      await result.current.generateRecovery();
    });
    expect(result.current.codes).toEqual(['alpha', 'beta']);

    act(() => {
      result.current.setConfirmRevoke(true);
    });
    expect(result.current.confirmRevoke).toBe(true);

    await act(async () => {
      await result.current.revokeRecovery();
    });

    expect(revoke).toHaveBeenCalledTimes(1);
    expect(result.current.remaining).toBe(0);
    expect(result.current.codes).toBeNull();
    expect(result.current.busy).toBe(false);
    expect(mocks.toastSuccess).toHaveBeenCalledWith('mfa.recoveryRevoked', {
      id: 'mfa-recovery'
    });
  });

  it('preserves the codes and count when revocation fails', async () => {
    generate.mockResolvedValue({ codes: ['alpha', 'beta'] });
    revoke.mockRejectedValue(new Error('denied'));

    const { result } = renderHook(() => useMfaRecovery(statusOf(5)));

    await act(async () => {
      await result.current.generateRecovery();
    });

    await act(async () => {
      await result.current.revokeRecovery();
    });

    expect(result.current.remaining).toBe(2);
    expect(result.current.codes).toEqual(['alpha', 'beta']);
    expect(result.current.busy).toBe(false);
    expect(mocks.toastError).toHaveBeenCalledWith('denied', { id: 'mfa-recovery' });
  });

  it('closes the dialog without forgetting the remaining count', async () => {
    generate.mockResolvedValue({ codes: ['alpha'] });

    const { result } = renderHook(() => useMfaRecovery(statusOf(5)));

    await act(async () => {
      await result.current.generateRecovery();
    });
    expect(result.current.codes).toEqual(['alpha']);

    act(() => {
      result.current.closeCodes();
    });

    expect(result.current.codes).toBeNull();
    expect(result.current.remaining).toBe(1);
  });
});
