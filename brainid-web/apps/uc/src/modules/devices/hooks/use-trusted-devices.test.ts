import { act, cleanup, renderHook, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { TrustedDevicePage } from '../../../utils/uc-api';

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
    revokeAllDevices: vi.fn(),
    revokeDevice: vi.fn()
  }
}));

import { DEVICES_PAGE_SIZE } from '../model';
import { useTrustedDevices } from './use-trusted-devices';
import { ucApi } from '../../../utils/uc-api';

const devices = vi.mocked(ucApi.devices);
const revokeDevice = vi.mocked(ucApi.revokeDevice);
const revokeAllDevices = vi.mocked(ucApi.revokeAllDevices);

type RevokeResult = Awaited<ReturnType<typeof ucApi.revokeDevice>>;

function pageOf(page: number, ids: string[]): TrustedDevicePage {
  return {
    page,
    size: DEVICES_PAGE_SIZE,
    total: ids.length,
    rows: ids.map((id) => ({ id, name: id, platform: 'web', trustState: 'trusted' }))
  };
}

describe('useTrustedDevices', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    cleanup();
  });

  it('loads the first page on mount', async () => {
    devices.mockResolvedValueOnce(pageOf(1, ['device-a', 'device-b']));

    const { result } = renderHook(() => useTrustedDevices());

    expect(result.current.data).toBeNull();
    expect(result.current.page).toBe(1);

    await waitFor(() => expect(result.current.data?.rows).toHaveLength(2));

    expect(devices).toHaveBeenCalledTimes(1);
    expect(devices).toHaveBeenCalledWith(1, DEVICES_PAGE_SIZE, undefined, undefined);
    expect(result.current.loadFailed).toBe(false);
  });

  it('fetches the requested 1-based page when the page changes', async () => {
    devices.mockImplementation(async (page = 1) => pageOf(page, ['device-a']));

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    act(() => result.current.setPage(2));

    await waitFor(() => expect(result.current.data?.page).toBe(2));
    expect(result.current.page).toBe(2);
    expect(devices).toHaveBeenLastCalledWith(2, DEVICES_PAGE_SIZE, undefined, undefined);
  });

  it('reloads the current page after revoking a device', async () => {
    devices.mockImplementation(async (page = 1) => pageOf(page, ['device-a', 'device-b']));
    revokeDevice.mockResolvedValue({} as RevokeResult);

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.rows).toHaveLength(2));
    const callsBeforeRevoke = devices.mock.calls.length;

    await act(async () => {
      await result.current.revoke({ id: 'device-a' });
    });

    expect(revokeDevice).toHaveBeenCalledWith('device-a');
    expect(mocks.toastSuccess).toHaveBeenCalledWith('devices.revoked', {
      id: 'devices-revoke'
    });
    expect(devices).toHaveBeenCalledTimes(callsBeforeRevoke + 1);
    expect(devices).toHaveBeenLastCalledWith(1, DEVICES_PAGE_SIZE, undefined, undefined);
    expect(result.current.page).toBe(1);
  });

  it('steps back one page when the last row of the final page is revoked', async () => {
    const lastPageRows = ['device-b'];
    devices.mockImplementation(async (page = 1) =>
      page === 1 ? pageOf(1, ['device-a']) : pageOf(page, lastPageRows)
    );
    revokeDevice.mockResolvedValue({} as RevokeResult);

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    act(() => result.current.setPage(2));
    await waitFor(() => expect(result.current.data?.page).toBe(2));

    lastPageRows.length = 0;

    await act(async () => {
      await result.current.revoke({ id: 'device-b' });
    });

    await waitFor(() => expect(result.current.page).toBe(1));
    await waitFor(() =>
      expect(devices).toHaveBeenLastCalledWith(1, DEVICES_PAGE_SIZE, undefined, undefined)
    );
    expect(revokeDevice).toHaveBeenCalledWith('device-b');
    expect(result.current.data?.page).toBe(1);
  });

  it('ignores devices without an id', async () => {
    devices.mockImplementation(async (page = 1) => pageOf(page, ['device-a']));

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    await act(async () => {
      await result.current.revoke({ name: 'anonymous-device' });
    });

    expect(revokeDevice).not.toHaveBeenCalled();
    expect(result.current.revoking).toBeNull();
  });

  it('reports load failures and recovers on retry', async () => {
    devices
      .mockRejectedValueOnce(new Error('offline'))
      .mockImplementation(async (page = 1) => pageOf(page, ['device-a']));

    const { result } = renderHook(() => useTrustedDevices());

    await waitFor(() => expect(result.current.loadFailed).toBe(true));
    expect(mocks.toastError).toHaveBeenCalledWith('offline', { id: 'devices-load' });

    act(() => result.current.retry());

    await waitFor(() => expect(result.current.data?.page).toBe(1));
    expect(result.current.loadFailed).toBe(false);
    expect(devices).toHaveBeenCalledTimes(2);
  });

  it('resets to the first page and sends the trust state filter', async () => {
    devices.mockImplementation(async (page = 1) => pageOf(page, ['device-a']));

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.rows).toHaveLength(1));

    act(() => result.current.setPage(2));
    await waitFor(() => expect(result.current.page).toBe(2));

    act(() => result.current.setState('REVOKED'));

    await waitFor(() => expect(result.current.page).toBe(1));
    await waitFor(() =>
      expect(devices).toHaveBeenLastCalledWith(1, DEVICES_PAGE_SIZE, undefined, 'REVOKED')
    );
    expect(result.current.filters.state).toBe('REVOKED');
  });

  it('sends the trimmed search query after the debounce delay', async () => {
    devices.mockImplementation(async (page = 1) => pageOf(page, ['device-a']));

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.rows).toHaveLength(1));

    act(() => result.current.setQueryDraft(' macbook '));

    await waitFor(() =>
      expect(devices).toHaveBeenLastCalledWith(1, DEVICES_PAGE_SIZE, 'macbook', undefined)
    );
    expect(result.current.filters.q).toBe('macbook');
  });

  it('sends the search query together with the state filter and resets the page', async () => {
    devices.mockImplementation(async (page = 1) => pageOf(page, ['device-a']));

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.rows).toHaveLength(1));

    act(() => result.current.setQueryDraft(' macbook '));
    await waitFor(() =>
      expect(devices).toHaveBeenLastCalledWith(1, DEVICES_PAGE_SIZE, 'macbook', undefined)
    );

    act(() => result.current.setPage(2));
    await waitFor(() => expect(result.current.page).toBe(2));

    act(() => result.current.setState('REVOKED'));

    await waitFor(() => expect(result.current.page).toBe(1));
    await waitFor(() =>
      expect(devices).toHaveBeenLastCalledWith(1, DEVICES_PAGE_SIZE, 'macbook', 'REVOKED')
    );
    expect(result.current.filters).toEqual({ q: 'macbook', state: 'REVOKED' });
  });

  it('clears the search and state filters and returns to the first page', async () => {
    devices.mockImplementation(async (page = 1) => pageOf(page, ['device-a']));

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.rows).toHaveLength(1));

    act(() => result.current.setQueryDraft('macbook'));
    await waitFor(() => expect(result.current.filters.q).toBe('macbook'));

    act(() => result.current.setState('TRUSTED'));
    await waitFor(() => expect(result.current.filters.state).toBe('TRUSTED'));

    act(() => result.current.setPage(2));
    await waitFor(() => expect(result.current.page).toBe(2));

    act(() => result.current.clearFilters());

    await waitFor(() =>
      expect(devices).toHaveBeenLastCalledWith(1, DEVICES_PAGE_SIZE, undefined, undefined)
    );
    expect(result.current.filters).toEqual({ q: '', state: 'ALL' });
    expect(result.current.queryDraft).toBe('');
    expect(result.current.page).toBe(1);
  });

  it('revokes all devices and reports the outcome', async () => {
    devices.mockImplementation(async (page = 1) => pageOf(page, ['device-a']));
    revokeAllDevices.mockResolvedValue({ revoked: 2 });

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.rows).toHaveLength(1));

    let succeeded = false;
    await act(async () => {
      succeeded = await result.current.revokeAll();
    });

    expect(revokeAllDevices).toHaveBeenCalledTimes(1);
    expect(mocks.toastSuccess).toHaveBeenCalledWith('devices.revokeAllDone', {
      id: 'devices-revoke-all'
    });
    expect(succeeded).toBe(true);
    expect(result.current.revokingAll).toBe(false);
  });

  it('reports revoke-all failures without a success toast', async () => {
    devices.mockImplementation(async (page = 1) => pageOf(page, ['device-a']));
    revokeAllDevices.mockRejectedValue(new Error('locked'));

    const { result } = renderHook(() => useTrustedDevices());
    await waitFor(() => expect(result.current.data?.rows).toHaveLength(1));

    let succeeded = true;
    await act(async () => {
      succeeded = await result.current.revokeAll();
    });

    expect(mocks.toastError).toHaveBeenCalledWith('locked', { id: 'devices-revoke-all' });
    expect(mocks.toastSuccess).not.toHaveBeenCalledWith('devices.revokeAllDone', {
      id: 'devices-revoke-all'
    });
    expect(succeeded).toBe(false);
    expect(result.current.revokingAll).toBe(false);
  });
});
