import { act, cleanup, renderHook, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { UcTokenPage } from '../../../utils/uc-api';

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
    revokeToken: vi.fn(),
    tokens: vi.fn()
  }
}));

import { TOKEN_PAGE_SIZE } from '../model';
import { useTokenList } from './use-token-list';
import { ucApi } from '../../../utils/uc-api';

const tokens = vi.mocked(ucApi.tokens);
const revokeToken = vi.mocked(ucApi.revokeToken);

function pageOf(page: number, ids: string[], total: number): UcTokenPage {
  return {
    items: ids.map((id) => ({ id, name: id, tokenPrefix: 'uc_' })),
    page,
    size: TOKEN_PAGE_SIZE,
    total
  };
}

describe('useTokenList', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  afterEach(() => {
    cleanup();
  });

  it('maps the first UI page to API page zero', async () => {
    tokens.mockResolvedValueOnce(pageOf(0, ['token-a'], 51));

    const { result } = renderHook(() => useTokenList());

    expect(result.current.tokens).toBeNull();

    await waitFor(() => expect(result.current.tokens).toHaveLength(1));

    expect(tokens).toHaveBeenCalledTimes(1);
    expect(tokens).toHaveBeenCalledWith(0, TOKEN_PAGE_SIZE, undefined, undefined);
    expect(result.current.page).toBe(1);
    expect(result.current.totalPages).toBe(2);
    expect(result.current.loadFailed).toBe(false);
  });

  it('maps the second UI page to API page one', async () => {
    tokens.mockImplementation(async (page = 0) => pageOf(page, ['token-a'], 51));

    const { result } = renderHook(() => useTokenList());
    await waitFor(() => expect(result.current.tokens).toHaveLength(1));

    act(() => result.current.setPage(2));

    await waitFor(() =>
      expect(tokens).toHaveBeenLastCalledWith(1, TOKEN_PAGE_SIZE, undefined, undefined)
    );
    expect(result.current.page).toBe(2);
  });

  it('steps back when the only row of the last page is revoked', async () => {
    tokens.mockImplementation(async (page = 0) =>
      pageOf(page, page === 0 ? ['token-a'] : ['token-b'], 51)
    );
    revokeToken.mockResolvedValue(undefined);

    const { result } = renderHook(() => useTokenList());
    await waitFor(() => expect(result.current.tokens).toHaveLength(1));

    act(() => result.current.setPage(2));
    await waitFor(() =>
      expect(tokens).toHaveBeenLastCalledWith(1, TOKEN_PAGE_SIZE, undefined, undefined)
    );
    await waitFor(() => expect(result.current.tokens?.[0]?.id).toBe('token-b'));

    await act(async () => {
      await result.current.revoke({ id: 'token-b' });
    });

    expect(revokeToken).toHaveBeenCalledWith('token-b');
    expect(mocks.toastSuccess).toHaveBeenCalledWith('tokens.revoked', { id: 'tokens-revoke' });
    await waitFor(() => expect(result.current.page).toBe(1));
    await waitFor(() =>
      expect(tokens).toHaveBeenLastCalledWith(0, TOKEN_PAGE_SIZE, undefined, undefined)
    );
    expect(tokens.mock.calls.filter(([page]) => page === 1)).toHaveLength(1);
  });

  it('reloads the current page when other rows remain', async () => {
    tokens.mockImplementation(async (page = 0) => pageOf(page, ['token-a', 'token-b'], 51));
    revokeToken.mockResolvedValue(undefined);

    const { result } = renderHook(() => useTokenList());
    await waitFor(() => expect(result.current.tokens).toHaveLength(2));
    const callsBeforeRevoke = tokens.mock.calls.length;

    await act(async () => {
      await result.current.revoke({ id: 'token-a' });
    });

    expect(revokeToken).toHaveBeenCalledWith('token-a');
    expect(tokens).toHaveBeenCalledTimes(callsBeforeRevoke + 1);
    expect(tokens).toHaveBeenLastCalledWith(0, TOKEN_PAGE_SIZE, undefined, undefined);
    expect(result.current.page).toBe(1);
  });

  it('ignores tokens without an id', async () => {
    tokens.mockImplementation(async (page = 0) => pageOf(page, ['token-a'], 1));

    const { result } = renderHook(() => useTokenList());
    await waitFor(() => expect(result.current.tokens).toHaveLength(1));

    await act(async () => {
      await result.current.revoke({ name: 'anonymous' });
    });

    expect(revokeToken).not.toHaveBeenCalled();
  });

  it('reports load failures through the toast and reloads on retry', async () => {
    tokens
      .mockRejectedValueOnce(new Error('expired'))
      .mockImplementation(async (page = 0) => pageOf(page, ['token-a'], 1));

    const { result } = renderHook(() => useTokenList());

    await waitFor(() => expect(result.current.loadFailed).toBe(true));
    expect(mocks.toastError).toHaveBeenCalledWith('expired', { id: 'tokens-load' });

    act(() => result.current.retry());

    await waitFor(() => expect(result.current.tokens).toHaveLength(1));
    expect(result.current.loadFailed).toBe(false);
  });

  it('resets to the first page and sends the status filter', async () => {
    tokens.mockImplementation(async (page = 0) => pageOf(page, ['token-a'], 51));

    const { result } = renderHook(() => useTokenList());
    await waitFor(() => expect(result.current.tokens).toHaveLength(1));

    act(() => result.current.setPage(2));
    await waitFor(() => expect(result.current.page).toBe(2));

    act(() => result.current.setStatus('REVOKED'));

    await waitFor(() => expect(result.current.page).toBe(1));
    await waitFor(() =>
      expect(tokens).toHaveBeenLastCalledWith(0, TOKEN_PAGE_SIZE, undefined, 'REVOKED')
    );
    expect(result.current.filters.status).toBe('REVOKED');
  });

  it('sends the trimmed search query after the debounce delay', async () => {
    tokens.mockImplementation(async (page = 0) => pageOf(page, ['token-a'], 1));

    const { result } = renderHook(() => useTokenList());
    await waitFor(() => expect(result.current.tokens).toHaveLength(1));

    act(() => result.current.setQueryDraft('  deploy  '));

    await waitFor(() =>
      expect(tokens).toHaveBeenLastCalledWith(0, TOKEN_PAGE_SIZE, 'deploy', undefined)
    );
    expect(result.current.filters.q).toBe('deploy');
  });

  it('sends the search query together with the status filter and resets the page', async () => {
    tokens.mockImplementation(async (page = 0) => pageOf(page, ['token-a'], 51));

    const { result } = renderHook(() => useTokenList());
    await waitFor(() => expect(result.current.tokens).toHaveLength(1));

    act(() => result.current.setStatus('ACTIVE'));
    await waitFor(() => expect(result.current.filters.status).toBe('ACTIVE'));

    act(() => result.current.setPage(2));
    await waitFor(() => expect(result.current.page).toBe(2));

    act(() => result.current.setQueryDraft(' deploy '));

    await waitFor(() =>
      expect(tokens).toHaveBeenLastCalledWith(0, TOKEN_PAGE_SIZE, 'deploy', 'ACTIVE')
    );
    expect(result.current.page).toBe(1);
    expect(result.current.filters).toEqual({ q: 'deploy', status: 'ACTIVE' });
  });

  it('clears filters and resets to the first page', async () => {
    tokens.mockImplementation(async (page = 0) => pageOf(page, ['token-a'], 51));

    const { result } = renderHook(() => useTokenList());
    await waitFor(() => expect(result.current.tokens).toHaveLength(1));

    act(() => result.current.setStatus('ACTIVE'));
    await waitFor(() => expect(result.current.filters.status).toBe('ACTIVE'));

    act(() => result.current.setPage(2));
    await waitFor(() => expect(result.current.page).toBe(2));

    act(() => result.current.clearFilters());

    await waitFor(() =>
      expect(tokens).toHaveBeenLastCalledWith(0, TOKEN_PAGE_SIZE, undefined, undefined)
    );
    expect(result.current.filters).toEqual({ q: '', status: 'ALL' });
    expect(result.current.queryDraft).toBe('');
    expect(result.current.page).toBe(1);
  });

  it('ignores stale responses that resolve after newer filters', async () => {
    let resolveStale: ((page: UcTokenPage) => void) | undefined;
    tokens
      .mockImplementationOnce(
        () =>
          new Promise<UcTokenPage>((resolve) => {
            resolveStale = resolve;
          })
      )
      .mockImplementation(async (page = 0) => pageOf(page, ['filtered-token'], 1));

    const { result } = renderHook(() => useTokenList());
    expect(result.current.tokens).toBeNull();

    act(() => result.current.setStatus('ACTIVE'));
    await waitFor(() => expect(result.current.tokens?.[0]?.id).toBe('filtered-token'));

    await act(async () => {
      resolveStale?.(pageOf(0, ['stale-token'], 1));
      await Promise.resolve();
    });

    expect(result.current.tokens?.[0]?.id).toBe('filtered-token');
  });
});
