import { act, cleanup, renderHook, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { PrivacyRequestPage } from '../../../utils/uc-api';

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
    createPrivacyRequest: vi.fn(),
    privacyRequests: vi.fn()
  }
}));

import { PRIVACY_PAGE_SIZE } from '../model';
import { usePrivacyRequests } from './use-privacy-requests';
import { ucApi } from '../../../utils/uc-api';

const requests = vi.mocked(ucApi.privacyRequests);
const createRequest = vi.mocked(ucApi.createPrivacyRequest);

type CreateResult = Awaited<ReturnType<typeof ucApi.createPrivacyRequest>>;

function pageOf(page: number, rows: number): PrivacyRequestPage {
  return {
    page,
    size: PRIVACY_PAGE_SIZE,
    total: rows,
    rows: Array.from({ length: rows }, (_, index) => ({
      id: `request-${page}-${index}`,
      type: 'EXPORT',
      status: 'PENDING'
    }))
  };
}

describe('usePrivacyRequests', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    cleanup();
  });

  it('loads the first page on mount', async () => {
    requests.mockResolvedValueOnce(pageOf(1, 2));

    const { result } = renderHook(() => usePrivacyRequests());

    expect(result.current.data).toBeNull();
    expect(result.current.page).toBe(1);

    await waitFor(() => expect(result.current.data?.rows).toHaveLength(2));

    expect(requests).toHaveBeenCalledTimes(1);
    expect(requests).toHaveBeenCalledWith(1, PRIVACY_PAGE_SIZE, undefined, undefined);
    expect(result.current.loadFailed).toBe(false);
  });

  it('fetches the requested 1-based page when the page changes', async () => {
    requests.mockImplementation(async (page = 1) => pageOf(page, 1));

    const { result } = renderHook(() => usePrivacyRequests());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    act(() => result.current.setPage(3));

    await waitFor(() => expect(result.current.data?.page).toBe(3));
    expect(result.current.page).toBe(3);
    expect(requests).toHaveBeenLastCalledWith(3, PRIVACY_PAGE_SIZE, undefined, undefined);
  });

  it('reloads the current page after creating a request', async () => {
    requests.mockImplementation(async (page = 1) => pageOf(page, 1));
    createRequest.mockResolvedValue({} as CreateResult);

    const { result } = renderHook(() => usePrivacyRequests());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    act(() => result.current.setPage(2));
    await waitFor(() => expect(result.current.data?.page).toBe(2));
    const callsBeforeCreate = requests.mock.calls.length;

    await act(async () => {
      await result.current.createRequest('DELETE');
    });

    expect(createRequest).toHaveBeenCalledWith('DELETE', true);
    expect(mocks.toastSuccess).toHaveBeenCalledWith('privacy.requested', {
      id: 'privacy-request'
    });
    expect(result.current.creating).toBeNull();
    expect(requests).toHaveBeenCalledTimes(callsBeforeCreate + 1);
    expect(requests).toHaveBeenLastCalledWith(2, PRIVACY_PAGE_SIZE, undefined, undefined);
  });

  it('does not create a second request while one is in flight', async () => {
    requests.mockImplementation(async (page = 1) => pageOf(page, 1));
    let finishCreate: (() => void) | undefined;
    createRequest.mockImplementation(
      () =>
        new Promise<CreateResult>((resolve) => {
          finishCreate = () => resolve({} as CreateResult);
        })
    );

    const { result } = renderHook(() => usePrivacyRequests());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    let pending = Promise.resolve();
    await act(async () => {
      pending = result.current.createRequest('EXPORT');
      await Promise.resolve();
    });

    expect(result.current.creating).toBe('EXPORT');

    await act(async () => {
      await result.current.createRequest('DELETE');
      finishCreate?.();
      await pending;
    });

    expect(createRequest).toHaveBeenCalledTimes(1);
    expect(createRequest).toHaveBeenCalledWith('EXPORT', false);
    expect(result.current.creating).toBeNull();
  });

  it('steps back one page when a page beyond the first is empty', async () => {
    requests.mockImplementation(async (page = 1) => (page === 1 ? pageOf(1, 1) : pageOf(page, 0)));

    const { result } = renderHook(() => usePrivacyRequests());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    act(() => result.current.setPage(2));

    await waitFor(() => expect(result.current.page).toBe(1));
    expect(requests).toHaveBeenCalledWith(2, PRIVACY_PAGE_SIZE, undefined, undefined);
    await waitFor(() => expect(requests.mock.calls.filter(([page]) => page === 1)).toHaveLength(2));
    expect(result.current.data?.page).toBe(1);
    expect(result.current.loadFailed).toBe(false);
  });

  it('reports load failures and recovers on retry', async () => {
    requests
      .mockRejectedValueOnce(new Error('boom'))
      .mockImplementation(async (page = 1) => pageOf(page, 1));

    const { result } = renderHook(() => usePrivacyRequests());

    await waitFor(() => expect(result.current.loadFailed).toBe(true));
    expect(mocks.toastError).toHaveBeenCalledWith('boom', { id: 'privacy-load' });
    expect(result.current.page).toBe(1);

    act(() => result.current.retry());

    await waitFor(() => expect(result.current.data?.page).toBe(1));
    expect(result.current.loadFailed).toBe(false);
    expect(requests).toHaveBeenCalledTimes(2);
    expect(requests).toHaveBeenLastCalledWith(1, PRIVACY_PAGE_SIZE, undefined, undefined);
  });

  it('resets to the first page and sends the type and status filters', async () => {
    requests.mockImplementation(async (page = 1) => pageOf(page, 1));

    const { result } = renderHook(() => usePrivacyRequests());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    act(() => result.current.setPage(3));
    await waitFor(() => expect(result.current.page).toBe(3));

    act(() => result.current.setType('DELETE'));
    await waitFor(() =>
      expect(requests).toHaveBeenLastCalledWith(1, PRIVACY_PAGE_SIZE, 'DELETE', undefined)
    );
    expect(result.current.page).toBe(1);

    act(() => result.current.setStatus('COMPLETED'));
    await waitFor(() =>
      expect(requests).toHaveBeenLastCalledWith(1, PRIVACY_PAGE_SIZE, 'DELETE', 'COMPLETED')
    );
  });

  it('resets to the first page when the status filter changes from a later page', async () => {
    requests.mockImplementation(async (page = 1) => pageOf(page, 1));

    const { result } = renderHook(() => usePrivacyRequests());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    act(() => result.current.setPage(3));
    await waitFor(() => expect(result.current.page).toBe(3));

    act(() => result.current.setStatus('COMPLETED'));

    await waitFor(() =>
      expect(requests).toHaveBeenLastCalledWith(1, PRIVACY_PAGE_SIZE, undefined, 'COMPLETED')
    );
    expect(result.current.page).toBe(1);
    expect(result.current.filters).toEqual({ type: 'ALL', status: 'COMPLETED' });
  });

  it('clears filters and reloads the unfiltered first page', async () => {
    requests.mockImplementation(async (page = 1) => pageOf(page, 1));

    const { result } = renderHook(() => usePrivacyRequests());
    await waitFor(() => expect(result.current.data?.page).toBe(1));

    act(() => result.current.setType('EXPORT'));
    await waitFor(() => expect(result.current.filters.type).toBe('EXPORT'));

    act(() => result.current.clearFilters());

    await waitFor(() =>
      expect(requests).toHaveBeenLastCalledWith(1, PRIVACY_PAGE_SIZE, undefined, undefined)
    );
    expect(result.current.filters).toEqual({ type: 'ALL', status: 'ALL' });
    expect(result.current.page).toBe(1);
  });
});
