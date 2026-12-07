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
    devices: vi.fn(),
    mfaStatus: vi.fn(),
    passkeys: vi.fn(),
    profile: vi.fn(),
    tokens: vi.fn()
  }
}));

import { useOverview } from './use-overview';
import { ucApi } from '../../../utils/uc-api';

const profileApi = vi.mocked(ucApi.profile);
const mfaStatusApi = vi.mocked(ucApi.mfaStatus);
const passkeysApi = vi.mocked(ucApi.passkeys);
const devicesApi = vi.mocked(ucApi.devices);
const tokensApi = vi.mocked(ucApi.tokens);

const profileData = { username: 'ada' };
const mfaData = { totpEnabled: true, digits: 6, period: 30 };
const passkeyData = [{ id: 'passkey-a', displayName: 'Laptop' }];
const devicePage = { page: 1, size: 5, total: 1, rows: [{ id: 'device-a' }] };
const tokenPage = { page: 0, size: 5, total: 1, items: [{ id: 'token-a' }] };

type RetryAction = { label: string; onClick: () => void };
type LoadToastOptions = { id: string; action: RetryAction };

function resolveAll() {
  profileApi.mockResolvedValue(profileData);
  mfaStatusApi.mockResolvedValue(mfaData);
  passkeysApi.mockResolvedValue(passkeyData);
  devicesApi.mockResolvedValue(devicePage);
  tokensApi.mockResolvedValue(tokenPage);
}

function firstToastOptions(): LoadToastOptions {
  const options = mocks.toastError.mock.calls[0]?.[1] as LoadToastOptions | undefined;
  if (!options) {
    throw new Error('expected a toast with options');
  }
  return options;
}

describe('useOverview', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    cleanup();
  });

  it('loads every section and reports a complete snapshot', async () => {
    resolveAll();

    const { result } = renderHook(() => useOverview());

    expect(result.current.load.status).toBe('loading');

    await waitFor(() => expect(result.current.load.status).toBe('ready'));

    expect(result.current.load).toEqual({
      status: 'ready',
      partial: false,
      snapshot: {
        profile: profileData,
        mfa: mfaData,
        passkeys: passkeyData,
        devices: devicePage,
        tokens: tokenPage
      }
    });
    expect(devicesApi).toHaveBeenCalledWith(1, 5);
    expect(tokensApi).toHaveBeenCalledWith(0, 5);
    expect(mocks.toastError).not.toHaveBeenCalled();
  });

  it('marks the snapshot partial when one API rejects', async () => {
    resolveAll();
    passkeysApi.mockRejectedValue(new Error('passkeys down'));

    const { result } = renderHook(() => useOverview());

    await waitFor(() => expect(result.current.load.status).toBe('ready'));
    const load = result.current.load;
    if (load.status !== 'ready') {
      throw new Error('expected the overview to be ready');
    }

    expect(load.partial).toBe(true);
    expect(load.snapshot.passkeys).toBeNull();
    expect(load.snapshot.profile).toEqual(profileData);
    expect(load.snapshot.mfa).toEqual(mfaData);
    expect(load.snapshot.devices).toEqual(devicePage);
    expect(load.snapshot.tokens).toEqual(tokenPage);
    expect(mocks.toastError).toHaveBeenCalledWith(
      'overview.partialFailed',
      expect.objectContaining({ id: 'overview-load' })
    );
  });

  it('retries a partial load from the toast action', async () => {
    resolveAll();
    passkeysApi.mockRejectedValueOnce(new Error('passkeys down'));

    const { result } = renderHook(() => useOverview());

    await waitFor(() => expect(mocks.toastError).toHaveBeenCalled());
    const options = firstToastOptions();
    expect(options.id).toBe('overview-load');
    expect(options.action.label).toBe('common.retry');

    act(() => {
      options.action.onClick();
    });

    await waitFor(() => {
      const load = result.current.load;
      return load.status === 'ready' && !load.partial;
    });
    const load = result.current.load;
    if (load.status !== 'ready') {
      throw new Error('expected the overview to be ready');
    }
    expect(load.snapshot.passkeys).toEqual(passkeyData);
    expect(passkeysApi).toHaveBeenCalledTimes(2);
    expect(mocks.toastError).toHaveBeenCalledTimes(1);
  });

  it('reloads a failed section through retry', async () => {
    resolveAll();
    profileApi.mockRejectedValueOnce(new Error('profile down'));

    const { result } = renderHook(() => useOverview());

    await waitFor(() => expect(result.current.load.status).toBe('ready'));
    const first = result.current.load;
    if (first.status !== 'ready') {
      throw new Error('expected the overview to be ready');
    }
    expect(first.partial).toBe(true);
    expect(first.snapshot.profile).toBeNull();

    act(() => {
      result.current.retry();
    });

    await waitFor(() => {
      const load = result.current.load;
      return load.status === 'ready' && !load.partial;
    });
    const second = result.current.load;
    if (second.status !== 'ready') {
      throw new Error('expected the overview to be ready');
    }
    expect(second.snapshot.profile).toEqual(profileData);
    expect(profileApi).toHaveBeenCalledTimes(2);
  });

  it('reports a total failure and reloads everything through retry', async () => {
    profileApi.mockRejectedValueOnce(new Error('down'));
    mfaStatusApi.mockRejectedValueOnce(new Error('down'));
    passkeysApi.mockRejectedValueOnce(new Error('down'));
    devicesApi.mockRejectedValueOnce(new Error('down'));
    tokensApi.mockRejectedValueOnce(new Error('down'));

    const { result } = renderHook(() => useOverview());

    await waitFor(() => expect(result.current.load.status).toBe('failed'));
    expect(mocks.toastError).toHaveBeenCalledWith(
      'overview.loadFailed',
      expect.objectContaining({ id: 'overview-load' })
    );
    const options = firstToastOptions();
    expect(options.action.label).toBe('common.retry');

    resolveAll();

    act(() => {
      result.current.retry();
    });

    await waitFor(() => {
      const load = result.current.load;
      return load.status === 'ready' && !load.partial;
    });
    const load = result.current.load;
    if (load.status !== 'ready') {
      throw new Error('expected the overview to be ready');
    }
    expect(load.snapshot).toEqual({
      profile: profileData,
      mfa: mfaData,
      passkeys: passkeyData,
      devices: devicePage,
      tokens: tokenPage
    });
    expect(profileApi).toHaveBeenCalledTimes(2);
    expect(tokensApi).toHaveBeenCalledTimes(2);
  });
});
